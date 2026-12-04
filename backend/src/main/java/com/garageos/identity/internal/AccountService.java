package com.garageos.identity.internal;

import com.garageos.identity.AccessLevel;
import com.garageos.identity.AccountAccessApi;
import com.garageos.identity.AccountRole;
import com.garageos.identity.AccountSummary;
import com.garageos.identity.AccountType;
import com.garageos.shared.audit.AuditService;
import com.garageos.shared.web.DomainException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
class AccountService implements AccountAccessApi {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final AccountRepository accountRepository;
    private final AccountMembershipRepository membershipRepository;
    private final AccountInvitationRepository invitationRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    AccountService(
        AccountRepository accountRepository,
        AccountMembershipRepository membershipRepository,
        AccountInvitationRepository invitationRepository,
        UserRepository userRepository,
        AuditService auditService,
        ObjectProvider<JavaMailSender> mailSenderProvider
    ) {
        this.accountRepository = accountRepository;
        this.membershipRepository = membershipRepository;
        this.invitationRepository = invitationRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.mailSenderProvider = mailSenderProvider;
    }

    @Override
    public boolean hasAccountAccess(UUID userId, UUID accountId, AccessLevel level) {
        return membershipRepository.findByAccountIdAndUserId(accountId, userId)
            .map(m -> m.getRole().satisfies(level))
            .orElse(false);
    }

    @Override
    public boolean isAccountOwner(UUID userId, UUID accountId) {
        return membershipRepository.findByAccountIdAndUserId(accountId, userId)
            .map(m -> m.getRole() == AccountRole.OWNER)
            .orElse(false);
    }

    @Override
    public List<AccountSummary> listUserAccounts(UUID userId) {
        return membershipRepository.findAllByUserIdWithAccount(userId).stream()
            .map(m -> new AccountSummary(
                m.getAccount().getId(),
                m.getAccount().getName(),
                m.getAccount().getAccountType(),
                m.getAccount().getCurrencyCode(),
                m.getAccount().getDistanceUnit(),
                m.getAccount().getVolumeUnit(),
                m.getRole()
            ))
            .toList();
    }

    @Override
    public Set<UUID> listAccessibleAccountIds(UUID userId) {
        return membershipRepository.findAllByUserIdWithAccount(userId).stream()
            .map(m -> m.getAccount().getId())
            .collect(Collectors.toSet());
    }

    @Override
    public boolean userExists(UUID userId) {
        return userRepository.existsById(userId);
    }

    @Override
    public List<String> listAdminEmailsForAccount(UUID accountId) {
        return membershipRepository.findAllByAccountIdWithUser(accountId).stream()
            .filter(m -> m.getRole().satisfies(AccessLevel.ADMIN) && m.getUser().isActive())
            .map(m -> m.getUser().getEmail())
            .distinct()
            .toList();
    }

    @Override
    public List<AccountMemberSummary> listAccountMembers(UUID accountId) {
        return membershipRepository.findAllByAccountIdWithUser(accountId).stream()
            .map(m -> new AccountMemberSummary(
                m.getUser().getId(),
                m.getUser().getEmail(),
                m.getUser().getFullName(),
                m.getRole()
            ))
            .toList();
    }

    @Transactional
    AccountSummary createAccount(
        UUID userId,
        String name,
        AccountType accountType,
        String currencyCode,
        String distanceUnit,
        String volumeUnit
    ) {
        UserEntity user = userRepository.findById(userId)
            .orElseThrow(() -> DomainException.notFound("User not found"));

        AccountEntity account = accountRepository.save(
            new AccountEntity(name, accountType, currencyCode, distanceUnit, volumeUnit)
        );
        membershipRepository.save(new AccountMembershipEntity(account, user, AccountRole.OWNER));

        return new AccountSummary(
            account.getId(),
            account.getName(),
            account.getAccountType(),
            account.getCurrencyCode(),
            account.getDistanceUnit(),
            account.getVolumeUnit(),
            AccountRole.OWNER
        );
    }

    List<MemberResponse> listMembers(UUID actorUserId, UUID accountId) {
        requireAdminAccess(actorUserId, accountId);
        return membershipRepository.findAllByAccountIdWithUser(accountId).stream()
            .map(m -> new MemberResponse(
                m.getUser().getId(),
                m.getUser().getEmail(),
                m.getUser().getFullName(),
                m.getRole(),
                m.getJoinedAt()
            ))
            .toList();
    }

