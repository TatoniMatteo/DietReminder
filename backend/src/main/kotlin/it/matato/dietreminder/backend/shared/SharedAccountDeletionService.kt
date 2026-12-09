package it.matato.dietreminder.backend.shared

import it.matato.dietreminder.backend.auth.*
import it.matato.dietreminder.backend.error.ApiException
import it.matato.dietreminder.backend.google.GoogleChallenges
import it.matato.dietreminder.backend.google.GoogleTokenVerifier
import it.matato.dietreminder.backend.google.googleHash
import it.matato.dietreminder.common.model.*
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class SharedAccountDeletionService internal constructor(private val resources: SharedResourceService,
    private val accounts: AccountRepository, private val auth: AuthService,
    private val google: GoogleTokenVerifier, private val challenges: GoogleChallenges,
    @Value("\${collaboration.api-enabled:false}") private val enabled: Boolean) {
    private val store get() = resources.store
    private val jdbc get() = store.jdbc
    private fun lock(account: String): List<SharedRow> {
        if (!enabled) resources.missing()
        resources.account(account)
        val ids = jdbc.query("SELECT id FROM shared_resources WHERE owner_account_id=? OR id IN (SELECT resource_id FROM resource_members WHERE account_id=?) ORDER BY id", { rs, _ -> rs.getString(1) }, account, account)
        return ids.mapNotNull { store.resource(it, true) }
    }
    private fun summary(account: String, rows: List<SharedRow>): SharedAccountDeletionSummary {
        val owned = rows.filter { it.owner == account && it.deletedAt == null && it.promotedAt != null }
        val workspace = jdbc.queryForList("SELECT revision,payload FROM cloud_workspaces WHERE account_id=?", account).firstOrNull()
        val private = workspace?.let { resources.json.decodeFromString<WorkspaceSnapshot>(it["payload"] as String) } ?: WorkspaceSnapshot()
        val version = googleHash("${workspace?.get("revision")}:" + rows.joinToString(";") { "${it.id}:${it.owner}:${it.revision}:${it.aclRevision}:${it.deletedAt}" })
        return SharedAccountDeletionSummary(owned.count { it.type == SharedResourceType.DIET } + private.diets.size, owned.count { it.type == SharedResourceType.SHOPPING_LIST } + private.lists.size, version)
    }
    @Transactional
    fun summary(account: String) = summary(account, lock(account))
    @Transactional
    fun delete(account: String, request: SharedAccountDeletionRequest) {
        val rows = lock(account)
        if (!request.confirmed || request.confirmationVersion != summary(account, rows).confirmationVersion)
            throw ApiException(HttpStatus.CONFLICT, "DELETION_CONFIRMATION_REQUIRED", "Review the resources affected and confirm account deletion")
        val actor = accounts.findById(account).orElseThrow()
        sharedValid { require((request.currentPassword != null) != (request.googleIdToken != null)) }
        if (request.currentPassword != null) auth.confirmPassword(actor, request.currentPassword!!)
        else {
            val identity = google.verify(request.googleIdToken!!)
            challenges.consume(identity.nonce, "SIGN_IN")
            if (actor.googleSubject == null || actor.googleSubject != identity.subject) resources.forbidden()
        }
        // The database guard remains authoritative for concurrent administrator removals.
        if (actor.role == "ADMIN" && jdbc.queryForObject("SELECT active_admin_count FROM account_administration_guard WHERE id=1", Long::class.java)!! <= 1)
            throw ApiException(HttpStatus.CONFLICT, "ADMIN_PROTECTED", "At least one active administrator is required")
        rows.forEach { row ->
            if (row.owner == account && row.deletedAt == null) resources.tombstone(row)
            else if (row.owner != account) {
                jdbc.update("DELETE FROM resource_members WHERE resource_id=? AND account_id=?", row.id, account)
                row.aclRevision += 1; store.save(row)
            }
        }
        jdbc.update("UPDATE resource_invitations SET invitation_status='REVOKED',updated_at=? WHERE creator_account_id=? AND invitation_status='PENDING'", System.currentTimeMillis(), account)
        // Keep shared contributions and resource tombstones; remove personal data and request ledgers.
        jdbc.update("DELETE FROM invitation_requests WHERE invitation_id IN (SELECT id FROM resource_invitations WHERE creator_account_id=?)", account)
        jdbc.update("DELETE FROM resource_invitations WHERE creator_account_id=?", account)
        jdbc.update("DELETE FROM resource_operations WHERE account_id=?", account)
        jdbc.update("DELETE FROM resource_mappings WHERE account_id=?", account)
        jdbc.update("DELETE FROM shared_resource_links WHERE from_account_id=?", account)
        jdbc.update("DELETE FROM accounts WHERE id=?", account)
    }
}
