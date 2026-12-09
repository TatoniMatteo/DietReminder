package it.matato.dietreminder.backend.shared

import it.matato.dietreminder.backend.auth.*
import it.matato.dietreminder.backend.error.ApiException
import it.matato.dietreminder.backend.google.googleHash
import it.matato.dietreminder.backend.google.googleRandomToken
import it.matato.dietreminder.backend.workspace.WorkspaceRepository
import it.matato.dietreminder.common.model.*
import kotlinx.serialization.encodeToString
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.ApplicationEventPublisher
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

internal data class Invitation(val id: String, val resource: String, val type: SharedInvitationType,
    val email: String?, val creator: String, val role: SharedRole, val status: SharedInvitationStatus,
    val expires: Long, val acceptedBy: String?, val delivery: SharedInvitationDelivery) {
    fun dto(link: String? = null, granted: Boolean = status == SharedInvitationStatus.ACCEPTED) = SharedInvitationDto(
        id, resource, type, role, status, expires, email, link, granted, delivery)
}

@Service
class SharedInvitationService internal constructor(private val resources: SharedResourceService,
    private val accounts: AccountRepository, private val workspaces: WorkspaceRepository,
    private val events: ApplicationEventPublisher,
    @Value("\${collaboration.api-enabled:false}") private val enabled: Boolean,
    @Value("\${collaboration.invitation-url:https://dietreminder.local/}") private val invitationUrl: String) {
    private val store get() = resources.store
    private val jdbc get() = store.jdbc
    private val json get() = resources.json
    private fun unavailable(): Nothing = resources.missing()
    private fun gone(): Nothing = throw ApiException(HttpStatus.GONE, "INVITATION_CLOSED", "This invitation is no longer available")
    private fun invalid(): Nothing = throw ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "Invalid invitation request")
    private fun requestId(id: String) { sharedValid { require(id.isNotBlank() && id.length <= 64) } }
    private fun load(id: String): Invitation = jdbc.query("SELECT * FROM resource_invitations WHERE id=? FOR UPDATE", { rs, _ ->
        Invitation(rs.getString("id"), rs.getString("resource_id"), SharedInvitationType.valueOf(rs.getString("invitation_type")),
            rs.getString("recipient_email"), rs.getString("creator_account_id"), SharedRole.valueOf(rs.getString("member_role")),
            SharedInvitationStatus.valueOf(rs.getString("invitation_status")), rs.getLong("expires_at"), rs.getString("accepted_by"),
            SharedInvitationDelivery.valueOf(rs.getString("delivery")))
    }, id).firstOrNull() ?: unavailable()
    private fun effective(invite: Invitation) = if (invite.status == SharedInvitationStatus.PENDING && invite.expires <= System.currentTimeMillis())
        invite.copy(status = SharedInvitationStatus.EXPIRED) else invite
    private fun managed(account: String, id: String): Pair<SharedRow, SharedRole> {
        if (!enabled) unavailable()
        resources.account(account)
        val row = store.resource(id, true) ?: unavailable()
        if (row.deletedAt != null) unavailable()
        val role = if (row.owner == account) SharedRole.OWNER else store.memberRole(id, account) ?: unavailable()
        if (role == SharedRole.VIEWER) resources.forbidden()
        resources.write(account, row, role)
        return row to role
    }
    private fun manageInvitation(account: String, id: String): Pair<SharedRow, Invitation> {
        val resource = jdbc.query("SELECT resource_id FROM resource_invitations WHERE id=?", { rs, _ -> rs.getString(1) }, id).firstOrNull() ?: unavailable()
        val (row, role) = managed(account, resource)
        val invite = effective(load(id))
        if (role != SharedRole.OWNER && invite.creator != account) unavailable()
        return row to invite
    }
    private fun replay(account: String, request: String, hash: String, action: String): Invitation? {
        val saved = jdbc.queryForList("SELECT payload_hash,invitation_id,action FROM invitation_requests WHERE account_id=? AND request_id=?", account, request).firstOrNull() ?: return null
        if (saved["payload_hash"] != hash || saved["action"] != action) throw ApiException(HttpStatus.CONFLICT, "REQUEST_ID_CONFLICT", "Request ID was already used")
        return effective(load(saved["invitation_id"] as String))
    }
    private fun remember(account: String, request: String, hash: String, invite: String, action: String) {
        jdbc.update("INSERT INTO invitation_requests(account_id,request_id,payload_hash,invitation_id,action) VALUES (?,?,?,?,?)", account, request, hash, invite, action)
    }
    private fun url(token: String): String {
        sharedValid { require(invitationUrl.startsWith("https://") || invitationUrl.startsWith("http://localhost")); require('#' !in invitationUrl) }
        return "$invitationUrl#invitation=$token"
    }
    private fun grant(row: SharedRow, member: String, role: SharedRole, inviter: String) {
        if (row.owner == member || store.memberRole(row.id, member) != null) return
        if (row.promotedAt == null) {
            val owner = row.owner ?: unavailable()
            val version = workspaces.findById(owner).orElse(null)?.revision ?: unavailable()
            resources.promote(owner, row.type, row.sourceId, version, member, role)
        } else {
            jdbc.update("INSERT INTO resource_members(resource_id,account_id,member_role,inviter_account_id,joined_at) VALUES (?,?,?,?,?)", row.id, member, role.name, inviter, System.currentTimeMillis())
            row.aclRevision += 1; store.save(row)
        }
    }
    @Transactional
    fun create(account: String, request: SharedInvitationRequest): SharedInvitationDto {
        if (!enabled) unavailable()
        requestId(request.requestId)
        sharedValid {
            require(request.role != SharedRole.OWNER)
            require((request.resourceId != null) != (request.privateReference != null))
            require(request.privateReference == null || request.privateReference!!.localId > 0)
        }
        val email = request.recipientEmail?.let {
            if (request.type != SharedInvitationType.EMAIL) invalid()
            AuthService.normalizeEmail(it)
        }
        if ((request.type == SharedInvitationType.EMAIL) != (email != null)) invalid()
        val targetId = email?.let { jdbc.query("SELECT id FROM accounts WHERE email=?", { rs, _ -> rs.getString(1) }, it).firstOrNull() }
        val owner = request.resourceId?.let { store.resource(it)?.owner }
        listOfNotNull(account, targetId, owner).distinct().sorted().forEach { id ->
            if (id == account) resources.account(id) else accounts.lockById(id) ?: unavailable()
        }
        val target = targetId?.let { accounts.findById(it).orElse(null) }
        val id = request.resourceId ?: request.privateReference!!.let { resources.reserve(account, it.type, it.localId) }
        val (row, _) = managed(account, id)
        val canonical = request.copy(recipientEmail = email)
        val hash = googleHash(json.encodeToString(canonical))
        replay(account, request.requestId, hash, "CREATE")?.let {
            if (it.creator != account) unavailable()
            return it.dto() // Never persist or replay the clear token/link.
        }
        if (accounts.findById(account).orElseThrow().email == email) invalid()
        if (target != null && !target.enabled) resources.forbidden()
        jdbc.update("UPDATE resource_invitations SET invitation_status='EXPIRED',updated_at=? WHERE resource_id=? AND invitation_status='PENDING' AND expires_at<=?", System.currentTimeMillis(), id, System.currentTimeMillis())
        if (email != null && jdbc.queryForObject("SELECT COUNT(*) FROM resource_invitations WHERE resource_id=? AND recipient_email=? AND invitation_status='PENDING'", Long::class.java, id, email)!! > 0)
            throw ApiException(HttpStatus.CONFLICT, "INVITATION_EXISTS", "Resend the pending invitation explicitly")
        val already = target != null && (row.owner == target.id || store.memberRole(id, target.id) != null)
        val automatic = target != null && target.emailVerified && target.toAccountDto().ready
        val accepted = already || automatic
        if (automatic) grant(row, target.id, request.role, account)
        val invitation = UUID.randomUUID().toString()
        val token = if (accepted) null else googleRandomToken()
        val now = System.currentTimeMillis()
        val delivery = if (email != null) SharedInvitationDelivery.QUEUED else SharedInvitationDelivery.NOT_REQUIRED
        jdbc.update("INSERT INTO resource_invitations(id,resource_id,invitation_type,recipient_email,creator_account_id,member_role,token_hash,invitation_status,created_at,updated_at,expires_at,accepted_by,delivery) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)",
            invitation, id, request.type.name, email, account, request.role.name, token?.let(::googleHash), if (accepted) "ACCEPTED" else "PENDING", now, now, now + 7L * 24 * 60 * 60_000, if (accepted) target.id else null, delivery.name)
        remember(account, request.requestId, hash, invitation, "CREATE")
        if (email != null) events.publishEvent(SharedInvitationMailRequested(invitation, email, token?.let(::url), accepted))
        return load(invitation).dto(if (request.type == SharedInvitationType.LINK) token?.let(::url) else null)
    }
    @Transactional
    fun list(account: String, id: String): List<SharedInvitationDto> {
        val (_, role) = managed(account, id)
        return jdbc.query("SELECT id FROM resource_invitations WHERE resource_id=? AND (? OR creator_account_id=?) ORDER BY created_at,id", { rs, _ -> rs.getString(1) }, id, role == SharedRole.OWNER, account)
            .map { effective(load(it)).dto() }
    }
    @Transactional
    fun resend(account: String, id: String): SharedInvitationDto {
        val (_, invite) = manageInvitation(account, id)
        if (invite.status != SharedInvitationStatus.PENDING) gone()
        val token = googleRandomToken()
        val delivery = if (invite.type == SharedInvitationType.EMAIL) SharedInvitationDelivery.QUEUED else SharedInvitationDelivery.NOT_REQUIRED
        jdbc.update("UPDATE resource_invitations SET token_hash=?,expires_at=?,updated_at=?,delivery=? WHERE id=?", googleHash(token), System.currentTimeMillis() + 7L * 24 * 60 * 60_000, System.currentTimeMillis(), delivery.name, id)
        if (invite.email != null) events.publishEvent(SharedInvitationMailRequested(id, invite.email, url(token), false))
        return load(id).dto(if (invite.type == SharedInvitationType.LINK) url(token) else null)
    }
    @Transactional
    fun revoke(account: String, id: String) {
        val (_, invite) = manageInvitation(account, id)
        if (invite.status != SharedInvitationStatus.PENDING) gone()
        jdbc.update("UPDATE resource_invitations SET invitation_status='REVOKED',updated_at=? WHERE id=?", System.currentTimeMillis(), id)
    }
    private fun recipient(account: String, token: String): Pair<SharedRow, Invitation> {
        if (!enabled) unavailable()
        if (!token.matches(Regex("[A-Za-z0-9_-]{43}"))) unavailable()
        val meta = jdbc.queryForList("SELECT r.id,r.owner_account_id,i.creator_account_id FROM resource_invitations i JOIN shared_resources r ON r.id=i.resource_id WHERE i.token_hash=?", googleHash(token)).firstOrNull() ?: unavailable()
        listOfNotNull(account, meta["owner_account_id"] as? String, meta["creator_account_id"] as? String).distinct().sorted().forEach { id ->
            if (id == account) resources.account(id) else accounts.lockById(id) ?: unavailable()
        }
        val row = store.resource(meta["id"] as String, true) ?: unavailable()
        val inviteId = jdbc.query("SELECT id FROM resource_invitations WHERE resource_id=? AND token_hash=?", { rs, _ -> rs.getString(1) }, row.id, googleHash(token)).firstOrNull() ?: unavailable()
        val invite = effective(load(inviteId))
        val actor = accounts.findById(account).orElseThrow()
        if (invite.email != null && invite.email != actor.email) unavailable()
        // A terminal link is known only to its creator or the account that consumed it.
        if (invite.status != SharedInvitationStatus.PENDING && invite.email == null && account != invite.acceptedBy && account != invite.creator) unavailable()
        if (row.deletedAt != null) gone()
        if (row.owner == account || invite.creator == account) invalid()
        val creatorRole = if (row.owner == invite.creator) SharedRole.OWNER else store.memberRole(row.id, invite.creator)
        if (creatorRole !in setOf(SharedRole.OWNER, SharedRole.EDITOR)) gone()
        if (invite.status == SharedInvitationStatus.PENDING) resources.account(invite.creator,
            if (row.type == SharedResourceType.DIET) AccountPermission.DIETS_WRITE else AccountPermission.SHOPPING_WRITE)
        return row to invite
    }
    @Transactional
    fun preview(account: String, token: String): SharedInvitationPreview {
        val (row, invite) = recipient(account, token)
        if (invite.status != SharedInvitationStatus.PENDING) gone()
        return SharedInvitationPreview(invite.id, row.type, invite.role, invite.status, invite.expires, store.memberRole(row.id, account) != null)
    }
    @Transactional
    fun accept(account: String, request: SharedInvitationAccept): SharedInvitationDto {
        requestId(request.requestId)
        val (row, invite) = recipient(account, request.token)
        val hash = googleHash(request.token)
        replay(account, request.requestId, hash, "ACCEPT")?.let {
            if (it.id != invite.id || it.acceptedBy != account || store.memberRole(row.id, account) == null) unavailable()
            return it.dto()
        }
        if (invite.status != SharedInvitationStatus.PENDING) gone()
        if (store.memberRole(row.id, account) != null) return invite.dto(granted = true) // Do not consume a link or change an existing role.
        grant(row, account, invite.role, invite.creator)
        jdbc.update("UPDATE resource_invitations SET invitation_status='ACCEPTED',accepted_by=?,updated_at=? WHERE id=?", account, System.currentTimeMillis(), invite.id)
        remember(account, request.requestId, hash, invite.id, "ACCEPT")
        return load(invite.id).dto()
    }
    @Transactional
    fun reject(account: String, token: String) {
        val (row, invite) = recipient(account, token)
        if (invite.status != SharedInvitationStatus.PENDING) gone()
        if (invite.type == SharedInvitationType.LINK && store.memberRole(row.id, account) != null) return
        jdbc.update("UPDATE resource_invitations SET invitation_status='REJECTED',accepted_by=?,updated_at=? WHERE id=?", account, System.currentTimeMillis(), invite.id)
    }
}
