package com.homeassist.apigateway.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.ReactiveAuthorizationManager;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authorization.AuthorizationContext;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.core.convert.converter.Converter;
import reactor.core.publisher.Mono;

import java.util.List;

@Configuration(proxyBeanMethods = false)
@EnableWebFluxSecurity
public class GatewaySecurityConfiguration {
    @Bean
    public SecurityWebFilterChain securityWebFilterChain(
            ServerHttpSecurity http,
            Converter<Jwt, Mono<AbstractAuthenticationToken>> jwtAuthenticationConverter
    ) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((exchange, exception) -> {
                            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                            return exchange.getResponse().setComplete();
                        })
                        .accessDeniedHandler((exchange, exception) -> {
                            exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
                            return exchange.getResponse().setComplete();
                        })
                )
                .authorizeExchange(exchanges -> exchanges
                        .pathMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()
                        .pathMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**").permitAll()
                        .pathMatchers("/api/auth/**").denyAll()
                        .pathMatchers(HttpMethod.GET, "/api/users/{id}")
                        .access(hasRoleOrAdminForPathId("RESIDENT", 2))
                        .pathMatchers(HttpMethod.PUT, "/api/users/{id}")
                        .access(hasRoleOrAdminForPathId("RESIDENT", 2))
                        .pathMatchers("/api/users/**").access(hasRole("ADMIN"))
                        .pathMatchers(HttpMethod.POST, "/api/maintenance")
                        .access(hasAnyRole("RESIDENT", "ADMIN"))
                        .pathMatchers(HttpMethod.GET, "/api/maintenance")
                        .access(hasAnyRole("TECHNICIAN", "ADMIN"))
                        .pathMatchers(HttpMethod.GET, "/api/maintenance/user/{userId}")
                        .access(hasRoleOrAdminForPathId("RESIDENT", 3))
                        .pathMatchers(
                                HttpMethod.PUT,
                                "/api/maintenance/{id}/accept",
                                "/api/maintenance/{id}/start",
                                "/api/maintenance/{id}/complete"
                        ).access(hasAnyRole("TECHNICIAN", "ADMIN"))
                        .pathMatchers("/api/maintenance/**").access(hasRole("ADMIN"))
                        .pathMatchers(
                                HttpMethod.GET,
                                "/api/technicians",
                                "/api/technicians/available",
                                "/api/technicians/skill/{skill}"
                        ).access(hasAnyRole("RESIDENT", "TECHNICIAN", "ADMIN"))
                        .pathMatchers(HttpMethod.GET, "/api/technicians/{technicianId}")
                        .access(hasAnyRole("RESIDENT", "TECHNICIAN", "ADMIN"))
                        .pathMatchers(
                                HttpMethod.PUT,
                                "/api/technicians/{technicianId}",
                                "/api/technicians/{technicianId}/skills",
                                "/api/technicians/{technicianId}/availability"
                        )
                        .access(hasRoleOrAdminForPathId("TECHNICIAN", 2))
                        .pathMatchers(
                                HttpMethod.GET,
                                "/api/technicians/{technicianId}/jobs/{maintenanceRequestId}"
                        ).access(hasRoleOrAdminForPathId("TECHNICIAN", 2))
                        .pathMatchers(
                                HttpMethod.PUT,
                                "/api/technicians/{technicianId}/jobs/{maintenanceRequestId}/accept",
                                "/api/technicians/{technicianId}/jobs/{maintenanceRequestId}/start",
                                "/api/technicians/{technicianId}/jobs/{maintenanceRequestId}/complete"
                        ).access(hasRoleOrAdminForPathId("TECHNICIAN", 2))
                        .pathMatchers("/api/technicians/**").access(hasRole("ADMIN"))
                        .anyExchange().denyAll()
                )
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt ->
                        jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)
                ))
                .build();
    }

    @Bean
    public Converter<Jwt, Mono<AbstractAuthenticationToken>> jwtAuthenticationConverter() {
        return jwt -> Mono.just(new JwtAuthenticationToken(
                jwt,
                List.of(new SimpleGrantedAuthority("ROLE_" + jwt.getClaimAsString("role")))
        ));
    }

    private ReactiveAuthorizationManager<AuthorizationContext> hasRole(String role) {
        return (authentication, context) -> authentication
                .map(auth -> new AuthorizationDecision(hasAuthority(auth, role)))
                .defaultIfEmpty(new AuthorizationDecision(false));
    }

    private ReactiveAuthorizationManager<AuthorizationContext> hasAnyRole(String... roles) {
        return (authentication, context) -> authentication
                .map(auth -> new AuthorizationDecision(
                        List.of(roles).stream().anyMatch(role -> hasAuthority(auth, role))
                ))
                .defaultIfEmpty(new AuthorizationDecision(false));
    }

    private ReactiveAuthorizationManager<AuthorizationContext> hasRoleOrAdminForPathId(
            String role,
            int pathSegmentIndex
    ) {
        return (authentication, context) -> authentication
                .map(auth -> new AuthorizationDecision(
                        hasAuthority(auth, "ADMIN")
                                || (hasAuthority(auth, role)
                                && hasMatchingPrincipalId(auth, context, pathSegmentIndex))
                ))
                .defaultIfEmpty(new AuthorizationDecision(false));
    }

    private boolean hasAuthority(Authentication authentication, String role) {
        return authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private boolean hasMatchingPrincipalId(
            Authentication authentication,
            AuthorizationContext context,
            int pathSegmentIndex
    ) {
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            return false;
        }

        String path = context.getExchange().getRequest().getPath().pathWithinApplication().value();
        String[] segments = (path.startsWith("/") ? path.substring(1) : path).split("/");
        if (segments.length <= pathSegmentIndex) {
            return false;
        }

        Object principalId = jwtAuthentication.getToken().getClaims().get("principalId");
        return principalId instanceof Number number
                && number.longValue() > 0
                && Long.toString(number.longValue()).equals(segments[pathSegmentIndex]);
    }
}
