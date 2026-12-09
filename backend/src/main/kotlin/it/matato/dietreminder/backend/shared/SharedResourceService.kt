package it.matato.dietreminder.backend.shared

import it.matato.dietreminder.backend.auth.AccountRepository
import it.matato.dietreminder.backend.auth.toAccountDto
import it.matato.dietreminder.backend.error.ApiException
import it.matato.dietreminder.backend.workspace.WorkspaceEntity
import it.matato.dietreminder.backend.workspace.WorkspaceRepository
import it.matato.dietreminder.common.model.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
class SharedResourceService internal constructor(internal val store: SharedStore, private val accounts: AccountRepository,
    private val workspaces: WorkspaceRepository, private val guard: SharedWorkspaceGuard,
    @Value("\${collaboration.api-enabled:false}") private val enabled: Boolean,
    @Value("\${collaboration.promotion-enabled:false}") private val promotionEnabled: Boolean) {
    internal val json = SharedContent.json
    internal fun missing(): Nothing = throw ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Resource not found")
    internal fun forbidden(): Nothing = throw ApiException(HttpStatus.FORBIDDEN, "PERMISSION_DENIED", "Operation not permitted")
    internal fun conflict(): Nothing = throw ApiException(HttpStatus.CONFLICT, "SHARED_RESOURCE_CONFLICT", "Resource changed; refresh before retrying")
    internal fun account(id: String, permission: AccountPermission = AccountPermission.WORKSPACE_READ) {
        val row = accounts.lockById(id) ?: throw ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Account not found")
        val dto = row.toAccountDto()
        if (!row.enabled || !dto.ready || !dto.permits(AccountPermission.WORKSPACE_READ) || !dto.permits(permission)) forbidden()
    }
    internal fun access(account: String, id: String, lock: Boolean = true): Pair<SharedRow, SharedRole> {
        if (!enabled) missing()
        account(account)
        val row = store.resource(id, lock) ?: missing()
        if (row.promotedAt == null || row.deletedAt != null) missing()
        return row to (if (row.owner == account) SharedRole.OWNER else store.memberRole(id, account) ?: missing())
    }
    internal fun write(account: String, row: SharedRow, role: SharedRole) {
        if (role == SharedRole.VIEWER) forbidden()
        account(account, if (row.type == SharedResourceType.DIET) AccountPermission.DIETS_WRITE else AccountPermission.SHOPPING_WRITE)
    }
    @Transactional
    fun list(account: String): List<SharedResourceDto> {
        if (!enabled) missing()
        account(account)
        return store.accessible(account).sorted().map { get(account, it) }
    }
    @Transactional
    fun get(account: String, id: String): SharedResourceDto {
        val (row, role) = access(account, id)
        val target = store.jdbc.query("SELECT to_resource_id FROM shared_resource_links WHERE from_resource_id=?", { rs, _ -> rs.getString(1) }, id).firstOrNull()
        val source = target?.takeIf { targetId -> store.resource(targetId)?.let { resource ->
            resource.deletedAt == null && if (resource.promotedAt != null) resource.owner == account || store.memberRole(targetId, account) != null
            else resource.owner == account && workspaces.findById(account).orElse(null)?.let { workspace ->
                json.decodeFromString<WorkspaceSnapshot>(workspace.payload).diets.any { it.id == resource.sourceId && it.uuid == resource.sourceUuid }
            } == true
        } == true }
        return SharedResourceDto(id, row.type, role, row.revision, row.aclRevision, row.createdAt, row.updatedAt,
            store.entities(id).filter { it.deletedRevision == null }.map { it.dto() }, source)
    }
    @Transactional
    fun members(account: String, id: String): List<SharedMemberDto> {
        val (row, _) = access(account, id)
        val owner = accounts.findById(row.owner ?: missing()).orElseThrow { IllegalStateException("Missing owner") }
        return listOf(SharedMemberDto(owner.id, owner.username, SharedRole.OWNER)) + store.jdbc.query(
            "SELECT m.account_id,a.username,m.member_role FROM resource_members m JOIN accounts a ON a.id=m.account_id WHERE resource_id=? ORDER BY m.joined_at,m.account_id",
            { rs, _ -> SharedMemberDto(rs.getString(1), rs.getString(2), SharedRole.valueOf(rs.getString(3))) }, id)
    }
    @Transactional
    fun reserve(account: String, type: SharedResourceType, localId: Long): String {
        if (!enabled) missing()
        account(account, if (type == SharedResourceType.DIET) AccountPermission.DIETS_WRITE else AccountPermission.SHOPPING_WRITE)
        val row = reserveLocked(account, type, localId)
        if (row.deletedAt != null) missing()
        return row.id
    }
    private fun reserveLocked(account: String, type: SharedResourceType, localId: Long): SharedRow {
        store.jdbc.query("SELECT id FROM shared_resources WHERE owner_account_id=? AND resource_type=? AND source_local_id=?",
            { rs, _ -> rs.getString(1) }, account, type.name, localId).firstOrNull()?.let { return store.resource(it, true)!! }
        val snapshot = workspaces.findById(account).orElse(null)?.let { json.decodeFromString<WorkspaceSnapshot>(it.payload) } ?: missing()
        val uuid = if (type == SharedResourceType.DIET) snapshot.diets.firstOrNull { it.id == localId }?.uuid ?: missing()
            else { if (snapshot.lists.none { it.id == localId }) missing(); null }
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        store.jdbc.update("INSERT INTO shared_resources(id,resource_type,owner_account_id,source_local_id,source_uuid,created_at,updated_at) VALUES (?,?,?,?,?,?,?)",
            id, type.name, account, localId, uuid, now, now)
        store.insert(id, SharedNode(id, SharedEntityType.valueOf(type.name), null, JsonObject(emptyMap()), emptyMap(), 0))
        store.jdbc.update("INSERT INTO resource_mappings(account_id,entity_type,local_id,resource_id,global_id) VALUES (?,?,?,?,?)", account, type.name, localId, id, id)
        return store.resource(id, true)!!
    }

    /** Internal seam for invitations: disabled until complete clients and backup support are available. */
    @Transactional
    fun promote(owner: String, type: SharedResourceType, localId: Long, baseVersion: Long, member: String, role: SharedRole): String {
        if (!enabled || !promotionEnabled) missing()
        sharedValid { require(owner != member && role != SharedRole.OWNER) }
        listOf(owner, member).sorted().forEach { account(it) }
        account(owner, if (type == SharedResourceType.DIET) AccountPermission.DIETS_WRITE else AccountPermission.SHOPPING_WRITE)
        val row = reserveLocked(owner, type, localId)
        if (row.deletedAt != null) missing()
        val workspace = workspaces.findById(owner).orElse(null) ?: missing()
        if (workspace.revision != baseVersion) throw ApiException(HttpStatus.CONFLICT, "WORKSPACE_CONFLICT", "Private data changed")
        if (row.promotedAt == null) {
            val snapshot = json.decodeFromString<WorkspaceSnapshot>(workspace.payload)
            sharedValid { snapshot.requireValid() }
            val nodes = mutableListOf<SharedNode>()
            val ids = mutableMapOf<Pair<SharedEntityType, Long>, String>()
            fun add(kind: SharedEntityType, local: Long, parent: Pair<SharedEntityType, Long>?, fields: JsonObject): String {
                val id = if (parent == null) row.id else UUID.randomUUID().toString()
                val normalized = SharedContent.normalize(kind, SharedContent.fromLegacy(kind, fields))
                val node = SharedNode(id, kind, parent?.let { ids.getValue(it) }, normalized,
                    normalized.keys.flatMap { listOf(it, SharedContent.group(kind, it)) }.associateWith { 1L }, 1)
                if (parent == null) store.update(row.id, node) else store.insert(row.id, node)
                if (parent != null) store.jdbc.update("INSERT INTO resource_mappings(account_id,entity_type,local_id,resource_id,global_id) VALUES (?,?,?,?,?)", owner, kind.name, local, row.id, id)
                ids[kind to local] = id; nodes += node
                return id
            }
            var preferences = SharedPreferencesDto(revision = 1)
            val next: WorkspaceSnapshot
            if (type == SharedResourceType.DIET) {
                val diet = snapshot.diets.firstOrNull { it.id == localId } ?: missing()
                if (diet.uuid != row.sourceUuid) conflict()
                add(SharedEntityType.DIET, localId, null, json.encodeToJsonElement(diet).jsonObject)
                val meals = snapshot.meals.filter { it.dietId == localId }
                meals.forEach { add(SharedEntityType.MEAL, it.id, SharedEntityType.DIET to localId, json.encodeToJsonElement(it).jsonObject) }
                val courses = snapshot.courses.filter { course -> meals.any { it.id == course.mealId } }
                courses.forEach { add(SharedEntityType.COURSE, it.id, SharedEntityType.MEAL to it.mealId, json.encodeToJsonElement(it).jsonObject) }
                snapshot.foods.filter { food -> courses.any { it.id == food.courseId } }.forEach { add(SharedEntityType.FOOD, it.id, SharedEntityType.COURSE to it.courseId, json.encodeToJsonElement(it).jsonObject) }
                preferences = preferences.copy(active = diet.isActive, disabledNotificationDays = diet.disabledNotificationDays,
                    meals = meals.map { PersonalMealPreferenceDto(ids.getValue(SharedEntityType.MEAL to it.id), notificationEnabled = it.isNotificationEnabled) })
                snapshot.lists.filter { it.dietId == localId }.forEach {
                    store.jdbc.update("INSERT INTO shared_resource_links(id,from_account_id,from_local_list_id,to_resource_id) VALUES (?,?,?,?) ON CONFLICT(from_account_id,from_local_list_id) DO UPDATE SET to_resource_id=excluded.to_resource_id", UUID.randomUUID().toString(), owner, it.id, row.id)
                }
                next = snapshot.copy(diets = snapshot.diets.filter { it.id != localId }, meals = snapshot.meals - meals.toSet(), courses = snapshot.courses - courses.toSet(),
                    foods = snapshot.foods.filter { food -> courses.none { it.id == food.courseId } }, lists = snapshot.lists.map { if (it.dietId == localId) it.copy(dietId = null) else it })
            } else {
                val list = snapshot.lists.firstOrNull { it.id == localId } ?: missing()
                add(SharedEntityType.SHOPPING_LIST, localId, null, json.encodeToJsonElement(list).jsonObject)
                val items = snapshot.items.filter { it.shoppingListId == localId }
                items.forEach { add(SharedEntityType.ITEM, it.id, SharedEntityType.SHOPPING_LIST to localId, json.encodeToJsonElement(it).jsonObject) }
                val days = snapshot.days.filter { day -> items.any { it.id == day.shoppingListItemId } }
                days.forEach { add(SharedEntityType.DAY, it.id, SharedEntityType.ITEM to it.shoppingListItemId, json.encodeToJsonElement(it).jsonObject) }
                preferences = preferences.copy(remindersEnabled = list.remindersEnabled, reminderTimeMinutes = list.reminderTimeMinutes)
                if (list.dietId != null) {
                    val diet = reserveLocked(owner, SharedResourceType.DIET, list.dietId!!)
                    store.jdbc.update("INSERT INTO shared_resource_links(id,from_resource_id,from_account_id,to_resource_id) VALUES (?,?,?,?)", UUID.randomUUID().toString(), row.id, owner, diet.id)
                } else store.jdbc.update("UPDATE shared_resource_links SET from_resource_id=?,from_local_list_id=NULL WHERE from_account_id=? AND from_local_list_id=?", row.id, owner, localId)
                next = snapshot.copy(lists = snapshot.lists.filter { it.id != localId }, items = snapshot.items - items.toSet(), days = snapshot.days - days.toSet())
            }
            SharedContent.validate(type, nodes)
            row.promotedAt = System.currentTimeMillis(); row.revision = 1; row.updatedAt = row.promotedAt!!
            store.save(row)
            savePreferences(owner, row.id, preferences)
            workspace.payload = json.encodeToString(guard.project(owner, next.copy(collaborationVersion = 1)))
            workspace.revision += 1
            workspaces.save(workspace)
        }
        if (store.memberRole(row.id, member) == null) {
            store.jdbc.update("INSERT INTO resource_members(resource_id,account_id,member_role,inviter_account_id,joined_at) VALUES (?,?,?,?,?)", row.id, member, role.name, owner, System.currentTimeMillis())
            row.aclRevision += 1; store.save(row)
        }
        return row.id
    }

    @Transactional
    fun preferences(account: String, id: String): SharedPreferencesDto { access(account, id); return readPreferences(account, id) }
    private fun readPreferences(account: String, id: String): SharedPreferencesDto {
        val saved = store.jdbc.query("SELECT payload FROM resource_preferences WHERE resource_id=? AND account_id=?", { rs, _ -> json.decodeFromString<SharedPreferencesDto>(rs.getString(1)) }, id, account).firstOrNull() ?: SharedPreferencesDto()
        val meals = store.jdbc.query("SELECT meal_id,personal_time_minutes,notification_enabled FROM personal_meal_preferences WHERE resource_id=? AND account_id=? ORDER BY meal_id",
            { rs, _ -> PersonalMealPreferenceDto(rs.getString(1), (rs.getObject(2) as? Number)?.toInt(), rs.getBoolean(3)) }, id, account)
        return saved.copy(meals = meals)
    }
    private fun savePreferences(account: String, id: String, prefs: SharedPreferencesDto) {
        store.jdbc.update("INSERT INTO resource_preferences(resource_id,account_id,revision,payload) VALUES (?,?,?,?) ON CONFLICT(resource_id,account_id) DO UPDATE SET revision=excluded.revision,payload=excluded.payload",
            id, account, prefs.revision, json.encodeToString(prefs.copy(meals = emptyList())))
        store.jdbc.update("DELETE FROM personal_meal_preferences WHERE resource_id=? AND account_id=?", id, account)
        prefs.meals.forEach { store.jdbc.update("INSERT INTO personal_meal_preferences(resource_id,account_id,meal_id,personal_time_minutes,notification_enabled) VALUES (?,?,?,?,?)", id, account, it.mealId, it.personalTimeMinutes, it.notificationEnabled) }
    }
    @Transactional
    fun preferences(account: String, id: String, request: SharedPreferencesRequest): SharedPreferencesDto {
        account(account)
        if (request.preferences.active) {
            val active = store.jdbc.query("SELECT resource_id FROM resource_preferences WHERE account_id=? AND payload::jsonb->>'active'='true'", { rs, _ -> rs.getString(1) }, account)
            (active + id).distinct().sorted().forEach { store.resource(it, true) }
        }
        val (row, _) = access(account, id, true)
        val current = readPreferences(account, id)
        if (request.baseRevision != current.revision) conflict()
        val next = request.preferences.copy(revision = current.revision + 1, meals = request.preferences.meals.sortedBy { it.mealId })
        val mealIds = store.entities(id).filter { it.type == SharedEntityType.MEAL && it.deletedRevision == null }.map { it.id }.toSet()
        sharedValid {
            require(next.meals.map { it.mealId }.distinct().size == next.meals.size && next.meals.all { it.mealId in mealIds && (it.personalTimeMinutes == null || it.personalTimeMinutes in 0..1439) })
            require(next.reminderTimeMinutes in 0..1439 && next.filters.size <= 20 && next.filters.toString().length <= 4096)
            require(next.disabledNotificationDays.isEmpty() || next.disabledNotificationDays.split(',').all { day -> day in setOf("MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY") })
            require(row.type == SharedResourceType.DIET || (!next.active && next.meals.isEmpty() && next.disabledNotificationDays.isEmpty()))
            require(row.type == SharedResourceType.SHOPPING_LIST || !next.remindersEnabled)
        }
        if (next.copy(revision = 0) == current.copy(revision = 0, meals = current.meals.sortedBy { it.mealId })) return current
        if (next.active) {
            store.jdbc.query("SELECT resource_id,payload FROM resource_preferences WHERE account_id=? AND resource_id<>?", { rs, _ -> rs.getString(1) to json.decodeFromString<SharedPreferencesDto>(rs.getString(2)) }, account, id)
                .filter { it.second.active }.forEach { (resource, pref) -> savePreferences(account, resource, readPreferences(account, resource).copy(active = false, revision = pref.revision + 1)) }
            workspaces.findById(account).orElse(null)?.let { workspace ->
                val snapshot = json.decodeFromString<WorkspaceSnapshot>(workspace.payload)
                if (snapshot.diets.any { it.isActive }) {
                    workspace.payload = json.encodeToString(snapshot.copy(diets = snapshot.diets.map { it.copy(isActive = false) }))
                    workspace.revision += 1; workspaces.save(workspace)
                }
            }
        }
        savePreferences(account, id, next)
        return next
    }

    private fun removeMember(row: SharedRow, member: String) {
        store.jdbc.update("DELETE FROM resource_members WHERE resource_id=? AND account_id=?", row.id, member)
        store.jdbc.update("DELETE FROM resource_preferences WHERE resource_id=? AND account_id=?", row.id, member)
        store.jdbc.update("UPDATE resource_invitations SET invitation_status='REVOKED',updated_at=? WHERE resource_id=? AND creator_account_id=? AND invitation_status='PENDING'", System.currentTimeMillis(), row.id, member)
        row.aclRevision += 1; store.save(row)
    }
    @Transactional
    fun changeMember(account: String, id: String, member: String, role: SharedRole?) {
        val (row, actor) = access(account, id, true)
        if (actor != SharedRole.OWNER || member == row.owner || role == SharedRole.OWNER) forbidden()
        write(account, row, actor)
        val before = store.memberRole(id, member) ?: missing()
        if (role == null) removeMember(row, member)
        else if (role != before) {
            store.jdbc.update("UPDATE resource_members SET member_role=? WHERE resource_id=? AND account_id=?", role.name, id, member)
            if (before == SharedRole.EDITOR) store.jdbc.update("UPDATE resource_invitations SET invitation_status='REVOKED',updated_at=? WHERE resource_id=? AND creator_account_id=? AND invitation_status='PENDING'", System.currentTimeMillis(), id, member)
            row.aclRevision += 1; store.save(row)
        }
    }
    @Transactional
    fun leave(account: String, id: String) {
        val (row, role) = access(account, id, true)
        if (role == SharedRole.OWNER) forbidden()
        removeMember(row, account)
    }
    @Transactional
    fun makePrivate(account: String, id: String) {
        val (row, role) = access(account, id, true)
        if (role != SharedRole.OWNER) forbidden()
        write(account, row, role)
        store.jdbc.update("DELETE FROM resource_members WHERE resource_id=?", id)
        store.jdbc.update("DELETE FROM resource_preferences WHERE resource_id=? AND account_id<>?", id, account)
        store.jdbc.update("UPDATE resource_invitations SET invitation_status='REVOKED',updated_at=? WHERE resource_id=? AND invitation_status='PENDING'", System.currentTimeMillis(), id)
        row.aclRevision += 1; store.save(row)
    }
    @Transactional
    fun delete(account: String, id: String) {
        val (row, role) = access(account, id, true)
        if (role != SharedRole.OWNER) forbidden()
        write(account, row, role)
        tombstone(row)
    }
    internal fun tombstone(row: SharedRow) {
        val id = row.id
        store.jdbc.update("DELETE FROM resource_members WHERE resource_id=?", id)
        store.jdbc.update("UPDATE resource_invitations SET invitation_status='REVOKED',updated_at=? WHERE resource_id=? AND invitation_status='PENDING'", System.currentTimeMillis(), id)
        store.jdbc.update("DELETE FROM shared_resource_links WHERE from_resource_id=? OR to_resource_id=?", id, id)
        row.revision += 1; row.aclRevision += 1; row.deletedAt = System.currentTimeMillis(); row.updatedAt = row.deletedAt!!
        store.jdbc.update("DELETE FROM resource_preferences WHERE resource_id=?", id)
        store.entities(id).forEach { it.deletedRevision = row.revision; store.update(id, it) }
        store.save(row)
    }
}
