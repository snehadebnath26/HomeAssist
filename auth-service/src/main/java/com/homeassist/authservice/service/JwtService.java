package com.homeassist.authservice.service;

import com.homeassist.authservice.config.JwtProperties;
import com.homeassist.authservice.entity.AuthAccount;
import com.homeassist.authservice.entity.PrincipalType;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncodingException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.security.interfaces.RSAPrivateKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class JwtService {
    private final RSAPrivateKey signingKey;
    private final JwtDecoder jwtDecoder;
    private final JwtProperties properties;

    public JwtService(RSAPrivateKey signingKey, JwtDecoder jwtDecoder, JwtProperties properties) {
        this.signingKey = signingKey;
        this.jwtDecoder = jwtDecoder;
        this.properties = properties;
        validateProperties();
    }

    public String generateAccessToken(AuthAccount account) {
        if (account == null) {
            throw new IllegalArgumentException("Auth account is required.");
        }
        if (!account.isEnabled()) {
            throw new IllegalStateException("Disabled accounts cannot receive access tokens.");
        }
        if (account.getId() == null) {
            throw new IllegalArgumentException("Auth account must have an ID before issuing a token.");
        }
        if (account.getRole() == null || account.getPrincipalType() == null) {
            throw new IllegalArgumentException("Auth account role and principal type are required.");
        }
        if (account.getPrincipalType() != PrincipalType.ADMIN && account.getPrincipalId() == null) {
            throw new IllegalArgumentException("Non-admin accounts must have a linked principal ID.");
        }

        Instant issuedAt = Instant.now();
        JWTClaimsSet.Builder claimsBuilder = new JWTClaimsSet.Builder()
                .issuer(properties.getIssuer())
                .subject(account.getId().toString())
                .issueTime(Date.from(issuedAt))
                .expirationTime(Date.from(issuedAt.plus(properties.getAccessTokenLifetime())))
                .claim("role", account.getRole().name())
                .claim("principalType", account.getPrincipalType().name());
        if (account.getPrincipalId() != null) {
            claimsBuilder.claim("principalId", account.getPrincipalId());
        }
        Map<String, Object> claimValues = new LinkedHashMap<>(claimsBuilder.build().toJSONObject());
        claimValues.put("principalId", account.getPrincipalId());
        JWSObject signedJwt = new JWSObject(
                new JWSHeader.Builder(JWSAlgorithm.RS256).build(),
                new Payload(claimValues)
        );
        try {
            signedJwt.sign(new RSASSASigner(signingKey));
            return signedJwt.serialize();
        } catch (JOSEException exception) {
            throw new JwtEncodingException("Unable to sign JWT access token.", exception);
        }
    }

    public Jwt validateToken(String token) {
        if (!StringUtils.hasText(token)) {
            throw new BadJwtException("JWT must not be blank.");
        }
        return jwtDecoder.decode(token);
    }

    private void validateProperties() {
        if (!StringUtils.hasText(properties.getIssuer())) {
            throw new IllegalStateException("JWT issuer must be configured.");
        }
        Duration lifetime = properties.getAccessTokenLifetime();
        if (lifetime == null || lifetime.isZero() || lifetime.isNegative()) {
            throw new IllegalStateException("JWT access-token lifetime must be greater than zero.");
        }
    }
}
