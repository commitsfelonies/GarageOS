package com.garageos.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "garageos")
public class GarageOsProperties {

    private Security security = new Security();
    private Storage storage = new Storage();
    private Auth auth = new Auth();

    public Security getSecurity() {
        return security;
    }

    public void setSecurity(Security security) {
        this.security = security;
    }

    public Storage getStorage() {
        return storage;
    }

    public void setStorage(Storage storage) {
        this.storage = storage;
    }

    public Auth getAuth() {
        return auth;
    }

    public void setAuth(Auth auth) {
        this.auth = auth;
    }

    public static class Security {
        private String jwtSecret;
        private long accessTokenTtlMinutes = 15;
        private long refreshTokenTtlDays = 14;
        private boolean cookieSecure = true;
        private boolean rateLimitEnabled = true;
        private int rateLimitRequestsPerMinute = 60;
        private String rateLimitMode = "jdbc";
        private List<String> corsAllowedOrigins = List.of("http://localhost:5173");

        public String getJwtSecret() {
            return jwtSecret;
        }

        public void setJwtSecret(String jwtSecret) {
            this.jwtSecret = jwtSecret;
        }

        public long getAccessTokenTtlMinutes() {
            return accessTokenTtlMinutes;
        }

        public void setAccessTokenTtlMinutes(long accessTokenTtlMinutes) {
            this.accessTokenTtlMinutes = accessTokenTtlMinutes;
        }

        public long getRefreshTokenTtlDays() {
            return refreshTokenTtlDays;
        }

        public void setRefreshTokenTtlDays(long refreshTokenTtlDays) {
            this.refreshTokenTtlDays = refreshTokenTtlDays;
        }

        public boolean isCookieSecure() {
            return cookieSecure;
        }

        public void setCookieSecure(boolean cookieSecure) {
            this.cookieSecure = cookieSecure;
        }

        public boolean isRateLimitEnabled() {
            return rateLimitEnabled;
        }

        public void setRateLimitEnabled(boolean rateLimitEnabled) {
            this.rateLimitEnabled = rateLimitEnabled;
        }

        public int getRateLimitRequestsPerMinute() {
            return rateLimitRequestsPerMinute;
        }

        public void setRateLimitRequestsPerMinute(int rateLimitRequestsPerMinute) {
            this.rateLimitRequestsPerMinute = rateLimitRequestsPerMinute;
        }

        public String getRateLimitMode() {
            return rateLimitMode;
        }

        public void setRateLimitMode(String rateLimitMode) {
            this.rateLimitMode = rateLimitMode;
        }

        public List<String> getCorsAllowedOrigins() {
            return corsAllowedOrigins;
        }

        public void setCorsAllowedOrigins(List<String> corsAllowedOrigins) {
            this.corsAllowedOrigins = corsAllowedOrigins;
        }
    }

    public static class Storage {
        private String endpoint;
        private String publicEndpoint;
        private String bucket;
        private String accessKey;
        private String secretKey;
        private String region = "ap-south-1";

        public String getEndpoint() {
            return endpoint;
        }

        public void setEndpoint(String endpoint) {
            this.endpoint = endpoint;
        }

        public String getPublicEndpoint() {
            return publicEndpoint;
        }

        public void setPublicEndpoint(String publicEndpoint) {
            this.publicEndpoint = publicEndpoint;
        }

        public String getBucket() {
            return bucket;
        }

        public void setBucket(String bucket) {
            this.bucket = bucket;
        }

        public String getAccessKey() {
            return accessKey;
        }

        public void setAccessKey(String accessKey) {
            this.accessKey = accessKey;
        }

        public String getSecretKey() {
            return secretKey;
        }

        public void setSecretKey(String secretKey) {
            this.secretKey = secretKey;
        }

        public String getRegion() {
            return region;
        }

        public void setRegion(String region) {
            this.region = region;
        }
    }

