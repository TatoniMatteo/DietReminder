package it.matato.dietreminder.backend.shared

import it.matato.dietreminder.backend.auth.AuthRateLimiter
import it.matato.dietreminder.common.model.*
import jakarta.servlet.http.HttpServletRequest
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/auth/deletion")
@ConditionalOnProperty(name = ["collaboration.api-enabled"], havingValue = "true")
class SharedAccountDeletionController(private val deletion: SharedAccountDeletionService, private val attempts: AuthRateLimiter) {
    @GetMapping fun summary(@AuthenticationPrincipal account: AccountDto) = deletion.summary(account.userId)
    @PostMapping fun delete(@AuthenticationPrincipal account: AccountDto, @RequestBody request: SharedAccountDeletionRequest, http: HttpServletRequest) {
        attempts.check("deletion:${http.remoteAddr}")
        attempts.check("deletion:${account.userId}")
        deletion.delete(account.userId, request)
    }
}
