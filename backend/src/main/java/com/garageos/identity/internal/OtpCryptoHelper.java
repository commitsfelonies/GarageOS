package com.garageos.identity.internal;

import com.garageos.shared.web.DomainException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

final class OtpCryptoHelper {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private OtpCryptoHelper() {
    }

    static String generateNumericOtp() {
        int code = 100_000 + SECURE_RANDOM.nextInt(900_000);
        return Integer.toString(code);
    }

    static String sha256Hex(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    static String hashSecretCode(String pepperSecret, String identifier, String code) {
        byte[] saltBytes = new byte[8];
        SECURE_RANDOM.nextBytes(saltBytes);
        String salt = HexFormat.of().formatHex(saltBytes);
        String macHex = hmacSha256Hex(pepperSecret, salt + ":" + identifier + ":" + code);
        return salt + "$" + macHex;
    }

    static boolean verifySecretCode(String pepperSecret, String identifier, String code, String storedHash) {
        if (storedHash == null || code == null) {
            return false;
        }
        int sep = storedHash.indexOf('$');
        if (sep <= 0) {
            return false;
        }
        String salt = storedHash.substring(0, sep);
        String expectedHex = storedHash.substring(sep + 1);
        String actualHex = hmacSha256Hex(pepperSecret, salt + ":" + identifier + ":" + code);
        return MessageDigest.isEqual(
            expectedHex.getBytes(StandardCharsets.UTF_8),
            actualHex.getBytes(StandardCharsets.UTF_8)
        );
    }

    static String createRegistrationToken(String secret, String phoneE164, Instant expiresAt) {
        String payload = phoneE164 + "|" + expiresAt.getEpochSecond();
        String encodedPayload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        String signature = hmacSha256Hex(secret, "MOBILE_REG|" + encodedPayload);
        return encodedPayload + "." + signature;
    }

    static String verifyRegistrationToken(String secret, String token) {
        if (token == null || !token.contains(".")) {
            throw DomainException.unauthorized("Invalid or expired mobile registration session");
        }
        String[] parts = token.split("\\.", 2);
        String encodedPayload = parts[0];
        String actualSig = parts[1];
        String expectedSig = hmacSha256Hex(secret, "MOBILE_REG|" + encodedPayload);
        if (!MessageDigest.isEqual(
            expectedSig.getBytes(StandardCharsets.UTF_8),
            actualSig.getBytes(StandardCharsets.UTF_8)
        )) {
            throw DomainException.unauthorized("Invalid or expired mobile registration session");
        }

        String decoded = new String(Base64.getUrlDecoder().decode(encodedPayload), StandardCharsets.UTF_8);
        String[] fields = decoded.split("\\|", 2);
        if (fields.length != 2) {
            throw DomainException.unauthorized("Invalid or expired mobile registration session");
        }
        long expEpoch = Long.parseLong(fields[1]);
        if (Instant.now().getEpochSecond() > expEpoch) {
            throw DomainException.unauthorized("Mobile registration session has expired. Please re-verify your mobile number.");
        }
        return fields[0];
    }

    private static String hmacSha256Hex(String secret, String input) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("HMAC-SHA256 calculation failed", ex);
        }
    }
}
