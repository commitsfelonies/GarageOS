package com.garageos.identity.internal;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.garageos.shared.audit.AuditService;
import com.garageos.shared.config.GarageOsProperties;
import com.garageos.shared.web.DomainException;
import com.webauthn4j.WebAuthnManager;
import com.webauthn4j.converter.AttestedCredentialDataConverter;
import com.webauthn4j.converter.util.ObjectConverter;
import com.webauthn4j.credential.CredentialRecord;
import com.webauthn4j.credential.CredentialRecordImpl;
import com.webauthn4j.data.AuthenticationData;
import com.webauthn4j.data.AuthenticationParameters;
import com.webauthn4j.data.AuthenticatorTransport;
import com.webauthn4j.data.PublicKeyCredentialParameters;
import com.webauthn4j.data.PublicKeyCredentialType;
import com.webauthn4j.data.RegistrationData;
import com.webauthn4j.data.RegistrationParameters;
import com.webauthn4j.data.attestation.authenticator.AttestedCredentialData;
import com.webauthn4j.data.attestation.statement.COSEAlgorithmIdentifier;
import com.webauthn4j.data.attestation.statement.NoneAttestationStatement;
import com.webauthn4j.data.client.Origin;
import com.webauthn4j.data.client.challenge.DefaultChallenge;
import com.webauthn4j.server.ServerProperty;
import com.webauthn4j.util.Base64UrlUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
class WebAuthnService {

    private static final String CEREMONY_REGISTRATION = "REGISTRATION";
    private static final String CEREMONY_AUTHENTICATION = "AUTHENTICATION";
    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {};

    private final WebAuthnCredentialRepository credentialRepository;
    private final WebAuthnChallengeRepository challengeRepository;
    private final UserRepository userRepository;
    private final AuthService authService;
    private final GarageOsProperties properties;
    private final ObjectMapper objectMapper;
    private final AuditService auditService;

    private final WebAuthnManager webAuthnManager;
    private final AttestedCredentialDataConverter attestedCredentialDataConverter;

    WebAuthnService(
        WebAuthnCredentialRepository credentialRepository,
        WebAuthnChallengeRepository challengeRepository,
        UserRepository userRepository,
        AuthService authService,
        GarageOsProperties properties,
        ObjectMapper objectMapper,
        AuditService auditService
    ) {
        this.credentialRepository = credentialRepository;
        this.challengeRepository = challengeRepository;
        this.userRepository = userRepository;
        this.authService = authService;
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.auditService = auditService;

        ObjectConverter converter = new ObjectConverter();
        this.webAuthnManager = WebAuthnManager.createNonStrictWebAuthnManager(converter);
        this.attestedCredentialDataConverter = new AttestedCredentialDataConverter(converter);
    }

    @Transactional(readOnly = true)
    List<PasskeySummary> listPasskeys(UUID userId) {
        return credentialRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
            .map(this::toSummary)
            .toList();
    }

    @Transactional
    RegistrationOptionsResponse beginRegistration(UUID userId) {
        UserEntity user = userRepository.findById(userId)
            .orElseThrow(() -> DomainException.notFound("User not found"));

        DefaultChallenge challenge = new DefaultChallenge();
        String challengeB64 = Base64UrlUtil.encodeToString(challenge.getValue());
        long ttl = Math.max(60L, properties.getAuth().getWebauthn().getChallengeTtlSeconds());
        challengeRepository.save(new WebAuthnChallengeEntity(
            challengeB64,
            userId,
            CEREMONY_REGISTRATION,
            Instant.now().plusSeconds(ttl)
        ));

        List<CredentialDescriptor> excludeCredentials = credentialRepository.findByUserIdOrderByCreatedAtDesc(userId)
            .stream()
            .map(c -> new CredentialDescriptor("public-key", c.getCredentialId(), parseTransports(c.getTransportsJson())))
            .toList();

        GarageOsProperties.Auth.WebAuthn webauthn = properties.getAuth().getWebauthn();
        return new RegistrationOptionsResponse(
            challengeB64,
            new RpDescriptor(webauthn.getRpId(), webauthn.getRpName()),
            new UserDescriptor(
                Base64UrlUtil.encodeToString(user.getId().toString().getBytes(StandardCharsets.UTF_8)),
                user.getEmail(),
                user.getFullName()
            ),
            List.of(
                new PubKeyCredParam("public-key", -7),
                new PubKeyCredParam("public-key", -257)
            ),
            ttl * 1000L,
            excludeCredentials,
            new AuthenticatorSelection("preferred", "preferred"),
            "none"
        );
    }

