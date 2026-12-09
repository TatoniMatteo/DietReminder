package it.matato.dietreminder.backend.shared

import it.matato.dietreminder.backend.error.ApiException
import it.matato.dietreminder.common.model.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.springframework.http.HttpStatus

internal fun <T> sharedValid(block: () -> T): T = try { block() } catch (ex: IllegalArgumentException) {
    throw ApiException(HttpStatus.BAD_REQUEST, "INVALID_SHARED_RESOURCE", ex.message ?: "Invalid shared resource")
}

internal data class SharedNode(val id: String, val type: SharedEntityType, val parentId: String?,
    var fields: JsonObject, var revisions: Map<String, Long>, val createdRevision: Long, var deletedRevision: Long? = null) {
    fun dto() = SharedEntityDto(id, type, parentId, fields)
}

internal object SharedContent {
    val json = Json { encodeDefaults = true }
    val fields = mapOf(
        SharedEntityType.DIET to setOf("name"),
        SharedEntityType.MEAL to setOf("dayOfWeek", "type", "referenceTimeMinutes", "description", "customTypeLabel"),
        SharedEntityType.COURSE to setOf("name", "order", "alternativeGroup", "description"),
        SharedEntityType.FOOD to setOf("name", "amount", "unit", "order"),
        SharedEntityType.SHOPPING_LIST to setOf("name", "createdAt"),
        SharedEntityType.ITEM to setOf("name", "amount", "unit", "isBought", "isCustom", "isFresh", "dayOfWeek", "category", "purchaseDayOfWeek"),
        SharedEntityType.DAY to setOf("dayOfWeek", "amount", "unit", "isBought", "purchaseDayOfWeek")
    )
    val parents = mapOf(SharedEntityType.MEAL to SharedEntityType.DIET, SharedEntityType.COURSE to SharedEntityType.MEAL,
        SharedEntityType.FOOD to SharedEntityType.COURSE, SharedEntityType.ITEM to SharedEntityType.SHOPPING_LIST,
        SharedEntityType.DAY to SharedEntityType.ITEM)

    fun group(type: SharedEntityType, field: String): String = when {
        type == SharedEntityType.MEAL && field in setOf("dayOfWeek", "type", "referenceTimeMinutes", "customTypeLabel") -> "@schedule"
        type in setOf(SharedEntityType.ITEM, SharedEntityType.DAY) && field in setOf("amount", "unit", "isFresh", "dayOfWeek", "purchaseDayOfWeek") -> "@quantity"
        else -> field
    }

    fun fromLegacy(type: SharedEntityType, value: JsonObject): JsonObject {
        val mapped = if (type == SharedEntityType.MEAL) value + ("referenceTimeMinutes" to value.getValue("timeMinutes")) else value
        return JsonObject(mapped.filterKeys { it in fields.getValue(type) })
    }

    fun normalize(type: SharedEntityType, value: JsonObject): JsonObject = sharedValid {
        require(value.keys.all { it in fields.getValue(type) }) { "Unknown entity field" }
        require(type != SharedEntityType.MEAL || "referenceTimeMinutes" in value) { "Missing reference time" }
        val legacy = JsonObject(value + if (type == SharedEntityType.MEAL) mapOf("timeMinutes" to value.getValue("referenceTimeMinutes")) else emptyMap())
        val base = JsonObject(legacy.filterKeys { it != "referenceTimeMinutes" } + mapOf(
            "id" to JsonPrimitive(1), "uuid" to JsonPrimitive("shared"), "dietId" to JsonPrimitive(1),
            "mealId" to JsonPrimitive(1), "courseId" to JsonPrimitive(1), "shoppingListId" to JsonPrimitive(1), "shoppingListItemId" to JsonPrimitive(1)))
        // Supply only the actual DTO keys: unknown fields are never accepted from callers.
        fun input(vararg keys: String) = JsonObject(base.filterKeys { it in keys || it in legacy.keys && it != "referenceTimeMinutes" })
        val result = when (type) {
            SharedEntityType.DIET -> json.encodeToJsonElement(json.decodeFromJsonElement<CloudDiet>(input("id", "uuid")))
            SharedEntityType.MEAL -> json.encodeToJsonElement(json.decodeFromJsonElement<CloudMeal>(input("id", "dietId")))
            SharedEntityType.COURSE -> json.encodeToJsonElement(json.decodeFromJsonElement<CloudCourse>(input("id", "mealId")))
            SharedEntityType.FOOD -> json.encodeToJsonElement(json.decodeFromJsonElement<CloudFood>(input("id", "courseId")))
            SharedEntityType.SHOPPING_LIST -> json.encodeToJsonElement(json.decodeFromJsonElement<CloudShoppingList>(JsonObject(input("id") + ("dietId" to JsonNull))))
            SharedEntityType.ITEM -> json.encodeToJsonElement(json.decodeFromJsonElement<CloudShoppingItem>(input("id", "shoppingListId")))
            SharedEntityType.DAY -> json.encodeToJsonElement(json.decodeFromJsonElement<CloudShoppingDay>(input("id", "shoppingListItemId")))
        }
        fromLegacy(type, result.jsonObject)
    }

