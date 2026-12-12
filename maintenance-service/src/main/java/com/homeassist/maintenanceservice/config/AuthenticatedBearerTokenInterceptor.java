package com.homeassist.maintenanceservice.config;

import org.springframework.http.HttpHeaders;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.io.IOException;

public class AuthenticatedBearerTokenInterceptor implements ClientHttpRequestInterceptor {
    public static final String INTERNAL_SERVICE_TOKEN_HEADER = "X-HomeAssist-Internal-Service-Token";

    @Override
    public ClientHttpResponse intercept(
            org.springframework.http.HttpRequest request,
            byte[] body,
            ClientHttpRequestExecution execution
    ) throws IOException {
        request.getHeaders().remove(HttpHeaders.AUTHORIZATION);
        if (request.getHeaders().containsKey(INTERNAL_SERVICE_TOKEN_HEADER)) {
            return execution.execute(request, body);
        }

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
            request.getHeaders().setBearerAuth(jwtAuthentication.getToken().getTokenValue());
        }
        return execution.execute(request, body);
    }
}
