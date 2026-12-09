package it.matato.dietreminder.backend.shared

import it.matato.dietreminder.backend.error.ApiException
import it.matato.dietreminder.common.model.WorkspaceSnapshot
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component

@Component
class SharedWorkspaceGuard internal constructor(private val store: SharedStore) {
    fun project(account: String, snapshot: WorkspaceSnapshot): WorkspaceSnapshot {
        val refs = store.accessible(account)
        return if (refs.isNotEmpty() || snapshot.collaborationVersion == 1) snapshot.copy(collaborationVersion = 1, sharedResourceIds = refs) else snapshot
    }
    fun check(account: String, snapshot: WorkspaceSnapshot) {
        val refs = store.accessible(account)
        val promoted = store.jdbc.queryForObject("SELECT COUNT(*) FROM shared_resources WHERE owner_account_id=? AND promoted_at IS NOT NULL", Long::class.java, account)!!
        if ((refs.isNotEmpty() || promoted > 0) && snapshot.collaborationVersion != 1)
            throw ApiException(HttpStatus.CONFLICT, "WORKSPACE_CLIENT_OUTDATED", "Update the application before editing this workspace")
        if (snapshot.sharedResourceIds.toSet() != refs.toSet())
            throw ApiException(HttpStatus.CONFLICT, "SHARED_REFERENCES_CHANGED", "Refresh shared resources before editing this workspace")
        val pendingIdentities = store.jdbc.queryForList("SELECT source_local_id,source_uuid FROM shared_resources WHERE owner_account_id=? AND resource_type='DIET' AND promoted_at IS NULL AND deleted_at IS NULL", account)
        if (pendingIdentities.any { row -> snapshot.diets.any { it.id == (row["source_local_id"] as Number).toLong() && it.uuid != row["source_uuid"] } })
            throw ApiException(HttpStatus.CONFLICT, "RESOURCE_ID_CHANGED", "Create a new private identity instead of replacing a reserved resource")
        val reserved = store.jdbc.queryForList("SELECT resource_type,source_local_id,source_uuid FROM shared_resources WHERE owner_account_id=? AND (promoted_at IS NOT NULL OR deleted_at IS NOT NULL)", account)
        if (reserved.any { row ->
            val id = (row["source_local_id"] as Number).toLong()
            if (row["resource_type"] == "DIET") snapshot.diets.any { it.id == id || it.uuid == row["source_uuid"] }
            else snapshot.lists.any { it.id == id }
        }) throw ApiException(HttpStatus.CONFLICT, "RESOURCE_ALREADY_PROMOTED", "A promoted or deleted resource cannot be recreated in the private workspace")
        if (snapshot.diets.any { it.isActive } && store.jdbc.queryForObject("SELECT COUNT(*) FROM resource_preferences p JOIN shared_resources r ON r.id=p.resource_id WHERE p.account_id=? AND r.resource_type='DIET' AND r.deleted_at IS NULL AND p.payload::jsonb->>'active'='true'", Long::class.java, account)!! > 0)
            throw ApiException(HttpStatus.CONFLICT, "SHARED_DIET_ACTIVE", "Deactivate the shared diet before activating a private diet")
    }
    fun reconcilePrivate(account: String, snapshot: WorkspaceSnapshot) {
        val pending = store.jdbc.queryForList("SELECT id,resource_type,source_local_id,source_uuid FROM shared_resources WHERE owner_account_id=? AND promoted_at IS NULL AND deleted_at IS NULL", account)
        pending.forEach { row ->
            val local = (row["source_local_id"] as Number).toLong()
            val remains = if (row["resource_type"] == "DIET") snapshot.diets.any { it.id == local && it.uuid == row["source_uuid"] } else snapshot.lists.any { it.id == local }
            if (!remains) {
                val now = System.currentTimeMillis()
                store.jdbc.update("UPDATE shared_resources SET deleted_at=?,updated_at=? WHERE id=?", now, now, row["id"])
                store.jdbc.update("UPDATE shared_entities SET deleted_revision=0 WHERE resource_id=?", row["id"])
                store.jdbc.update("UPDATE resource_invitations SET invitation_status='REVOKED',updated_at=? WHERE resource_id=? AND invitation_status='PENDING'", now, row["id"])
            }
        }
        val ids = snapshot.lists.map { it.id }.toSet()
        store.jdbc.queryForList("SELECT id,from_local_list_id FROM shared_resource_links WHERE from_account_id=? AND from_resource_id IS NULL", account).forEach { row ->
            if ((row["from_local_list_id"] as Number).toLong() !in ids) store.jdbc.update("DELETE FROM shared_resource_links WHERE id=?", row["id"])
        }
    }

}
