package com.garageos.identity.internal;

import com.garageos.shared.audit.AuditService;
import com.garageos.shared.config.GarageOsProperties;
import com.garageos.shared.security.PiiMasker;
import com.garageos.shared.web.DomainException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

@Service
class MobileAuthService {

    private static final Logger log = LoggerFactory.getLogger(MobileAuthService.class);
    private static final String PURPOSE_LOGIN = "LOGIN";
    private static final String PURPOSE_LINK_PHONE = "LINK_PHONE";
    private static final String PURPOSE_EMAIL_MOBILE_REG = "MOBILE_REGISTRATION";
    private static final String PURPOSE_EMAIL_RECOVERY = "ACCOUNT_RECOVERY";

    private final MobileOtpChallengeRepository otpChallengeRepository;
    private final EmailVerificationTokenRepository emailTokenRepository;
    private final UserRepository userRepository;
    private final AuthService authService;
    private final SmsOtpGateway smsOtpGateway;
    private final GarageOsProperties properties;
    private final DevOtpCapture devOtpCapture;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final Environment environment;

    MobileAuthService(
        MobileOtpChallengeRepository otpChallengeRepository,
        EmailVerificationTokenRepository emailTokenRepository,
        UserRepository userRepository,
        AuthService authService,
        SmsOtpGateway smsOtpGateway,
        GarageOsProperties properties,
        DevOtpCapture devOtpCapture,
        ObjectProvider<JavaMailSender> mailSenderProvider,
        PasswordEncoder passwordEncoder,
        AuditService auditService,
        Environment environment
    ) {
        this.otpChallengeRepository = otpChallengeRepository;
        this.emailTokenRepository = emailTokenRepository;
        this.userRepository = userRepository;
        this.authService = authService;
        this.smsOtpGateway = smsOtpGateway;
        this.properties = properties;
        this.devOtpCapture = devOtpCapture;
        this.mailSenderProvider = mailSenderProvider;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.environment = environment;
    }

    @Transactional
    OtpSendResult sendLoginOtp(String rawPhone) {
        return sendOtpForPurpose(rawPhone, PURPOSE_LOGIN);
    }

    @Transactional
    OtpSendResult sendLinkMobileOtp(UUID userId, String rawPhone) {
        String phoneE164 = normalizePhone(rawPhone);
        Optional<UserEntity> existingOwner = userRepository.findByPhoneE164(phoneE164);
        if (existingOwner.isPresent() && !existingOwner.get().getId().equals(userId)) {
            throw DomainException.conflict("This mobile number is already linked to another GarageOS account");
        }
        return sendOtpForPurpose(rawPhone, PURPOSE_LINK_PHONE);
    }

    private OtpSendResult sendOtpForPurpose(String rawPhone, String purpose) {
        GarageOsProperties.Auth.Otp otpProps = properties.getAuth().getOtp();
        String phoneE164 = normalizePhone(rawPhone);
        String phoneHash = OtpCryptoHelper.sha256Hex(phoneE164);
        Instant now = Instant.now();

        otpChallengeRepository.findTopByPhoneHashAndPurposeOrderByCreatedAtDesc(phoneHash, purpose)
            .filter(c -> !c.isConsumed() && now.isBefore(c.getResendAvailableAt()))
            .ifPresent(c -> {
                throw new DomainException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Please Wait",
                    "An OTP was recently sent. Please wait before requesting another code."
                );
            });

        String rawOtp = OtpCryptoHelper.generateNumericOtp();
        String otpHash = OtpCryptoHelper.hashSecretCode(
            properties.getSecurity().getJwtSecret(),
            phoneHash + "|" + purpose,
            rawOtp
        );

        long expirySeconds = Math.max(60L, otpProps.getExpirySeconds());
        long cooldownSeconds = Math.max(5L, otpProps.getResendCooldownSeconds());
        otpChallengeRepository.save(new MobileOtpChallengeEntity(
            phoneHash,
            otpHash,
            purpose,
            now.plusSeconds(expirySeconds),
            now.plusSeconds(cooldownSeconds),
            Math.max(1, otpProps.getMaxAttempts())
        ));

