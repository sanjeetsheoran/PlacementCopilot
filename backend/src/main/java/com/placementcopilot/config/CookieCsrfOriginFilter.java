package com.placementcopilot.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementcopilot.common.exception.ErrorResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Enforces Origin, Referer, and Sec-Fetch-Site checks on state-changing endpoints
 * that accept the HttpOnly refresh cookie (/api/v1/auth/refresh and /api/v1/auth/logout),
 * closing cross-site request forgery vectors even when SameSite=Lax is bypassed (e.g., subdomains).
 */
@Component
public class CookieCsrfOriginFilter extends OncePerRequestFilter {

    private static final Set<String> COOKIE_AUTH_PATHS = Set.of(
            "/api/v1/auth/refresh",
            "/api/v1/auth/logout"
    );

    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;

    public CookieCsrfOriginFilter(AppProperties appProperties, ObjectMapper objectMapper) {
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        if (!HttpMethod.POST.matches(request.getMethod())
                || !COOKIE_AUTH_PATHS.contains(request.getRequestURI())) {
            filterChain.doFilter(request, response);
            return;
        }

        String secFetchSite = request.getHeader("Sec-Fetch-Site");
        if ("cross-site".equalsIgnoreCase(secFetchSite)) {
            reject(response, request.getRequestURI(), "Cross-site cookie request rejected");
            return;
        }

        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (origin != null) {
            if ("null".equalsIgnoreCase(origin.trim()) || !isTrustedOrigin(origin.trim(), request)) {
                reject(response, request.getRequestURI(), "Untrusted request Origin");
                return;
            }
            filterChain.doFilter(request, response);
            return;
        }

        String referer = request.getHeader(HttpHeaders.REFERER);
        if (referer != null && !referer.isBlank()) {
            String refererOrigin = extractOrigin(referer);
            if (refererOrigin == null || !isTrustedOrigin(refererOrigin, request)) {
                reject(response, request.getRequestURI(), "Untrusted request Referer");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private boolean isTrustedOrigin(String candidateOrigin, HttpServletRequest request) {
        List<String> allowed = appProperties.getCors().getAllowedOrigins();
        if (allowed != null && allowed.stream().anyMatch(o -> o.equalsIgnoreCase(candidateOrigin))) {
            return true;
        }
        String serverOrigin = buildServerOrigin(request);
        return serverOrigin.equalsIgnoreCase(candidateOrigin);
    }

    private String buildServerOrigin(HttpServletRequest request) {
        String scheme = request.getScheme();
        String host = request.getServerName();
        int port = request.getServerPort();
        boolean defaultPort = ("http".equalsIgnoreCase(scheme) && port == 80)
                || ("https".equalsIgnoreCase(scheme) && port == 443);
        return defaultPort ? scheme + "://" + host : scheme + "://" + host + ":" + port;
    }

    private String extractOrigin(String url) {
        try {
            URI uri = URI.create(url.trim());
            if (uri.getScheme() == null || uri.getHost() == null) {
                return null;
            }
            return uri.getPort() == -1
                    ? uri.getScheme() + "://" + uri.getHost()
                    : uri.getScheme() + "://" + uri.getHost() + ":" + uri.getPort();
        } catch (Exception ex) {
            return null;
        }
    }

    private void reject(HttpServletResponse response, String path, String message) throws IOException {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ErrorResponse body = new ErrorResponse(
                Instant.now(),
                HttpStatus.FORBIDDEN.value(),
                "CSRF_ORIGIN_REJECTED",
                message,
                path,
                UUID.randomUUID().toString().replace("-", "").substring(0, 12),
                List.of()
        );
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
