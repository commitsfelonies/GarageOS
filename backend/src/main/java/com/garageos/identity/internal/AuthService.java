package com.garageos.identity.internal;

import com.garageos.identity.AccountRole;
import com.garageos.identity.AccountSummary;
import com.garageos.identity.AccountType;
import com.garageos.shared.audit.AuditService;
import com.garageos.shared.config.GarageOsProperties;
import com.garageos.shared.web.DomainException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
class AuthService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final AccountMembershipRepository membershipRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AccountService accountService;
    private final GarageOsProperties properties;
    private final AuditService auditService;

    AuthService(
        UserRepository userRepository,
        AccountRepository accountRepository,
        AccountMembershipRepository membershipRepository,
        RefreshTokenRepository refreshTokenRepository,
        PasswordEncoder passwordEncoder,
        JwtService jwtService,
        AccountService accountService,
        GarageOsProperties properties,
        AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
        this.membershipRepository = membershipRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.accountService = accountService;
        this.properties = properties;
        this.auditService = auditService;
    }

    @Transactional
    AuthResult register(String email, String password, String fullName, String phone) {
        String normalizedEmail = email.toLowerCase().trim();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw DomainException.conflict("An account with this email already exists");
        }

        UserEntity user = userRepository.save(
            new UserEntity(normalizedEmail, passwordEncoder.encode(password), fullName, phone)
        );

        AccountEntity personalAccount = accountRepository.save(
            new AccountEntity(fullName.trim() + "'s Garage", AccountType.PERSONAL, "INR", "KM", "L")
        );
        membershipRepository.save(new AccountMembershipEntity(personalAccount, user, AccountRole.OWNER));
        auditService.record(personalAccount.getId(), user.getId(), "USER", user.getId(), "USER_REGISTERED", null);

        return issueSession(user, UUID.randomUUID());
    }

    @Transactional
    AuthResult login(String email, String password) {
        UserEntity user = userRepository.findByEmailIgnoreCase(email.trim())
            .orElseThrow(() -> DomainException.unauthorized("Invalid email or password"));

        if (!user.isActive()
            || user.getPasswordHash() == null
            || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw DomainException.unauthorized("Invalid email or password");
        }

        return issueSession(user, UUID.randomUUID());
    }

    @Transactional(noRollbackFor = DomainException.class)
    AuthResult refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw DomainException.unauthorized("Missing refresh token");
        }

        String tokenHash = sha256Hex(rawRefreshToken);
        RefreshTokenEntity existing = refreshTokenRepository.findByTokenHash(tokenHash)
            .orElseThrow(() -> DomainException.unauthorized("Invalid refresh token"));

        Instant now = Instant.now();
        if (existing.isRevoked()) {
            // Token reuse detected: revoke entire token family immediately.
            refreshTokenRepository.revokeFamily(existing.getFamilyId(), now);
            auditService.record(null, existing.getUserId(), "REFRESH_TOKEN", existing.getId(), "TOKEN_REUSE_REVOKED", null);
            throw DomainException.unauthorized("Refresh token reuse detected; session revoked");
        }

        if (existing.isExpired(now)) {
            existing.revoke(now);
            throw DomainException.unauthorized("Refresh token expired");
        }

        UserEntity user = userRepository.findById(existing.getUserId())
            .filter(UserEntity::isActive)
            .orElseThrow(() -> DomainException.unauthorized("User account unavailable"));

        existing.revoke(now);
        return issueSession(user, existing.getFamilyId());
    }

    @Transactional
    void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        String tokenHash = sha256Hex(rawRefreshToken);
        refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token ->
            refreshTokenRepository.revokeFamily(token.getFamilyId(), Instant.now())
        );
    }

    @Transactional(readOnly = true)
    UserProfile getProfile(UUID userId) {
        UserEntity user = userRepository.findById(userId)
            .orElseThrow(() -> DomainException.notFound("User not found"));
        List<AccountSummary> accounts = accountService.listUserAccounts(userId);
        return toProfile(user, accounts);
    }

    @Transactional
    void deleteMyAccount(UUID userId, String password) {
        UserEntity user = userRepository.findById(userId)
            .orElseThrow(() -> DomainException.notFound("User not found"));

        if (user.getPasswordHash() == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw DomainException.unauthorized("Incorrect password confirmation");
        }

        List<AccountMembershipEntity> myMemberships = membershipRepository.findAllByUserIdWithAccount(userId);
        List<UUID> soloAccountIds = new java.util.ArrayList<>();

        for (AccountMembershipEntity m : myMemberships) {
            List<AccountMembershipEntity> accountMembers = membershipRepository.findAllByAccountIdWithUser(m.getAccount().getId());
            if (accountMembers.size() <= 1) {
                soloAccountIds.add(m.getAccount().getId());
            } else if (m.getRole() == AccountRole.OWNER) {
                boolean hasOtherOwner = accountMembers.stream()
                    .anyMatch(other -> !other.getUser().getId().equals(userId) && other.getRole() == AccountRole.OWNER);
                if (!hasOtherOwner) {
                    throw DomainException.conflict(
                        "Cannot delete profile while sole owner of shared account '" + m.getAccount().getName()
                            + "'. Remove members or promote another co-owner first."
                    );
                }
            }
        }

        auditService.record(null, userId, "USER", userId, "USER_ACCOUNT_DELETED", null);

        membershipRepository.deleteAll(myMemberships);
        membershipRepository.flush();

        for (UUID soloAccountId : soloAccountIds) {
            accountRepository.deleteById(soloAccountId);
        }
        accountRepository.flush();
        userRepository.delete(user);
    }

    @Transactional
    AuthResult createPasswordlessUserWithPersonalAccount(
        String email,
        String fullName,
        String phoneE164,
        boolean emailVerified,
        String auditEvent
    ) {
        String normalizedEmail = email.toLowerCase().trim();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw DomainException.conflict("An account with this email already exists");
        }
        if (phoneE164 != null && userRepository.existsByPhoneE164(phoneE164)) {
            throw DomainException.conflict("This mobile number is already linked to an account");
        }

        Instant now = Instant.now();
        UserEntity user = new UserEntity(normalizedEmail, null, fullName, phoneE164);
        if (phoneE164 != null) {
            user.linkVerifiedPhone(phoneE164, now);
        }
        if (emailVerified) {
            user.markEmailVerified(now);
        }
        user = userRepository.save(user);

        AccountEntity personalAccount = accountRepository.save(
            new AccountEntity(fullName.trim() + "'s Garage", AccountType.PERSONAL, "INR", "KM", "L")
        );
        membershipRepository.save(new AccountMembershipEntity(personalAccount, user, AccountRole.OWNER));
        auditService.record(personalAccount.getId(), user.getId(), "USER", user.getId(), auditEvent, null);

        return issueSession(user, UUID.randomUUID());
    }

    @Transactional
    AuthResult issueSession(UserEntity user, UUID familyId) {
        String accessToken = jwtService.generateAccessToken(user);
        String rawRefreshToken = generateOpaqueToken();
        Instant refreshExpiry = Instant.now().plus(properties.getSecurity().getRefreshTokenTtlDays(), ChronoUnit.DAYS);

        refreshTokenRepository.save(
            new RefreshTokenEntity(user.getId(), sha256Hex(rawRefreshToken), familyId, refreshExpiry)
        );

        List<AccountSummary> accounts = accountService.listUserAccounts(user.getId());
        return new AuthResult(accessToken, rawRefreshToken, toProfile(user, accounts));
    }

    private static UserProfile toProfile(UserEntity user, List<AccountSummary> accounts) {
        return new UserProfile(
            user.getId(),
            user.getEmail(),
            user.getFullName(),
            user.getPhone(),
            user.getPhoneE164(),
            user.getPhoneVerifiedAt() != null,
            user.getEmailVerifiedAt() != null,
            user.getPasswordHash() != null,
            accounts
        );
    }

    private static String generateOpaqueToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String sha256Hex(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    record UserProfile(
        UUID id,
        String email,
        String fullName,
        String phone,
        String phoneE164,
        boolean phoneVerified,
        boolean emailVerified,
        boolean hasPassword,
        List<AccountSummary> accounts
    ) {
    }

    record AuthResult(
        String accessToken,
        String rawRefreshToken,
        UserProfile user
    ) {
    }
}
