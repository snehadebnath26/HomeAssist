package com.homeassist.maintenanceservice.security;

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
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.core.convert.converter.Converter;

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
            Converter<Jwt, AbstractAuthenticationToken> jwtAuthenticationConverter
    ) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.POST, "/api/maintenance")
                        .hasAnyRole("RESIDENT", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/maintenance")
                        .hasAnyRole("TECHNICIAN", "ADMIN")
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/maintenance/{id}",
                                "/api/maintenance/user/{userId}",
                                "/api/maintenance/status/{status}"
                        ).hasAnyRole("RESIDENT", "TECHNICIAN", "ADMIN")
                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/maintenance/{id}/accept",
                                "/api/maintenance/{id}/start",
                                "/api/maintenance/{id}/complete",
                                "/api/maintenance/{id}/status",
                                "/api/maintenance/{id}/reconcile-completion"
                        ).hasAnyRole("TECHNICIAN", "ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/maintenance/{id}/reconcile-assignment")
                        .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/maintenance/{id}/assign/{technicianId}")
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
