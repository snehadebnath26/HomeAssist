package com.homeassist.apigateway.security;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;

@Component
public class AuthenticatedIdentityHeadersFilter implements GlobalFilter, Ordered {
    public static final String SUBJECT_HEADER = "X-HomeAssist-Authenticated-Subject";
    public static final String PRINCIPAL_ID_HEADER = "X-HomeAssist-Principal-Id";
    public static final String ROLE_HEADER = "X-HomeAssist-Role";
    public static final String PRINCIPAL_TYPE_HEADER = "X-HomeAssist-Principal-Type";
    public static final String INTERNAL_SERVICE_TOKEN_HEADER = "X-HomeAssist-Internal-Service-Token";

    private static final List<String> SPOOFABLE_IDENTITY_HEADERS = List.of(
            SUBJECT_HEADER,
            PRINCIPAL_ID_HEADER,
            ROLE_HEADER,
            PRINCIPAL_TYPE_HEADER,
            "X-Authenticated-User",
            "X-Authenticated-Principal",
            "X-Authenticated-Roles",
            "X-User-Id",
            "X-User-Role",
            "X-Principal-Id",
            "X-Principal-Type",
            "X-Forwarded-User",
            "X-Forwarded-Roles",
            INTERNAL_SERVICE_TOKEN_HEADER
    );

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest sanitizedRequest = exchange.getRequest().mutate()
                .headers(this::removeUntrustedIdentityHeaders)
                .build();
        ServerWebExchange sanitizedExchange = exchange.mutate().request(sanitizedRequest).build();

        return exchange.getPrincipal()
                .ofType(JwtAuthenticationToken.class)
                .flatMap(authentication -> {
                    ServerHttpRequest trustedRequest = sanitizedRequest.mutate()
                            .headers(headers -> addTrustedIdentityHeaders(
                                    headers,
                                    authentication
                            ))
                            .build();
                    return chain.filter(sanitizedExchange.mutate().request(trustedRequest).build());
                })
                .switchIfEmpty(Mono.defer(() -> chain.filter(sanitizedExchange)));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 100;
    }

    private void removeUntrustedIdentityHeaders(HttpHeaders headers) {
        SPOOFABLE_IDENTITY_HEADERS.forEach(headers::remove);
        headers.remove(HttpHeaders.AUTHORIZATION);
    }

    private void addTrustedIdentityHeaders(
            HttpHeaders headers,
            JwtAuthenticationToken authentication
    ) {
        headers.set(SUBJECT_HEADER, authentication.getToken().getSubject());
        headers.set(ROLE_HEADER, authentication.getToken().getClaimAsString("role"));
        headers.set(
                PRINCIPAL_TYPE_HEADER,
                authentication.getToken().getClaimAsString("principalType")
        );
        headers.setBearerAuth(authentication.getToken().getTokenValue());
        Object principalId = authentication.getToken().getClaims().get("principalId");
        if (principalId instanceof Number number) {
            headers.set(PRINCIPAL_ID_HEADER, Long.toString(number.longValue()));
        }
    }
}