    @Transactional(noRollbackFor = DomainException.class)
    PasskeySummary finishRegistration(UUID userId, String label, String credentialJson) {
        if (credentialJson == null || credentialJson.isBlank()) {
            throw DomainException.badRequest("Passkey attestation payload is required");
        }
        try {
            RegistrationData registrationData = webAuthnManager.parseRegistrationResponseJSON(credentialJson);
            String challengeB64 = Base64UrlUtil.encodeToString(
                registrationData.getCollectedClientData().getChallenge().getValue()
            );

            WebAuthnChallengeEntity challengeEntity = challengeRepository
                .findByChallengeAndCeremonyType(challengeB64, CEREMONY_REGISTRATION)
                .orElseThrow(() -> DomainException.unauthorized("Invalid or expired passkey registration challenge"));

            Instant now = Instant.now();
            if (challengeEntity.isConsumed()
                || challengeEntity.isExpired(now)
                || !userId.equals(challengeEntity.getUserId())) {
                throw DomainException.unauthorized("Passkey registration challenge has expired or does not match user");
            }

            ServerProperty serverProperty = buildServerProperty(challengeEntity.getChallenge());
            List<PublicKeyCredentialParameters> pubKeyParams = List.of(
                new PublicKeyCredentialParameters(PublicKeyCredentialType.PUBLIC_KEY, COSEAlgorithmIdentifier.ES256),
                new PublicKeyCredentialParameters(PublicKeyCredentialType.PUBLIC_KEY, COSEAlgorithmIdentifier.RS256)
            );

            RegistrationData verified = webAuthnManager.verify(
                registrationData,
                new RegistrationParameters(serverProperty, pubKeyParams, false, false)
            );
            challengeEntity.consume(now);
            challengeRepository.save(challengeEntity);

            AttestedCredentialData attestedData = verified.getAttestationObject()
                .getAuthenticatorData()
                .getAttestedCredentialData();
            String credentialIdB64 = Base64UrlUtil.encodeToString(attestedData.getCredentialId());
            if (credentialRepository.findByCredentialId(credentialIdB64).isPresent()) {
                throw DomainException.conflict("This passkey credential is already registered");
            }

            String serializedAttested = Base64UrlUtil.encodeToString(
                attestedCredentialDataConverter.convert(attestedData)
            );
            String aaguid = attestedData.getAaguid() != null ? attestedData.getAaguid().toString() : null;
            List<String> transports = verified.getTransports() != null
                ? verified.getTransports().stream().map(AuthenticatorTransport::getValue).toList()
                : List.of();
            long signCount = verified.getAttestationObject().getAuthenticatorData().getSignCount();

            WebAuthnCredentialEntity saved = credentialRepository.save(new WebAuthnCredentialEntity(
                userId,
                credentialIdB64,
                serializedAttested,
                signCount,
                aaguid,
                serializeTransports(transports),
                label
            ));

            auditService.record(null, userId, "PASSKEY", saved.getId(), "PASSKEY_REGISTERED", null);
            return toSummary(saved);
        } catch (DomainException ex) {
            throw ex;
        } catch (Exception ex) {
            throw DomainException.badRequest("Unable to verify passkey registration: " + ex.getMessage());
        }
    }

    @Transactional
    AuthenticationOptionsResponse beginAuthentication(String optionalEmail) {
        UUID hintedUserId = null;
        List<CredentialDescriptor> allowCredentials = List.of();
        if (optionalEmail != null && !optionalEmail.isBlank()) {
            Optional<UserEntity> userOpt = userRepository.findByEmailIgnoreCase(optionalEmail.trim());
            if (userOpt.isPresent() && userOpt.get().isActive()) {
                hintedUserId = userOpt.get().getId();
                allowCredentials = credentialRepository.findByUserIdOrderByCreatedAtDesc(hintedUserId).stream()
                    .map(c -> new CredentialDescriptor("public-key", c.getCredentialId(), parseTransports(c.getTransportsJson())))
                    .toList();
            }
        }

        DefaultChallenge challenge = new DefaultChallenge();
        String challengeB64 = Base64UrlUtil.encodeToString(challenge.getValue());
        long ttl = Math.max(60L, properties.getAuth().getWebauthn().getChallengeTtlSeconds());
        challengeRepository.save(new WebAuthnChallengeEntity(
            challengeB64,
            hintedUserId,
            CEREMONY_AUTHENTICATION,
            Instant.now().plusSeconds(ttl)
        ));

        return new AuthenticationOptionsResponse(
            challengeB64,
            ttl * 1000L,
            properties.getAuth().getWebauthn().getRpId(),
            allowCredentials,
            "preferred"
        );
    }