    @Transactional
    MemberResponse addOrUpdateMember(UUID actorUserId, UUID accountId, String targetEmail, AccountRole role) {
        AccountMembershipEntity actorMembership = requireAdminAccess(actorUserId, accountId);

        if (role == AccountRole.OWNER && actorMembership.getRole() != AccountRole.OWNER) {
            throw DomainException.forbidden("Only an account owner can grant OWNER role");
        }

        UserEntity targetUser = userRepository.findByEmailIgnoreCase(targetEmail.trim())
            .orElseThrow(() -> DomainException.notFound("No registered user found with that email"));

        AccountEntity account = actorMembership.getAccount();
        AccountMembershipEntity membership = membershipRepository.findByAccountIdAndUserId(accountId, targetUser.getId())
            .map(existing -> {
                if (existing.getRole() == AccountRole.OWNER && actorMembership.getRole() != AccountRole.OWNER) {
                    throw DomainException.forbidden("Only an account owner can modify an owner membership");
                }
                existing.setRole(role);
                return existing;
            })
            .orElseGet(() -> new AccountMembershipEntity(account, targetUser, role));

        AccountMembershipEntity saved = membershipRepository.save(membership);
        auditService.record(
            accountId,
            actorUserId,
            "ACCOUNT_MEMBERSHIP",
            targetUser.getId(),
            "MEMBER_UPSERTED",
            "{\"role\":\"" + saved.getRole() + "\"}"
        );
        return new MemberResponse(
            targetUser.getId(),
            targetUser.getEmail(),
            targetUser.getFullName(),
            saved.getRole(),
            saved.getJoinedAt()
        );
    }

    @Transactional
    void removeMember(UUID actorUserId, UUID accountId, UUID memberUserId) {
        AccountMembershipEntity actorMembership = requireAdminAccess(actorUserId, accountId);
        AccountMembershipEntity targetMembership = membershipRepository.findByAccountIdAndUserId(accountId, memberUserId)
            .orElseThrow(() -> DomainException.notFound("Account membership not found"));

        if (targetMembership.getRole() == AccountRole.OWNER) {
            long ownerCount = membershipRepository.findAllByAccountIdWithUser(accountId).stream()
                .filter(m -> m.getRole() == AccountRole.OWNER)
                .count();
            if (ownerCount <= 1) {
                throw DomainException.conflict("Cannot remove the last owner of an account");
            }
            if (actorMembership.getRole() != AccountRole.OWNER) {
                throw DomainException.forbidden("Only an account owner can remove another owner");
            }
        }

        membershipRepository.delete(targetMembership);
        auditService.record(
            accountId,
            actorUserId,
            "ACCOUNT_MEMBERSHIP",
            memberUserId,
            "MEMBER_REMOVED",
            null
        );
    }

    List<InvitationResponse> listAccountInvitations(UUID actorUserId, UUID accountId) {
        requireAdminAccess(actorUserId, accountId);
        return invitationRepository.findAllByAccountIdOrderByCreatedAtDesc(accountId).stream()
            .filter(i -> "PENDING".equals(i.getStatus()))
            .map(i -> InvitationResponse.from(i, true))
            .toList();
    }

    @Transactional
    InviteActionResult inviteMember(UUID actorUserId, UUID accountId, String targetEmail, AccountRole role) {
        AccountMembershipEntity actorMembership = requireAdminAccess(actorUserId, accountId);
        if (role == AccountRole.OWNER && actorMembership.getRole() != AccountRole.OWNER) {
            throw DomainException.forbidden("Only an account owner can invite an OWNER");
        }

        String normalizedEmail = targetEmail.trim().toLowerCase();
        Optional<UserEntity> existingUser = userRepository.findByEmailIgnoreCase(normalizedEmail);
        if (existingUser.isPresent()) {
            MemberResponse member = addOrUpdateMember(actorUserId, accountId, normalizedEmail, role);
            return new InviteActionResult("ADDED_DIRECTLY", member, null);
        }

        List<AccountInvitationEntity> existingPending = invitationRepository
            .findAllByAccountIdAndEmailIgnoreCaseAndStatus(accountId, normalizedEmail, "PENDING");
        existingPending.forEach(AccountInvitationEntity::markRevoked);
        if (!existingPending.isEmpty()) {
            invitationRepository.saveAll(existingPending);
        }

        byte[] tokenBytes = new byte[24];
        SECURE_RANDOM.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);

        AccountInvitationEntity saved = invitationRepository.save(new AccountInvitationEntity(
            actorMembership.getAccount(),
            normalizedEmail,
            role,
            token,
            actorUserId,
            Instant.now().plus(7, ChronoUnit.DAYS)
        ));

        auditService.record(
            accountId,
            actorUserId,
            "ACCOUNT_INVITATION",
            saved.getId(),
            "INVITATION_CREATED",
            "{\"email\":\"" + normalizedEmail + "\",\"role\":\"" + role.name() + "\"}"
        );
        sendInvitationEmail(actorMembership.getAccount().getName(), normalizedEmail, role, token);