    public static class Auth {
        private Otp otp = new Otp();
        private WebAuthn webauthn = new WebAuthn();

        public Otp getOtp() {
            return otp;
        }

        public void setOtp(Otp otp) {
            this.otp = otp;
        }

        public WebAuthn getWebauthn() {
            return webauthn;
        }

        public void setWebauthn(WebAuthn webauthn) {
            this.webauthn = webauthn;
        }

        public static class Otp {
            private String provider = "dev";
            private long expirySeconds = 300;
            private long resendCooldownSeconds = 30;
            private int maxAttempts = 5;
            private String defaultCountryCode = "+91";
            private long registrationTokenTtlMinutes = 15;
            private Msg91 msg91 = new Msg91();

            public String getProvider() {
                return provider;
            }

            public void setProvider(String provider) {
                this.provider = provider;
            }

            public long getExpirySeconds() {
                return expirySeconds;
            }

            public void setExpirySeconds(long expirySeconds) {
                this.expirySeconds = expirySeconds;
            }

            public long getResendCooldownSeconds() {
                return resendCooldownSeconds;
            }

            public void setResendCooldownSeconds(long resendCooldownSeconds) {
                this.resendCooldownSeconds = resendCooldownSeconds;
            }

            public int getMaxAttempts() {
                return maxAttempts;
            }

            public void setMaxAttempts(int maxAttempts) {
                this.maxAttempts = maxAttempts;
            }

            public String getDefaultCountryCode() {
                return defaultCountryCode;
            }

            public void setDefaultCountryCode(String defaultCountryCode) {
                this.defaultCountryCode = defaultCountryCode;
            }

            public long getRegistrationTokenTtlMinutes() {
                return registrationTokenTtlMinutes;
            }

            public void setRegistrationTokenTtlMinutes(long registrationTokenTtlMinutes) {
                this.registrationTokenTtlMinutes = registrationTokenTtlMinutes;
            }

            public Msg91 getMsg91() {
                return msg91;
            }

            public void setMsg91(Msg91 msg91) {
                this.msg91 = msg91;
            }
        }

        public static class Msg91 {
            private String authKey;
            private String senderId;
            private String dltEntityId;
            private String templateId;
            private String baseUrl = "https://control.msg91.com";

            public String getAuthKey() {
                return authKey;
            }

            public void setAuthKey(String authKey) {
                this.authKey = authKey;
            }

            public String getSenderId() {
                return senderId;
            }

            public void setSenderId(String senderId) {
                this.senderId = senderId;
            }

            public String getDltEntityId() {
                return dltEntityId;
            }

            public void setDltEntityId(String dltEntityId) {
                this.dltEntityId = dltEntityId;
            }

            public String getTemplateId() {
                return templateId;
            }

            public void setTemplateId(String templateId) {
                this.templateId = templateId;
            }

            public String getBaseUrl() {
                return baseUrl;
            }

            public void setBaseUrl(String baseUrl) {
                this.baseUrl = baseUrl;
            }
        }

        public static class WebAuthn {
            private String rpId = "localhost";
            private String rpName = "GarageOS";
            private List<String> allowedOrigins = List.of("http://localhost:5173");
            private long challengeTtlSeconds = 300;

            public String getRpId() {
                return rpId;
            }

            public void setRpId(String rpId) {
                this.rpId = rpId;
            }

            public String getRpName() {
                return rpName;
            }

            public void setRpName(String rpName) {
                this.rpName = rpName;
            }

            public List<String> getAllowedOrigins() {
                return allowedOrigins;
            }

            public void setAllowedOrigins(List<String> allowedOrigins) {
                this.allowedOrigins = allowedOrigins;
            }

            public long getChallengeTtlSeconds() {
                return challengeTtlSeconds;
            }

            public void setChallengeTtlSeconds(long challengeTtlSeconds) {
                this.challengeTtlSeconds = challengeTtlSeconds;
            }
        }
    }
}