    @Transactional(noRollbackFor = DomainException.class)
    AuthService.AuthResult finishAuthentication(String credentialJson) {
        if (credentialJson == null || credentialJson.isBlank()) {
            throw DomainException.badRequest("Passkey assertion payload is required");
        }
        try {
            AuthenticationData authData = webAuthnManager.parseAuthenticationResponseJSON(credentialJson);
            String challengeB64 = Base64UrlUtil.encodeToString(
                authData.getCollectedClientData().getChallenge().getValue()
            );

            WebAuthnChallengeEntity challengeEntity = challengeRepository
                .findByChallengeAndCeremonyType(challengeB64, CEREMONY_AUTHENTICATION)
                .orElseThrow(() -> DomainException.unauthorized("Invalid or expired passkey authentication challenge"));

            Instant now = Instant.now();
            if (challengeEntity.isConsumed() || challengeEntity.isExpired(now)) {
                throw DomainException.unauthorized("Passkey authentication challenge has expired");
            }

            String credentialIdB64 = Base64UrlUtil.encodeToString(authData.getCredentialId());
            WebAuthnCredentialEntity storedCredential = credentialRepository.findByCredentialId(credentialIdB64)
                .orElseThrow(() -> DomainException.unauthorized("Unknown passkey credential"));

            if (challengeEntity.getUserId() != null
                && !challengeEntity.getUserId().equals(storedCredential.getUserId())) {
                throw DomainException.unauthorized("Passkey does not match the requested account");
            }

            UserEntity user = userRepository.findById(storedCredential.getUserId())
                .filter(UserEntity::isActive)
                .orElseThrow(() -> DomainException.unauthorized("User account unavailable"));

            AttestedCredentialData attestedData = attestedCredentialDataConverter.convert(
                Base64UrlUtil.decode(storedCredential.getPublicKeyCose())
            );
            CredentialRecord credentialRecord = new CredentialRecordImpl(
                new NoneAttestationStatement(),
                null,
                null,
                null,
                storedCredential.getSignCount(),
                attestedData,
                null,
                null,
                null,
                Set.of()
            );

            ServerProperty serverProperty = buildServerProperty(challengeEntity.getChallenge());
            AuthenticationData verified = webAuthnManager.verify(
                authData,
                new AuthenticationParameters(
                    serverProperty,
                    credentialRecord,
                    List.of(authData.getCredentialId()),
                    false,
                    false
                )
            );

            challengeEntity.consume(now);
            challengeRepository.save(challengeEntity);

            storedCredential.recordUsage(verified.getAuthenticatorData().getSignCount(), now);
            credentialRepository.save(storedCredential);

            auditService.record(null, user.getId(), "PASSKEY", storedCredential.getId(), "USER_PASSKEY_LOGIN", null);
            return authService.issueSession(user, UUID.randomUUID());
        } catch (DomainException ex) {
            throw ex;
        } catch (Exception ex) {
            throw DomainException.unauthorized("Passkey verification failed");
        }
    }

    @Transactional
    void deletePasskey(UUID userId, UUID passkeyId) {
        WebAuthnCredentialEntity entity = credentialRepository.findById(passkeyId)
            .filter(c -> c.getUserId().equals(userId))
            .orElseThrow(() -> DomainException.notFound("Passkey not found"));
        credentialRepository.delete(entity);
        auditService.record(null, userId, "PASSKEY", passkeyId, "PASSKEY_REVOKED", null);
    }

    private ServerProperty buildServerProperty(String challengeB64) {
        GarageOsProperties.Auth.WebAuthn webauthn = properties.getAuth().getWebauthn();
        Set<Origin> origins = webauthn.getAllowedOrigins().stream()
            .filter(o -> o != null && !o.isBlank())
            .map(o -> Origin.create(o.trim()))
            .collect(Collectors.toSet());
        return new ServerProperty(
            origins,
            webauthn.getRpId(),
            new DefaultChallenge(Base64UrlUtil.decode(challengeB64))
        );
    }

    private PasskeySummary toSummary(WebAuthnCredentialEntity entity) {
        return new PasskeySummary(
            entity.getId(),
            entity.getLabel(),
            entity.getAaguid(),
            parseTransports(entity.getTransportsJson()),
            entity.getCreatedAt(),
            entity.getLastUsedAt()
        );
    }

    private List<String> parseTransports(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, STRING_LIST);
        } catch (Exception ex) {
            return List.of();
        }
    }

    private String serializeTransports(List<String> transports) {
        try {
            return objectMapper.writeValueAsString(transports);
        } catch (Exception ex) {
            return "[]";
        }
    }

    record PasskeySummary(
        UUID id,
        String label,
        String aaguid,
        List<String> transports,
        Instant createdAt,
        Instant lastUsedAt
    ) {
    }

    record RpDescriptor(String id, String name) {
    }

    record UserDescriptor(String id, String name, String displayName) {
    }

    record PubKeyCredParam(String type, int alg) {
    }

    record CredentialDescriptor(String type, String id, List<String> transports) {
    }

    record AuthenticatorSelection(String residentKey, String userVerification) {
    }

    record RegistrationOptionsResponse(
        String challenge,
        RpDescriptor rp,
        UserDescriptor user,
        List<PubKeyCredParam> pubKeyCredParams,
        long timeout,
        List<CredentialDescriptor> excludeCredentials,
        AuthenticatorSelection authenticatorSelection,
        String attestation
    ) {
    }

    record AuthenticationOptionsResponse(
        String challenge,
        long timeout,
        String rpId,
        List<CredentialDescriptor> allowCredentials,
        String userVerification
    ) {
    }
}
