package com.homeassist.technicianservice.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

public class InternalServiceTokenFilter extends OncePerRequestFilter {
    public static final String HEADER_NAME = "X-HomeAssist-Internal-Service-Token";

    private final String authServiceToken;
    private final String maintenanceServiceToken;

    public InternalServiceTokenFilter(String authServiceToken, String maintenanceServiceToken) {
        if (authServiceToken != null
                && !authServiceToken.isBlank()
                && maintenanceServiceToken != null
                && !maintenanceServiceToken.isBlank()
                && MessageDigest.isEqual(
                        authServiceToken.getBytes(StandardCharsets.UTF_8),
                        maintenanceServiceToken.getBytes(StandardCharsets.UTF_8)
                )) {
            throw new IllegalArgumentException("Auth and maintenance service tokens must be distinct.");
        }
        this.authServiceToken = authServiceToken;
        this.maintenanceServiceToken = maintenanceServiceToken;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String suppliedToken = request.getHeader(HEADER_NAME);
        if (suppliedToken == null) {
            filterChain.doFilter(request, response);
            return;
        }
        if (request.getHeader("Authorization") != null) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        String role = matches(authServiceToken, suppliedToken)
                ? "ROLE_AUTH_SERVICE"
                : matches(maintenanceServiceToken, suppliedToken)
                ? "ROLE_MAINTENANCE_SERVICE"
                : null;
        if (role == null) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        var authentication = new UsernamePasswordAuthenticationToken(
                role.substring("ROLE_".length()).toLowerCase().replace('_', '-'),
                null,
                List.of(new SimpleGrantedAuthority(role))
        );
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        filterChain.doFilter(request, response);
    }

    private boolean matches(String configuredToken, String suppliedToken) {
        return configuredToken != null
                && !configuredToken.isBlank()
                && MessageDigest.isEqual(
                        configuredToken.getBytes(StandardCharsets.UTF_8),
                        suppliedToken.getBytes(StandardCharsets.UTF_8)
                );
    }
}
