package com.placementcopilot.config;

import jakarta.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private String frontendUrl = "http://localhost:5173";
    private Cors cors = new Cors();
    private Jwt jwt = new Jwt();
    private Cookie cookie = new Cookie();
    private Email email = new Email();
    private AdminSeed adminSeed = new AdminSeed();
    private Tokens tokens = new Tokens();

    @PostConstruct
    void validate() {
        if (jwt.getSecret() == null || jwt.getSecret().getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("app.jwt.secret must be configured with at least 32 bytes");
        }
        if (cors.getAllowedOrigins() != null && cors.getAllowedOrigins().contains("*")) {
            throw new IllegalStateException("app.cors.allowed-origins must not contain '*' when credentials are enabled");
        }
    }

    public String getFrontendUrl() {
        return frontendUrl;
    }

    public void setFrontendUrl(String frontendUrl) {
        this.frontendUrl = frontendUrl;
    }

    public Cors getCors() {
        return cors;
    }

    public void setCors(Cors cors) {
        this.cors = cors;
    }

    public Jwt getJwt() {
        return jwt;
    }

    public void setJwt(Jwt jwt) {
        this.jwt = jwt;
    }

    public Cookie getCookie() {
        return cookie;
    }

    public void setCookie(Cookie cookie) {
        this.cookie = cookie;
    }

    public Email getEmail() {
        return email;
    }

    public void setEmail(Email email) {
        this.email = email;
    }

    public AdminSeed getAdminSeed() {
        return adminSeed;
    }

    public void setAdminSeed(AdminSeed adminSeed) {
        this.adminSeed = adminSeed;
    }

    public Tokens getTokens() {
        return tokens;
    }

    public void setTokens(Tokens tokens) {
        this.tokens = tokens;
    }

    public static class Cors {
        private List<String> allowedOrigins = List.of("http://localhost:5173");

        public List<String> getAllowedOrigins() {
            return allowedOrigins;
        }

        public void setAllowedOrigins(List<String> allowedOrigins) {
            this.allowedOrigins = allowedOrigins;
        }
    }

    public static class Jwt {
        private String secret;
        private String issuer = "placementcopilot-api";
        private long accessExpirySeconds = 900;
        private long refreshExpirySeconds = 604800;

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public String getIssuer() {
            return issuer;
        }

        public void setIssuer(String issuer) {
            this.issuer = issuer;
        }

        public long getAccessExpirySeconds() {
            return accessExpirySeconds;
        }

        public void setAccessExpirySeconds(long accessExpirySeconds) {
            this.accessExpirySeconds = accessExpirySeconds;
        }

        public long getRefreshExpirySeconds() {
            return refreshExpirySeconds;
        }

        public void setRefreshExpirySeconds(long refreshExpirySeconds) {
            this.refreshExpirySeconds = refreshExpirySeconds;
        }
    }

    public static class Cookie {
        private String refreshName = "pc_refresh_token";
        private boolean secure = false;
        private String sameSite = "Lax";
        private String path = "/api/v1/auth";

        public String getRefreshName() {
            return refreshName;
        }

        public void setRefreshName(String refreshName) {
            this.refreshName = refreshName;
        }

        public boolean isSecure() {
            return secure;
        }

        public void setSecure(boolean secure) {
            this.secure = secure;
        }

        public String getSameSite() {
            return sameSite;
        }

        public void setSameSite(String sameSite) {
            this.sameSite = sameSite;
        }

        public String getPath() {
            return path;
        }

        public void setPath(String path) {
            this.path = path;
        }
    }

    public static class Email {
        private String provider = "log";
        private String from = "noreply@placementcopilot.local";

        public String getProvider() {
            return provider;
        }

        public void setProvider(String provider) {
            this.provider = provider;
        }

        public String getFrom() {
            return from;
        }

        public void setFrom(String from) {
            this.from = from;
        }
    }

    public static class AdminSeed {
        private boolean enabled = false;
        private String email = "admin@placementcopilot.local";
        private String password;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }
    }

    public static class Tokens {
        private long emailVerificationExpiryHours = 24;
        private long passwordResetExpiryMinutes = 30;

        public long getEmailVerificationExpiryHours() {
            return emailVerificationExpiryHours;
        }

        public void setEmailVerificationExpiryHours(long emailVerificationExpiryHours) {
            this.emailVerificationExpiryHours = emailVerificationExpiryHours;
        }

        public long getPasswordResetExpiryMinutes() {
            return passwordResetExpiryMinutes;
        }

        public void setPasswordResetExpiryMinutes(long passwordResetExpiryMinutes) {
            this.passwordResetExpiryMinutes = passwordResetExpiryMinutes;
        }
    }
}
