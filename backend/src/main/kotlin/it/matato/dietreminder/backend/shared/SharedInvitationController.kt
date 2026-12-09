package it.matato.dietreminder.backend.shared

import it.matato.dietreminder.backend.auth.AuthRateLimiter
import it.matato.dietreminder.common.model.*
import jakarta.servlet.http.HttpServletRequest
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/shared-resources")
@ConditionalOnProperty(name = ["collaboration.api-enabled"], havingValue = "true")
class SharedInvitationController(private val invitations: SharedInvitationService, private val attempts: AuthRateLimiter) {
    private fun limit(account: AccountDto, http: HttpServletRequest) {
        attempts.check("invitations:${http.remoteAddr}")
        attempts.check("invitations:${account.userId}")
    }
    @PostMapping("/invitations")
    fun create(@AuthenticationPrincipal account: AccountDto, @RequestBody request: SharedInvitationRequest, http: HttpServletRequest): SharedInvitationDto {
        limit(account, http); return invitations.create(account.userId, request)
    }
    @GetMapping("/{id}/invitations")
    fun list(@AuthenticationPrincipal account: AccountDto, @PathVariable id: String) = invitations.list(account.userId, id)
    @PostMapping("/invitations/{id}/resend")
    fun resend(@AuthenticationPrincipal account: AccountDto, @PathVariable id: String, http: HttpServletRequest): SharedInvitationDto {
        limit(account, http); return invitations.resend(account.userId, id)
    }
    @DeleteMapping("/invitations/{id}")
    fun revoke(@AuthenticationPrincipal account: AccountDto, @PathVariable id: String) = invitations.revoke(account.userId, id)
    @PostMapping("/invitations/preview")
    fun preview(@AuthenticationPrincipal account: AccountDto, @RequestBody request: SharedInvitationToken, http: HttpServletRequest): SharedInvitationPreview {
        limit(account, http); return invitations.preview(account.userId, request.token)
    }
    @PostMapping("/invitations/accept")
    fun accept(@AuthenticationPrincipal account: AccountDto, @RequestBody request: SharedInvitationAccept, http: HttpServletRequest): SharedInvitationDto {
        limit(account, http); return invitations.accept(account.userId, request)
    }
    @PostMapping("/invitations/reject")
    fun reject(@AuthenticationPrincipal account: AccountDto, @RequestBody request: SharedInvitationToken, http: HttpServletRequest) {
        limit(account, http); invitations.reject(account.userId, request.token)
    }
}
