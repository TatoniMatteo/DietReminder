package it.matato.dietreminder.common.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable enum class SharedResourceType { DIET, SHOPPING_LIST }
@Serializable enum class SharedRole { OWNER, EDITOR, VIEWER }
@Serializable enum class SharedEntityType { DIET, MEAL, COURSE, FOOD, SHOPPING_LIST, ITEM, DAY }
@Serializable enum class SharedOperationType { CREATE_ENTITY, UPDATE_FIELDS, DELETE_ENTITY, RESET_PURCHASE_STATE }
@Serializable data class SharedEntityDto(val id: String, val type: SharedEntityType, val parentId: String? = null, val fields: JsonObject)
@Serializable data class SharedResourceDto(val id: String, val type: SharedResourceType, val role: SharedRole,
    val revision: Long, val aclRevision: Long, val createdAt: Long, val updatedAt: Long,
    val entities: List<SharedEntityDto>, val sourceDietId: String? = null)
@Serializable data class SharedMemberDto(val accountId: String, val name: String, val role: SharedRole)
@Serializable data class PersonalMealPreferenceDto(val mealId: String, val personalTimeMinutes: Int? = null, val notificationEnabled: Boolean = true)
@Serializable data class SharedPreferencesDto(val revision: Long = 0, val active: Boolean = false,
    val disabledNotificationDays: String = "", val remindersEnabled: Boolean = false, val reminderTimeMinutes: Int = 1080,
    val filters: JsonObject = JsonObject(emptyMap()), val meals: List<PersonalMealPreferenceDto> = emptyList())
@Serializable data class SharedPreferencesRequest(val baseRevision: Long, val preferences: SharedPreferencesDto)
@Serializable data class SharedMemberRequest(val role: SharedRole)
@Serializable data class SharedOperationDto(val type: SharedOperationType, val entityId: String? = null,
    val entityType: SharedEntityType? = null, val parentId: String? = null, val fields: JsonObject = JsonObject(emptyMap()))
@Serializable data class SharedOperationsRequest(val requestId: String, val baseRevision: Long, val operations: List<SharedOperationDto>)
@Serializable data class SharedOperationsAck(val requestId: String, val revision: Long)
@Serializable data class SharedConflictDto(val revision: Long, val entityId: String, val currentFields: Map<String, JsonElement>)
