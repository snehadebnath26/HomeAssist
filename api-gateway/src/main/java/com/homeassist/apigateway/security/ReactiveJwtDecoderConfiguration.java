package com.homeassist.apigateway.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;

@Configuration(proxyBeanMethods = false)
public class ReactiveJwtDecoderConfiguration {
    @Bean
    public ReactiveJwtDecoder reactiveJwtDecoder(
            JwtPublicKeyLoader publicKeyLoader,
            @Value("${homeassist.security.jwt.public-key-file}") String publicKeyFile,
            @Value("${homeassist.security.jwt.issuer}") String issuer
    ) {
        NimbusReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder.withPublicKey(
                        publicKeyLoader.load(publicKeyFile)
                )
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuer),
                new RequiredJwtClaimsValidator()
        ));
        return decoder;
    }
}
