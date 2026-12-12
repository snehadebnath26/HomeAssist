package com.homeassist.technicianservice.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
public class SecurityConfiguration {
    @Bean
    public JwtDecoder jwtDecoder(
            JwtPublicKeyLoader publicKeyLoader,
            @Value("${homeassist.security.jwt.public-key-file}") String publicKeyFile,
            @Value("${homeassist.security.jwt.issuer}") String issuer
    ) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(publicKeyLoader.load(publicKeyFile))
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuer),
                new RequiredJwtClaimsValidator()
        ));
        return decoder;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            @Value("${homeassist.security.internal.auth-service-token:}") String authServiceToken,
            @Value("${homeassist.security.internal.maintenance-service-token:}") String maintenanceServiceToken,
            Converter<Jwt, AbstractAuthenticationToken> jwtAuthenticationConverter
    ) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(
                        new InternalServiceTokenFilter(authServiceToken, maintenanceServiceToken),
                        BearerTokenAuthenticationFilter.class
                )
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.POST, "/api/technicians/register")
                        .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/technicians/available")
                        .hasAnyRole("ADMIN", "RESIDENT", "TECHNICIAN")
                        .requestMatchers(HttpMethod.GET, "/api/technicians/skill/{skill}")
                        .hasAnyRole("ADMIN", "RESIDENT", "TECHNICIAN")
                        .requestMatchers(HttpMethod.GET, "/api/technicians")
                        .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/technicians/{id}")
                        .hasAnyRole("ADMIN", "TECHNICIAN", "AUTH_SERVICE")
                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/technicians/{id}",
                                "/api/technicians/{id}/skills",
                                "/api/technicians/{id}/availability"
                        ).hasAnyRole("ADMIN", "TECHNICIAN")
                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/technicians/{technicianId}/jobs/{maintenanceRequestId}"
                        ).hasAnyRole("ADMIN", "MAINTENANCE_SERVICE")
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/technicians/{technicianId}/jobs/{maintenanceRequestId}"
                        ).hasAnyRole("ADMIN", "TECHNICIAN")
                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/technicians/{technicianId}/jobs/{maintenanceRequestId}/accept",
                                "/api/technicians/{technicianId}/jobs/{maintenanceRequestId}/start",
                                "/api/technicians/{technicianId}/jobs/{maintenanceRequestId}/complete"
                        ).hasAnyRole("ADMIN", "TECHNICIAN")
                        .requestMatchers(HttpMethod.DELETE, "/api/technicians/{id}")
                        .hasRole("ADMIN")
                        .anyRequest().denyAll()
                )
                .oauth2ResourceServer(resourceServer -> resourceServer.jwt(jwt ->
                        jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)
                ))
                .build();
    }

    @Bean
    public Converter<Jwt, AbstractAuthenticationToken> jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authoritiesConverter = new JwtGrantedAuthoritiesConverter();
        authoritiesConverter.setAuthoritiesClaimName("role");
        authoritiesConverter.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authoritiesConverter);
        return converter;
    }
}
