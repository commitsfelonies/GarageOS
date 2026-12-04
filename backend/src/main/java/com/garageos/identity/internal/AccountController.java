package com.garageos.identity.internal;

import com.garageos.identity.AccountRole;
import com.garageos.identity.AccountSummary;
import com.garageos.identity.AccountType;
import com.garageos.shared.audit.AuditService;
import com.garageos.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/accounts")
class AccountController {

    private final AccountService accountService;

    AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping
    List<AccountSummary> listAccounts() {
        return accountService.listUserAccounts(SecurityUtils.requireCurrentUserId());
    }

    @PostMapping
    ResponseEntity<AccountSummary> createAccount(@Valid @RequestBody CreateAccountRequest request) {
        AccountSummary created = accountService.createAccount(
            SecurityUtils.requireCurrentUserId(),
            request.name(),
            request.accountType(),
            request.currencyCode(),
            request.distanceUnit(),
            request.volumeUnit()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{accountId}/members")
    List<AccountService.MemberResponse> listMembers(@PathVariable UUID accountId) {
        return accountService.listMembers(SecurityUtils.requireCurrentUserId(), accountId);
    }

    @PostMapping("/{accountId}/members")
    AccountService.MemberResponse addOrUpdateMember(
        @PathVariable UUID accountId,
        @Valid @RequestBody UpsertMemberRequest request
    ) {
        return accountService.addOrUpdateMember(
            SecurityUtils.requireCurrentUserId(),
            accountId,
            request.email(),
            request.role()
        );
    }

    @DeleteMapping("/{accountId}/members/{memberUserId}")
    ResponseEntity<Void> removeMember(
        @PathVariable UUID accountId,
        @PathVariable UUID memberUserId
    ) {
        accountService.removeMember(SecurityUtils.requireCurrentUserId(), accountId, memberUserId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{accountId}/invitations")
    List<AccountService.InvitationResponse> listInvitations(@PathVariable UUID accountId) {
        return accountService.listAccountInvitations(SecurityUtils.requireCurrentUserId(), accountId);
    }

    @PostMapping("/{accountId}/invitations")
    AccountService.InviteActionResult inviteMember(
        @PathVariable UUID accountId,
        @Valid @RequestBody UpsertMemberRequest request
    ) {
        return accountService.inviteMember(
            SecurityUtils.requireCurrentUserId(),
            accountId,
            request.email(),
            request.role()
        );
    }

    @DeleteMapping("/{accountId}/invitations/{invitationId}")
    ResponseEntity<Void> revokeInvitation(
        @PathVariable UUID accountId,
        @PathVariable UUID invitationId
    ) {
        accountService.revokeInvitation(SecurityUtils.requireCurrentUserId(), accountId, invitationId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/invitations/pending")
    List<AccountService.InvitationResponse> listMyPendingInvitations() {
        return accountService.listPendingInvitationsForUser(SecurityUtils.requireCurrentUserId());
    }

    @PostMapping("/invitations/{token}/accept")
    AccountSummary acceptInvitation(@PathVariable String token) {
        return accountService.acceptInvitation(SecurityUtils.requireCurrentUserId(), token);
    }

    @GetMapping("/{accountId}/activity")
    List<AuditService.AuditEntry> listAccountActivity(@PathVariable UUID accountId) {
        return accountService.listAccountActivity(SecurityUtils.requireCurrentUserId(), accountId);
    }

    record CreateAccountRequest(
        @NotBlank @Size(min = 2, max = 150) String name,
        @NotNull AccountType accountType,
        @Pattern(regexp = "^[A-Za-z]{3}$") String currencyCode,
        @Pattern(regexp = "^(KM|MI|km|mi)$") String distanceUnit,
        @Pattern(regexp = "^(L|GAL|l|gal)$") String volumeUnit
    ) {
    }

    record UpsertMemberRequest(
        @NotBlank @Email String email,
        @NotNull AccountRole role
    ) {
    }
}
