package com.homeassist.maintenanceservice.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.net.URI;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AuthenticatedBearerTokenInterceptorTest {
    private final AuthenticatedBearerTokenInterceptor interceptor =
            new AuthenticatedBearerTokenInterceptor();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void forwardsOnlyTheValidatedCallerBearerToken() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt("validated-token"))
        );
        MockClientHttpRequest request = request();

        interceptor.intercept(request, new byte[0], (outgoingRequest, body) ->
                new MockClientHttpResponse(new byte[0], HttpStatus.OK));

        assertEquals("Bearer validated-token", request.getHeaders().getFirst("Authorization"));
    }

    @Test
    void internalCredentialCallDoesNotForwardCallerAuthorization() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt("resident-token"))
        );
        MockClientHttpRequest request = request();
        request.getHeaders().set("Authorization", "Bearer untrusted-value");
        request.getHeaders().set(
                AuthenticatedBearerTokenInterceptor.INTERNAL_SERVICE_TOKEN_HEADER,
                "internal-service-token"
        );

        interceptor.intercept(request, new byte[0], (outgoingRequest, body) ->
                new MockClientHttpResponse(new byte[0], HttpStatus.OK));

        assertEquals(null, request.getHeaders().getFirst("Authorization"));
        assertEquals(
                "internal-service-token",
                request.getHeaders().getFirst(AuthenticatedBearerTokenInterceptor.INTERNAL_SERVICE_TOKEN_HEADER)
        );
    }

    private MockClientHttpRequest request() {
        return new MockClientHttpRequest(HttpMethod.GET, URI.create("http://service/resource"));
    }

    private Jwt jwt(String token) {
        Instant now = Instant.now();
        return Jwt.withTokenValue(token)
                .header("alg", "RS256")
                .subject("9001")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(600))
                .claim("iss", "homeassist-auth")
                .claim("principalId", 17L)
                .claim("role", "RESIDENT")
                .claim("principalType", "RESIDENT")
                .build();
    }
}
