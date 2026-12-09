package it.matato.dietreminder.backend.shared

import it.matato.dietreminder.backend.error.ApiException
import it.matato.dietreminder.common.model.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.util.UUID

@Service
class SharedOperationService internal constructor(private val resources: SharedResourceService) {
    private val store get() = resources.store
    private val json get() = resources.json
    private fun canonical(value: JsonElement): JsonElement = when (value) {
        is JsonObject -> JsonObject(value.toSortedMap().mapValues { canonical(it.value) })
        is JsonArray -> JsonArray(value.map(::canonical))
        else -> value
    }
    @Transactional
    fun apply(account: String, id: String, request: SharedOperationsRequest): SharedOperationsAck {
        val (row, role) = resources.access(account, id, true)
        resources.write(account, row, role) // Authorization must precede every replay.
        sharedValid {
            require(request.requestId.matches(Regex("[A-Za-z0-9_-]{1,64}")) && request.baseRevision >= 0)
            require(request.operations.size in 1..500)
        }
        val payload = canonical(json.encodeToJsonElement(request)).toString()
        sharedValid { require(payload.toByteArray().size <= 8 * 1024 * 1024) }
        val hash = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        if (request.baseRevision > row.revision) resources.conflict()
        store.jdbc.query("SELECT payload_hash,result FROM resource_operations WHERE resource_id=? AND account_id=? AND request_id=?",
            { rs, _ -> rs.getString(1) to rs.getString(2) }, id, account, request.requestId).firstOrNull()?.let { (previous, result) ->
            if (previous != hash) throw ApiException(HttpStatus.CONFLICT, "REQUEST_ID_CONFLICT", "Request ID was used for different data")
            return json.decodeFromString(result)
        }
        val nodes = store.entities(id)
        val byId = nodes.associateBy { it.id }.toMutableMap()
        val nextRevision = row.revision + 1
        var changed = false
        fun conflict(node: SharedNode, keys: Set<String>): Nothing {
            val current = node.fields.filterKeys { field -> field in keys || SharedContent.group(node.type, field) in keys }
            throw ApiException(HttpStatus.CONFLICT, "SHARED_RESOURCE_CONFLICT", "Fields changed; refresh before retrying",
                SharedConflictDto(row.revision, node.id, current))
        }
        fun set(node: SharedNode, values: Map<String, JsonElement>, derived: Boolean = false) {
            if (node.deletedRevision != null) return
            val normalized = SharedContent.normalize(node.type, JsonObject(node.fields + values))
            val differences = normalized.filter { (key, value) -> node.fields[key] != value }
            if (!derived) differences.keys.forEach { key ->
                val group = SharedContent.group(node.type, key)
                if ((node.revisions[group] ?: 0) > request.baseRevision && (node.revisions[group] ?: 0) <= row.revision) conflict(node, setOf(group))
            }
            if (differences.isNotEmpty()) {
                node.fields = normalized
                node.revisions = node.revisions + differences.keys.flatMap { listOf(it, SharedContent.group(node.type, it)) }.associateWith { nextRevision }
                changed = true
            }
        }
        fun bought(node: SharedNode): Boolean = node.fields["isBought"]?.jsonPrimitive?.booleanOrNull == true
        fun updateBought(node: SharedNode, value: JsonElement) {
            if (node.type == SharedEntityType.ITEM) {
                nodes.filter { it.parentId == node.id && it.type == SharedEntityType.DAY && it.deletedRevision == null }.forEach { set(it, mapOf("isBought" to value)) }
            }
            set(node, mapOf("isBought" to value))
        }
        fun aggregate() {
            nodes.filter { it.type == SharedEntityType.ITEM && it.deletedRevision == null }.forEach { item ->
                val days = nodes.filter { it.parentId == item.id && it.deletedRevision == null }
                if (days.isNotEmpty()) set(item, mapOf("isBought" to JsonPrimitive(days.all(::bought))), derived = true)
            }
        }
        request.operations.forEach { operation ->
            when (operation.type) {
                SharedOperationType.CREATE_ENTITY -> {
                    val entityId = operation.entityId
                    val kind = operation.entityType
                    val parent = byId[operation.parentId]
                    sharedValid {
                        require(entityId != null && runCatching { UUID.fromString(entityId).toString() == entityId }.getOrDefault(false))
                        require(kind != null && SharedContent.parents[kind] != null && parent != null && parent.deletedRevision == null && parent.type == SharedContent.parents[kind])
                    }
                    if (byId.containsKey(entityId) || store.jdbc.queryForObject("SELECT COUNT(*) FROM shared_entities WHERE id=?", Long::class.java, entityId)!! > 0) resources.conflict()
                    val fields = SharedContent.normalize(kind!!, operation.fields)
                    val node = SharedNode(entityId!!, kind, parent!!.id, fields,
                        fields.keys.flatMap { listOf(it, SharedContent.group(kind, it)) }.associateWith { nextRevision }, nextRevision)
                    nodes += node; byId[node.id] = node; changed = true
                }
                SharedOperationType.UPDATE_FIELDS -> {
                    val node = byId[operation.entityId] ?: sharedValid { throw IllegalArgumentException("Entity does not belong to this resource") }
                    sharedValid { require(operation.fields.isNotEmpty() && operation.entityType == null && operation.parentId == null && operation.fields.keys.all { it in SharedContent.fields.getValue(node.type) }) }
                    if (node.deletedRevision == null) {
                        val values = operation.fields
                        if ("isBought" in values) {
                            sharedValid { require(node.type in setOf(SharedEntityType.ITEM, SharedEntityType.DAY)) }
                            updateBought(node, values.getValue("isBought"))
                        }
                        set(node, values - "isBought")
                    }
                }
                SharedOperationType.DELETE_ENTITY -> {
                    val node = byId[operation.entityId] ?: sharedValid { throw IllegalArgumentException("Entity does not belong to this resource") }
                    sharedValid { require(node.parentId != null && operation.fields.isEmpty() && operation.parentId == null && operation.entityType == null) }
                    if (node.deletedRevision == null) {
                        val deleted = mutableSetOf(node.id)
                        do { val size = deleted.size; nodes.filter { it.parentId in deleted }.forEach { deleted += it.id } } while (deleted.size != size)
                        nodes.filter { it.id in deleted && it.deletedRevision == null }.forEach { it.deletedRevision = nextRevision; changed = true }
                    }
                }
                SharedOperationType.RESET_PURCHASE_STATE -> {
                    sharedValid { require(row.type == SharedResourceType.SHOPPING_LIST && operation.entityId == null && operation.entityType == null && operation.parentId == null && operation.fields.isEmpty()) }
                    nodes.filter { it.type in setOf(SharedEntityType.ITEM, SharedEntityType.DAY) && it.deletedRevision == null }.forEach { node ->
                        if (node.createdRevision in (request.baseRevision + 1)..row.revision || (node.revisions["isBought"] ?: 0) in (request.baseRevision + 1)..row.revision) conflict(node, setOf("isBought"))
                        set(node, mapOf("isBought" to JsonPrimitive(false)))
                    }
                }
            }
            aggregate()
        }
        SharedContent.validate(row.type, nodes)
        if (changed) {
            nodes.forEach { store.save(id, it) }
            val deletedMeals = nodes.filter { it.type == SharedEntityType.MEAL && it.deletedRevision == nextRevision }
            val affectedAccounts = deletedMeals.flatMap { meal ->
                store.jdbc.query("SELECT account_id FROM personal_meal_preferences WHERE resource_id=? AND meal_id=?", { rs, _ -> rs.getString(1) }, id, meal.id)
            }.toSet()
            affectedAccounts.forEach { owner ->
                store.jdbc.update("UPDATE resource_preferences SET revision=revision+1,payload=jsonb_set(payload::jsonb,'{revision}',to_jsonb(revision+1))::text WHERE resource_id=? AND account_id=?", id, owner)
            }
            deletedMeals.forEach {
                store.jdbc.update("DELETE FROM personal_meal_preferences WHERE resource_id=? AND meal_id=?", id, it.id)
            }
            row.revision = nextRevision; row.updatedAt = System.currentTimeMillis(); store.save(row)
        }
        val ack = SharedOperationsAck(request.requestId, row.revision)
        store.jdbc.update("INSERT INTO resource_operations(resource_id,account_id,request_id,payload_hash,result,revision) VALUES (?,?,?,?,?,?)",
            id, account, request.requestId, hash, json.encodeToString(ack), ack.revision)
        return ack
    }
}
