package com.garageos.identity.internal;

import com.garageos.shared.web.DomainException;

import java.util.regex.Pattern;

final class IndianPhoneNormalizer {

    private static final Pattern E164_PATTERN = Pattern.compile("^\\+[1-9][0-9]{7,14}$");
    private static final Pattern INDIAN_10_DIGIT = Pattern.compile("^[6-9][0-9]{9}$");

    private IndianPhoneNormalizer() {
    }

    static String normalizeToE164(String rawPhone, String defaultCountryCode) {
        if (rawPhone == null || rawPhone.isBlank()) {
            throw DomainException.badRequest("Mobile number is required");
        }
        String cleaned = rawPhone.replaceAll("[\\s\\-()]", "");
        String countryPrefix = (defaultCountryCode != null && !defaultCountryCode.isBlank())
            ? defaultCountryCode.trim()
            : "+91";
        if (!countryPrefix.startsWith("+")) {
            countryPrefix = "+" + countryPrefix;
        }

        String candidate;
        if (cleaned.startsWith("+")) {
            candidate = cleaned;
        } else if (cleaned.startsWith("0") && INDIAN_10_DIGIT.matcher(cleaned.substring(1)).matches()) {
            candidate = countryPrefix + cleaned.substring(1);
        } else if (cleaned.length() == 12 && cleaned.startsWith("91")
            && INDIAN_10_DIGIT.matcher(cleaned.substring(2)).matches()) {
            candidate = "+" + cleaned;
        } else if (INDIAN_10_DIGIT.matcher(cleaned).matches()) {
            candidate = countryPrefix + cleaned;
        } else {
            throw DomainException.badRequest("Please enter a valid Indian (+91) or E.164 mobile number");
        }

        if (!E164_PATTERN.matcher(candidate).matches()) {
            throw DomainException.badRequest("Please enter a valid mobile number");
        }
        return candidate;
    }

    static String maskE164(String e164) {
        if (e164 == null || e164.length() < 6) {
            return "****";
        }
        String prefix = e164.startsWith("+91") ? "+91" : e164.substring(0, 2);
        String suffix = e164.substring(e164.length() - 4);
        return prefix + "••••••" + suffix;
    }
}
