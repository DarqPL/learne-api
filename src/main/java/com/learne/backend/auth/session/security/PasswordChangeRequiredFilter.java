package com.learne.backend.auth.session.security;

import com.learne.backend.domain.auth.User;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Rejects every authenticated request from a user who still has to change the password,
 * except for the handful of routes needed to complete the password change or to sign out.
 */
@Component
public class PasswordChangeRequiredFilter extends OncePerRequestFilter {

    private static final byte[] BODY = "{\"message\":\"Password change required.\",\"code\":\"PASSWORD_CHANGE_REQUIRED\"}"
            .getBytes(StandardCharsets.UTF_8);

    // Authenticated routes a pending user may still call, matched as "METHOD path".
    private static final Set<String> ALLOWED_AUTHENTICATED_ROUTES = Set.of(
            "POST /api/auth/change-password",
            "POST /api/auth/logout",
            "POST /api/auth/refresh",
            "GET /api/auth/me");

    // Public auth routes, matched by path only because they require no authenticated user.
    private static final Set<String> ALLOWED_PUBLIC_PATHS = Set.of(
            "/api/auth/login",
            "/api/auth/refresh",
            "/api/auth/logout",
            "/api/auth/password-reset/request",
            "/api/auth/password-reset/confirm",
            "/api/auth/register/request-otp",
            "/api/auth/register/verify-otp",
            "/api/auth/register/resend-otp");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (HttpMethod.OPTIONS.matches(request.getMethod()) || isAllowed(request)) {
            filterChain.doFilter(request, response);
            return;
        }

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof User user) || !user.isMustChangePassword()) {
            filterChain.doFilter(request, response);
            return;
        }

        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentLength(BODY.length);
        response.getOutputStream().write(BODY);
    }

    private boolean isAllowed(HttpServletRequest request) {
        String path = pathWithinApplication(request);
        return ALLOWED_PUBLIC_PATHS.contains(path)
                || ALLOWED_AUTHENTICATED_ROUTES.contains(request.getMethod() + " " + path);
    }

    private String pathWithinApplication(HttpServletRequest request) {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isBlank() && path.startsWith(contextPath)) {
            return path.substring(contextPath.length());
        }
        return path;
    }
}