        int expiryMinutes = (int) Math.max(1L, Math.ceil(expirySeconds / 60.0));
        smsOtpGateway.sendOtp(phoneE164, rawOtp, expiryMinutes);

        return new OtpSendResult(
            "OTP_SENT",
            IndianPhoneNormalizer.maskE164(phoneE164),
            expirySeconds,
            cooldownSeconds,
            smsOtpGateway.providerMode(),
            "If this number can receive SMS, a verification code has been dispatched."
        );
    }

    @Transactional(noRollbackFor = DomainException.class)
    MobileVerifyResult verifyLoginOtp(String rawPhone, String otp) {
        String phoneE164 = verifyOtpChallenge(rawPhone, otp, PURPOSE_LOGIN);
        Optional<UserEntity> userOpt = userRepository.findByPhoneE164(phoneE164);

        if (userOpt.isPresent()) {
            UserEntity user = userOpt.get();
            if (!user.isActive()) {
                throw DomainException.unauthorized("Invalid or expired verification code");
            }
            auditService.record(null, user.getId(), "USER", user.getId(), "USER_MOBILE_LOGIN", null);
            AuthService.AuthResult session = authService.issueSession(user, UUID.randomUUID());
            return new MobileVerifyResult("AUTHENTICATED", session.accessToken(), session.rawRefreshToken(), session.user(), null);
        }

        long regTtlMinutes = Math.max(5L, properties.getAuth().getOtp().getRegistrationTokenTtlMinutes());
        String registrationToken = OtpCryptoHelper.createRegistrationToken(
            properties.getSecurity().getJwtSecret(),
            phoneE164,
            Instant.now().plus(regTtlMinutes, ChronoUnit.MINUTES)
        );
        return new MobileVerifyResult("REGISTRATION_REQUIRED", null, null, null, registrationToken);
    }

    @Transactional(noRollbackFor = DomainException.class)
    AuthService.UserProfile confirmLinkMobileOtp(UUID userId, String rawPhone, String otp) {
        String phoneE164 = verifyOtpChallenge(rawPhone, otp, PURPOSE_LINK_PHONE);
        Optional<UserEntity> existingOwner = userRepository.findByPhoneE164(phoneE164);
        if (existingOwner.isPresent() && !existingOwner.get().getId().equals(userId)) {
            throw DomainException.conflict("This mobile number is already linked to another GarageOS account");
        }
        UserEntity user = userRepository.findById(userId)
            .orElseThrow(() -> DomainException.notFound("User not found"));
        user.linkVerifiedPhone(phoneE164, Instant.now());
        userRepository.save(user);
        auditService.record(null, userId, "USER", userId, "MOBILE_PHONE_LINKED", null);
        return authService.getProfile(userId);
    }

    @Transactional
    EmailCodeResult sendRegistrationEmailCode(String registrationToken, String fullName, String email) {
        String phoneE164 = OtpCryptoHelper.verifyRegistrationToken(
            properties.getSecurity().getJwtSecret(),
            registrationToken
        );
        String normalizedEmail = normalizeEmail(email);

        if (userRepository.existsByPhoneE164(phoneE164)) {
            throw DomainException.conflict("An account with this mobile number already exists");
        }
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw DomainException.conflict("An account with this email already exists");
        }
        if (fullName == null || fullName.trim().length() < 2) {
            throw DomainException.badRequest("Full name must be at least 2 characters");
        }

        Instant now = Instant.now();
        String rawCode = OtpCryptoHelper.generateNumericOtp();
        String codeHash = OtpCryptoHelper.hashSecretCode(
            properties.getSecurity().getJwtSecret(),
            normalizedEmail + "|" + PURPOSE_EMAIL_MOBILE_REG,
            rawCode
        );

        emailTokenRepository.save(new EmailVerificationTokenEntity(
            normalizedEmail,
            codeHash,
            PURPOSE_EMAIL_MOBILE_REG,
            phoneE164,
            now.plus(10, ChronoUnit.MINUTES),
            Math.max(1, properties.getAuth().getOtp().getMaxAttempts())
        ));

        dispatchEmailCode(
            normalizedEmail,
            "Verify your GarageOS email address",
            "Hi " + fullName.trim() + ",\n\n"
                + "Your GarageOS email verification code is: " + rawCode + "\n"
                + "Valid for 10 minutes to finish creating your mobile-linked GarageOS account."
        );

        return new EmailCodeResult(
            "EMAIL_CODE_SENT",
            PiiMasker.maskEmail(normalizedEmail),
            "Verification code sent to your email address."
        );
    }

    @Transactional(noRollbackFor = DomainException.class)
    AuthService.AuthResult completeMobileRegistration(
        String registrationToken,
        String fullName,
        String email,
        String emailCode
    ) {
        String phoneE164 = OtpCryptoHelper.verifyRegistrationToken(
            properties.getSecurity().getJwtSecret(),
            registrationToken
        );
        String normalizedEmail = normalizeEmail(email);
        EmailVerificationTokenEntity token = verifyEmailToken(
            normalizedEmail,
            emailCode,
            PURPOSE_EMAIL_MOBILE_REG
        );

        if (token.getPhoneE164() != null && !token.getPhoneE164().equals(phoneE164)) {
            throw DomainException.unauthorized("Email verification code does not match this mobile session");
        }

        return authService.createPasswordlessUserWithPersonalAccount(
            normalizedEmail,
            fullName,
            phoneE164,
            true,
            "USER_MOBILE_REGISTERED"
        );
    }

    @Transactional
    EmailCodeResult initiateRecovery(String email) {
        String normalizedEmail = normalizeEmail(email);
        Optional<UserEntity> userOpt = userRepository.findByEmailIgnoreCase(normalizedEmail)
            .filter(UserEntity::isActive);

        if (userOpt.isPresent()) {
            Instant now = Instant.now();
            String rawCode = OtpCryptoHelper.generateNumericOtp();
            String codeHash = OtpCryptoHelper.hashSecretCode(
                properties.getSecurity().getJwtSecret(),
                normalizedEmail + "|" + PURPOSE_EMAIL_RECOVERY,
                rawCode
            );

            emailTokenRepository.save(new EmailVerificationTokenEntity(
                normalizedEmail,
                codeHash,
                PURPOSE_EMAIL_RECOVERY,
                userOpt.get().getPhoneE164(),
                now.plus(10, ChronoUnit.MINUTES),
                Math.max(1, properties.getAuth().getOtp().getMaxAttempts())
            ));

            dispatchEmailCode(
                normalizedEmail,
                "GarageOS Account Recovery Code",
                "Hi " + userOpt.get().getFullName() + ",\n\n"
                    + "Your GarageOS account recovery verification code is: " + rawCode + "\n"
                    + "Valid for 10 minutes. If you did not request this, you can safely ignore this email."
            );
        }

        // Generic response prevents account enumeration.
        return new EmailCodeResult(
            "RECOVERY_SENT",
            PiiMasker.maskEmail(normalizedEmail),
            "If an active account matches this email, a recovery verification code has been sent."
        );
    }

    @Transactional(noRollbackFor = DomainException.class)
    AuthService.AuthResult confirmRecovery(String email, String recoveryCode, String newPassword) {
        String normalizedEmail = normalizeEmail(email);
        verifyEmailToken(normalizedEmail, recoveryCode, PURPOSE_EMAIL_RECOVERY);

        UserEntity user = userRepository.findByEmailIgnoreCase(normalizedEmail)
            .filter(UserEntity::isActive)
            .orElseThrow(() -> DomainException.unauthorized("Invalid or expired recovery verification code"));

        if (newPassword != null && !newPassword.isBlank()) {
            if (newPassword.length() < 8) {
                throw DomainException.badRequest("Password must be at least 8 characters");
            }
            user.updatePasswordHash(passwordEncoder.encode(newPassword));
            userRepository.save(user);
        }

        auditService.record(null, user.getId(), "USER", user.getId(), "USER_ACCOUNT_RECOVERED", null);
        return authService.issueSession(user, UUID.randomUUID());
    }

    private String verifyOtpChallenge(String rawPhone, String otp, String purpose) {
        if (otp == null || otp.trim().length() < 4) {
            throw DomainException.unauthorized("Invalid or expired verification code");
        }
        String phoneE164 = normalizePhone(rawPhone);
        String phoneHash = OtpCryptoHelper.sha256Hex(phoneE164);
        Instant now = Instant.now();

        MobileOtpChallengeEntity challenge = otpChallengeRepository
            .findTopByPhoneHashAndPurposeOrderByCreatedAtDesc(phoneHash, purpose)
            .orElseThrow(() -> DomainException.unauthorized("Invalid or expired verification code"));

        if (challenge.isConsumed() || challenge.isExpired(now) || challenge.isAttemptsExhausted()) {
            throw DomainException.unauthorized("Invalid or expired verification code");
        }

        boolean matches = OtpCryptoHelper.verifySecretCode(
            properties.getSecurity().getJwtSecret(),
            phoneHash + "|" + purpose,
            otp.trim(),
            challenge.getOtpHash()
        );
        if (!matches) {
            challenge.incrementAttempt();
            otpChallengeRepository.save(challenge);
            throw DomainException.unauthorized("Invalid or expired verification code");
        }

        challenge.consume(now);
        otpChallengeRepository.save(challenge);
        return phoneE164;
    }

    private EmailVerificationTokenEntity verifyEmailToken(String normalizedEmail, String code, String purpose) {
        if (code == null || code.trim().length() < 4) {
            throw DomainException.unauthorized("Invalid or expired verification code");
        }
        Instant now = Instant.now();
        EmailVerificationTokenEntity token = emailTokenRepository
            .findTopByEmailIgnoreCaseAndPurposeOrderByCreatedAtDesc(normalizedEmail, purpose)
            .orElseThrow(() -> DomainException.unauthorized("Invalid or expired verification code"));

        if (token.isConsumed() || token.isExpired(now) || token.isAttemptsExhausted()) {
            throw DomainException.unauthorized("Invalid or expired verification code");
        }

        boolean matches = OtpCryptoHelper.verifySecretCode(
            properties.getSecurity().getJwtSecret(),
            normalizedEmail + "|" + purpose,
            code.trim(),
            token.getTokenHash()
        );
        if (!matches) {
            token.incrementAttempt();
            emailTokenRepository.save(token);
            throw DomainException.unauthorized("Invalid or expired verification code");
        }

        token.consume(now);
        return emailTokenRepository.save(token);
    }

    private void dispatchEmailCode(String toEmail, String subject, String body) {
        if (!environment.acceptsProfiles(Profiles.of("prod"))) {
            devOtpCapture.recordEmailCode(toEmail, extractSixDigitCodeForDevTest(body));
        }
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender != null) {
            try {
                SimpleMailMessage msg = new SimpleMailMessage();
                msg.setFrom("noreply@garageos.local");
                msg.setTo(toEmail);
                msg.setSubject(subject);
                msg.setText(body);
                mailSender.send(msg);
                log.info("Dispatched verification email for {}", PiiMasker.maskEmail(toEmail));
            } catch (Exception ex) {
                if (environment.acceptsProfiles(Profiles.of("prod"))) {
                    throw new DomainException(
                        HttpStatus.BAD_GATEWAY,
                        "Email Delivery Failed",
                        "Unable to send verification email right now."
                    );
                }
                log.debug("Optional local SMTP skipped for {}: {}", PiiMasker.maskEmail(toEmail), ex.getClass().getSimpleName());
            }
        }
    }

    private static String extractSixDigitCodeForDevTest(String body) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\b([0-9]{6})\\b").matcher(body);
        return m.find() ? m.group(1) : "";
    }

    private String normalizePhone(String rawPhone) {
        return IndianPhoneNormalizer.normalizeToE164(
            rawPhone,
            properties.getAuth().getOtp().getDefaultCountryCode()
        );
    }

    private static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw DomainException.badRequest("Email address is required");
        }
        return email.trim().toLowerCase();
    }

    record OtpSendResult(
        String status,
        String maskedPhone,
        long expiresInSeconds,
        long resendCooldownSeconds,
        String providerMode,
        String message
    ) {
    }

    record MobileVerifyResult(
        String status,
        String accessToken,
        String rawRefreshToken,
        AuthService.UserProfile user,
        String registrationToken
    ) {
    }

    record EmailCodeResult(
        String status,
        String maskedEmail,
        String message
    ) {
    }
}