    fun validate(type: SharedResourceType, nodes: Collection<SharedNode>) = sharedValid {
        val live = nodes.filter { it.deletedRevision == null }
        require(live.size in 1..50_000) { "Invalid entity count" }
        val rootType = SharedEntityType.valueOf(type.name)
        require(live.count { it.type == rootType && it.parentId == null } == 1) { "Invalid resource root" }
        val root = live.single { it.type == rootType }
        val ids = live.mapIndexed { index, node -> node.id to (index + 1).toLong() }.toMap()
        require(ids.size == live.size)
        val byId = live.associateBy { it.id }
        live.filter { it != root }.forEach { require(byId[it.parentId]?.type == parents[it.type]) { "Invalid entity parent" } }
        fun values(kind: SharedEntityType) = live.filter { it.type == kind }.map { node ->
            val p = node.parentId?.let { ids.getValue(it) }
            val f = if (kind == SharedEntityType.MEAL) node.fields - "referenceTimeMinutes" + ("timeMinutes" to node.fields.getValue("referenceTimeMinutes")) else node.fields
            val key = when (kind) {
                SharedEntityType.MEAL -> "dietId"; SharedEntityType.COURSE -> "mealId"; SharedEntityType.FOOD -> "courseId"
                SharedEntityType.ITEM -> "shoppingListId"; SharedEntityType.DAY -> "shoppingListItemId"; else -> null
            }
            JsonObject(f + mapOf("id" to JsonPrimitive(ids.getValue(node.id))) +
                (key?.let { mapOf(it to JsonPrimitive(p)) } ?: emptyMap()) +
                if (kind == SharedEntityType.DIET) mapOf("uuid" to JsonPrimitive(node.id)) else emptyMap())
        }
        WorkspaceSnapshot(
            diets = values(SharedEntityType.DIET).map { json.decodeFromJsonElement<CloudDiet>(it) },
            meals = values(SharedEntityType.MEAL).map { json.decodeFromJsonElement<CloudMeal>(it) },
            courses = values(SharedEntityType.COURSE).map { json.decodeFromJsonElement<CloudCourse>(it) },
            foods = values(SharedEntityType.FOOD).map { json.decodeFromJsonElement<CloudFood>(it) },
            lists = values(SharedEntityType.SHOPPING_LIST).map { json.decodeFromJsonElement<CloudShoppingList>(it) },
            items = values(SharedEntityType.ITEM).map { json.decodeFromJsonElement<CloudShoppingItem>(it) },
            days = values(SharedEntityType.DAY).map { json.decodeFromJsonElement<CloudShoppingDay>(it) }
        ).requireValid()
        require(live.all { node ->
            when (node.type) {
                SharedEntityType.DIET, SharedEntityType.MEAL, SharedEntityType.COURSE, SharedEntityType.FOOD -> type == SharedResourceType.DIET
                else -> type == SharedResourceType.SHOPPING_LIST
            }
        }) { "Wrong entity type for resource" }
        require(json.encodeToString(live.map { it.dto() }).toByteArray().size <= 8 * 1024 * 1024) { "Resource exceeds 8 MiB" }
    }
}