        return new InviteActionResult("PENDING_INVITE", null, InvitationResponse.from(saved, true));
    }

    @Transactional
    void revokeInvitation(UUID actorUserId, UUID accountId, UUID invitationId) {
        requireAdminAccess(actorUserId, accountId);
        AccountInvitationEntity invitation = invitationRepository.findByIdAndAccountId(invitationId, accountId)
            .orElseThrow(() -> DomainException.notFound("Invitation not found"));
        invitation.markRevoked();
        invitationRepository.save(invitation);
        auditService.record(accountId, actorUserId, "ACCOUNT_INVITATION", invitationId, "INVITATION_REVOKED", null);
    }

    List<InvitationResponse> listPendingInvitationsForUser(UUID userId) {
        UserEntity user = userRepository.findById(userId)
            .orElseThrow(() -> DomainException.notFound("User not found"));
        Instant now = Instant.now();
        return invitationRepository
            .findAllByEmailIgnoreCaseAndStatusOrderByCreatedAtDesc(user.getEmail(), "PENDING")
            .stream()
            .filter(i -> i.isPendingAt(now))
            .map(i -> InvitationResponse.from(i, true))
            .toList();
    }

    @Transactional
    AccountSummary acceptInvitation(UUID userId, String token) {
        UserEntity user = userRepository.findById(userId)
            .orElseThrow(() -> DomainException.notFound("User not found"));

        AccountInvitationEntity invitation = invitationRepository.findByToken(token.trim())
            .orElseThrow(() -> DomainException.notFound("Invitation token was not found"));

        if (!invitation.isPendingAt(Instant.now())) {
            throw DomainException.conflict("This invitation is no longer valid or has expired");
        }
        if (!invitation.getEmail().equalsIgnoreCase(user.getEmail())) {
            throw DomainException.forbidden("This invitation was issued for a different email address");
        }

        AccountEntity account = invitation.getAccount();
        AccountMembershipEntity membership = membershipRepository
            .findByAccountIdAndUserId(account.getId(), userId)
            .map(existing -> {
                existing.setRole(invitation.getRole());
                return existing;
            })
            .orElseGet(() -> new AccountMembershipEntity(account, user, invitation.getRole()));
        membershipRepository.save(membership);

        invitation.markAccepted();
        invitationRepository.save(invitation);

        auditService.record(
            account.getId(),
            userId,
            "ACCOUNT_INVITATION",
            invitation.getId(),
            "INVITATION_ACCEPTED",
            "{\"role\":\"" + invitation.getRole().name() + "\"}"
        );

        return new AccountSummary(
            account.getId(),
            account.getName(),
            account.getAccountType(),
            account.getCurrencyCode(),
            account.getDistanceUnit(),
            account.getVolumeUnit(),
            membership.getRole()
        );
    }

    List<AuditService.AuditEntry> listAccountActivity(UUID userId, UUID accountId) {
        if (!hasAccountAccess(userId, accountId, AccessLevel.READ)) {
            throw DomainException.forbidden("You do not have access to this account");
        }
        return auditService.listRecentForAccount(accountId, 50);
    }

    private void sendInvitationEmail(String accountName, String recipientEmail, AccountRole role, String token) {
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            return;
        }
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setTo(recipientEmail);
            msg.setSubject("GarageOS Invitation: " + accountName);
            msg.setText(
                "You have been invited to join \"" + accountName + "\" on GarageOS with role " + role.name()
                    + ".\n\nRegister or sign in with this email address and accept your invitation code: " + token
            );
            sender.send(msg);
        } catch (Exception ex) {
            log.debug("Optional SMTP invitation email not sent: {}", ex.getMessage());
        }
    }

    private AccountMembershipEntity requireAdminAccess(UUID userId, UUID accountId) {
        AccountMembershipEntity membership = membershipRepository.findByAccountIdAndUserId(accountId, userId)
            .orElseThrow(() -> DomainException.forbidden("You do not have access to this account"));
        if (!membership.getRole().satisfies(AccessLevel.ADMIN)) {
            throw DomainException.forbidden("Admin permission is required on this account");
        }
        return membership;
    }

    record MemberResponse(
        UUID userId,
        String email,
        String fullName,
        AccountRole role,
        Instant joinedAt
    ) {
    }

    record InvitationResponse(
        UUID id,
        UUID accountId,
        String accountName,
        String email,
        AccountRole role,
        String status,
        String token,
        Instant expiresAt,
        Instant createdAt
    ) {
        static InvitationResponse from(AccountInvitationEntity e, boolean includeToken) {
            return new InvitationResponse(
                e.getId(),
                e.getAccount().getId(),
                e.getAccount().getName(),
                e.getEmail(),
                e.getRole(),
                e.getStatus(),
                includeToken ? e.getToken() : null,
                e.getExpiresAt(),
                e.getCreatedAt()
            );
        }
    }

    record InviteActionResult(
        String outcome,
        MemberResponse member,
        InvitationResponse invitation
    ) {
    }
}
