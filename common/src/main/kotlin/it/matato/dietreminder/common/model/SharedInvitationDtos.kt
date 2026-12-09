package it.matato.dietreminder.common.model

import kotlinx.serialization.Serializable

@Serializable enum class SharedInvitationType { EMAIL, LINK }
@Serializable enum class SharedInvitationStatus { PENDING, ACCEPTED, REJECTED, REVOKED, EXPIRED }
@Serializable enum class SharedInvitationDelivery { NOT_REQUIRED, QUEUED, SENT, FAILED }
@Serializable data class SharedPrivateReference(val type: SharedResourceType, val localId: Long)
@Serializable data class SharedInvitationRequest(val requestId: String, val type: SharedInvitationType,
    val role: SharedRole = SharedRole.EDITOR, val resourceId: String? = null,
    val privateReference: SharedPrivateReference? = null, val recipientEmail: String? = null)
@Serializable data class SharedInvitationDto(val id: String, val resourceId: String, val type: SharedInvitationType,
    val role: SharedRole, val status: SharedInvitationStatus, val expiresAt: Long,
    val recipientEmail: String? = null, val link: String? = null, val accessGranted: Boolean = false,
    val delivery: SharedInvitationDelivery = SharedInvitationDelivery.NOT_REQUIRED)
@Serializable data class SharedInvitationToken(val token: String)
@Serializable data class SharedInvitationAccept(val token: String, val requestId: String)
@Serializable data class SharedInvitationPreview(val id: String, val resourceType: SharedResourceType,
    val role: SharedRole, val status: SharedInvitationStatus, val expiresAt: Long, val alreadyMember: Boolean)
@Serializable data class SharedAccountDeletionSummary(val diets: Int, val shoppingLists: Int, val confirmationVersion: String)
@Serializable data class SharedAccountDeletionRequest(val confirmed: Boolean, val confirmationVersion: String,
    val currentPassword: String? = null, val googleIdToken: String? = null)
