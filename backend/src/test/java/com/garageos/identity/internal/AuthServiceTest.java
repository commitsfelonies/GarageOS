package com.garageos.identity.internal;

import com.garageos.identity.AccountRole;
import com.garageos.identity.AccountSummary;
import com.garageos.identity.AccountType;
import com.garageos.shared.audit.AuditService;
import com.garageos.shared.config.GarageOsProperties;
import com.garageos.shared.web.DomainException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private AccountMembershipRepository membershipRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private AccountService accountService;

    @Mock
    private AuditService auditService;

    private AuthService authService;
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        GarageOsProperties properties = new GarageOsProperties();
        properties.getSecurity().setJwtSecret("unit-test-secret-key-with-at-least-64-characters-for-hs256-signing");
        properties.getSecurity().setAccessTokenTtlMinutes(15);
        properties.getSecurity().setRefreshTokenTtlDays(14);

        passwordEncoder = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
        JwtService jwtService = new JwtService(properties);

        authService = new AuthService(
            userRepository,
            accountRepository,
            membershipRepository,
            refreshTokenRepository,
            passwordEncoder,
            jwtService,
            accountService,
            properties,
            auditService
        );
    }

    @Test
    void registerHashesPasswordWithArgon2idAndIssuesSession() {
        when(userRepository.existsByEmailIgnoreCase("owner@garageos.test")).thenReturn(false);
        when(userRepository.save(any(UserEntity.class))).thenAnswer(inv -> {
            UserEntity u = inv.getArgument(0);
            try {
                var idField = UserEntity.class.getDeclaredField("id");
                idField.setAccessible(true);
                idField.set(u, UUID.randomUUID());
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
            return u;
        });
        when(accountRepository.save(any(AccountEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(accountService.listUserAccounts(any())).thenReturn(List.of(
            new AccountSummary(UUID.randomUUID(), "Aarav's Garage", AccountType.PERSONAL, "INR", "KM", "L", AccountRole.OWNER)
        ));

        AuthService.AuthResult result = authService.register(
            "Owner@GarageOS.test",
            "StrongPass!2026",
            "Aarav Mehta",
            "+919876543210"
        );

        assertThat(result.accessToken()).isNotBlank();
        assertThat(result.rawRefreshToken()).isNotBlank();
        assertThat(result.user().email()).isEqualTo("owner@garageos.test");
        verify(refreshTokenRepository).save(any(RefreshTokenEntity.class));
    }

    @Test
    void refreshRevokesEntireTokenFamilyOnReplay() {
        UUID familyId = UUID.randomUUID();
        RefreshTokenEntity alreadyRevoked = new RefreshTokenEntity(
            UUID.randomUUID(),
            "hashed",
            familyId,
            Instant.now().plusSeconds(3600)
        );
        alreadyRevoked.revoke(Instant.now().minusSeconds(60));

        when(refreshTokenRepository.findByTokenHash(any())).thenReturn(Optional.of(alreadyRevoked));

        assertThatThrownBy(() -> authService.refresh("replayed-raw-token"))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("reuse detected");

        verify(refreshTokenRepository).revokeFamily(eq(familyId), any(Instant.class));
    }
}
