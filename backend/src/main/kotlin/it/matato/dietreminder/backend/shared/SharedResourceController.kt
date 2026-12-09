package it.matato.dietreminder.backend.shared

import it.matato.dietreminder.common.model.*
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

@Tag(name = "Shared resources", description = "Disabled until collaborative clients and backup support are ready")
@RestController
@RequestMapping("/api/shared-resources")
@ConditionalOnProperty(name = ["collaboration.api-enabled"], havingValue = "true")
class SharedResourceController(private val resources: SharedResourceService, private val operations: SharedOperationService) {
    @GetMapping fun list(@AuthenticationPrincipal account: AccountDto) = resources.list(account.userId)
    @GetMapping("/{id}") fun get(@AuthenticationPrincipal account: AccountDto, @PathVariable id: String) = resources.get(account.userId, id)
    @GetMapping("/{id}/members") fun members(@AuthenticationPrincipal account: AccountDto, @PathVariable id: String) = resources.members(account.userId, id)
    @GetMapping("/{id}/preferences") fun preferences(@AuthenticationPrincipal account: AccountDto, @PathVariable id: String) = resources.preferences(account.userId, id)
    @PutMapping("/{id}/preferences") fun preferences(@AuthenticationPrincipal account: AccountDto, @PathVariable id: String, @RequestBody request: SharedPreferencesRequest) = resources.preferences(account.userId, id, request)
    @PatchMapping("/{id}/members/{member}") fun member(@AuthenticationPrincipal account: AccountDto, @PathVariable id: String, @PathVariable member: String, @RequestBody request: SharedMemberRequest) = resources.changeMember(account.userId, id, member, request.role)
    @DeleteMapping("/{id}/members/{member}") fun revoke(@AuthenticationPrincipal account: AccountDto, @PathVariable id: String, @PathVariable member: String) = resources.changeMember(account.userId, id, member, null)
    @PostMapping("/{id}/leave") fun leave(@AuthenticationPrincipal account: AccountDto, @PathVariable id: String) = resources.leave(account.userId, id)
    @PostMapping("/{id}/make-private") fun makePrivate(@AuthenticationPrincipal account: AccountDto, @PathVariable id: String) = resources.makePrivate(account.userId, id)
    @DeleteMapping("/{id}") fun delete(@AuthenticationPrincipal account: AccountDto, @PathVariable id: String) = resources.delete(account.userId, id)
    @PostMapping("/{id}/operations") fun operations(@AuthenticationPrincipal account: AccountDto, @PathVariable id: String, @RequestBody request: SharedOperationsRequest) = operations.apply(account.userId, id, request)
}
