package it.matato.dietreminder.backend.shared

import it.matato.dietreminder.common.model.*
import kotlinx.serialization.encodeToString
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.dao.DuplicateKeyException
import it.matato.dietreminder.backend.error.ApiException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Repository

internal data class SharedRow(val id: String, val type: SharedResourceType, val owner: String?, val sourceId: Long,
    val sourceUuid: String?, var revision: Long, var aclRevision: Long, val createdAt: Long, var updatedAt: Long,
    var promotedAt: Long?, var deletedAt: Long?)

@Repository
internal class SharedStore(val jdbc: JdbcTemplate) {
    private val json = SharedContent.json
    fun resource(id: String, lock: Boolean = false): SharedRow? = jdbc.query(
        "SELECT * FROM shared_resources WHERE id = ?" + if (lock) " FOR UPDATE" else "", { rs, _ ->
            SharedRow(rs.getString("id"), SharedResourceType.valueOf(rs.getString("resource_type")), rs.getString("owner_account_id"),
                rs.getLong("source_local_id"), rs.getString("source_uuid"), rs.getLong("revision"), rs.getLong("acl_revision"),
                rs.getLong("created_at"), rs.getLong("updated_at"), (rs.getObject("promoted_at") as? Number)?.toLong(),
                (rs.getObject("deleted_at") as? Number)?.toLong())
        }, id).firstOrNull()
    fun entities(id: String): MutableList<SharedNode> = jdbc.query("SELECT * FROM shared_entities WHERE resource_id = ? ORDER BY created_revision, id", { rs, _ ->
        SharedNode(rs.getString("id"), SharedEntityType.valueOf(rs.getString("entity_type")), rs.getString("parent_id"),
            json.decodeFromString(rs.getString("fields")), json.decodeFromString(rs.getString("field_revisions")),
            rs.getLong("created_revision"), (rs.getObject("deleted_revision") as? Number)?.toLong())
    }, id).toMutableList()
    fun save(row: SharedRow) {
        row.updatedAt = System.currentTimeMillis()
        jdbc.update("UPDATE shared_resources SET revision=?, acl_revision=?, updated_at=?, promoted_at=?, deleted_at=? WHERE id=?",
            row.revision, row.aclRevision, row.updatedAt, row.promotedAt, row.deletedAt, row.id)
    }
    fun insert(resourceId: String, node: SharedNode) {
        try {
            jdbc.update("""INSERT INTO shared_entities(id,resource_id,entity_type,parent_id,fields,field_revisions,created_revision,deleted_revision)
                VALUES (?,?,?,?,?,?,?,?)""", node.id, resourceId, node.type.name, node.parentId,
                json.encodeToString(node.fields), json.encodeToString(node.revisions), node.createdRevision, node.deletedRevision)
        } catch (_: DuplicateKeyException) {
            throw ApiException(HttpStatus.CONFLICT, "SHARED_RESOURCE_CONFLICT", "Entity identity already exists")
        }
    }
    fun update(resourceId: String, node: SharedNode) {
        val changed = jdbc.update("UPDATE shared_entities SET fields=?,field_revisions=?,deleted_revision=? WHERE id=? AND resource_id=?",
            json.encodeToString(node.fields), json.encodeToString(node.revisions), node.deletedRevision, node.id, resourceId)
        if (changed != 1) throw ApiException(HttpStatus.CONFLICT, "SHARED_RESOURCE_CONFLICT", "Entity no longer belongs to this resource")
    }
    fun memberRole(id: String, account: String): SharedRole? = jdbc.query("SELECT member_role FROM resource_members WHERE resource_id=? AND account_id=?",
        { rs, _ -> SharedRole.valueOf(rs.getString(1)) }, id, account).firstOrNull()
    fun accessible(account: String): List<String> = jdbc.query("""SELECT r.id FROM shared_resources r WHERE r.promoted_at IS NOT NULL AND r.deleted_at IS NULL
        AND (r.owner_account_id=? OR EXISTS(SELECT 1 FROM resource_members m WHERE m.resource_id=r.id AND m.account_id=?)) ORDER BY r.created_at,r.id""",
        { rs, _ -> rs.getString(1) }, account, account)
}
