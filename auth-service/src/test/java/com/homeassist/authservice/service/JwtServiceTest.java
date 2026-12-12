package com.homeassist.authservice.service;

import com.homeassist.authservice.config.JwtProperties;
import com.homeassist.authservice.entity.AuthAccount;
import com.homeassist.authservice.entity.PrincipalType;
import com.homeassist.authservice.entity.Role;
import com.homeassist.authservice.security.RsaKeyLoader;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {
    private static final String ISSUER = "homeassist-auth";
    private static KeyPair signingKeyPair;
    private static JwtService jwtService;

    @BeforeAll
    static void setUp() throws Exception {
        signingKeyPair = generateKeyPair();
        JwtDecoder jwtDecoder = decoderFor(signingKeyPair);
        JwtProperties properties = new JwtProperties();
        properties.setIssuer(ISSUER);
        jwtService = new JwtService(
                (RSAPrivateKey) signingKeyPair.getPrivate(),
                jwtDecoder,
                properties
        );
    }

    @Test
    void generatesAndValidatesTokenWithAccountClaims() {
        String token = jwtService.generateAccessToken(residentAccount());

        Jwt jwt = jwtService.validateToken(token);

        assertEquals("42", jwt.getSubject());
        assertEquals(ISSUER, jwt.getClaimAsString("iss"));
        assertEquals(Role.RESIDENT.name(), jwt.getClaimAsString("role"));
        assertEquals(PrincipalType.RESIDENT.name(), jwt.getClaimAsString("principalType"));
        assertEquals(19L, ((Number) jwt.getClaim("principalId")).longValue());
        assertNotNull(jwt.getIssuedAt());
        assertNotNull(jwt.getExpiresAt());
        assertTrue(jwt.getExpiresAt().isAfter(jwt.getIssuedAt()));
        assertEquals(
                900,
                jwt.getExpiresAt().getEpochSecond() - jwt.getIssuedAt().getEpochSecond()
        );
        assertEquals("RS256", jwt.getHeaders().get("alg"));
        assertFalse(jwt.getClaims().containsKey("password"));
        assertFalse(jwt.getClaims().containsKey("passwordHash"));
    }

    @Test
    void rejectsExpiredToken() throws Exception {
        Instant now = Instant.now();
        String expiredToken = signedToken(
                signingKeyPair,
                ISSUER,
                now.minusSeconds(600),
                now.minusSeconds(300),
                19L
        );

        assertThrows(JwtException.class, () -> jwtService.validateToken(expiredToken));
    }

    @Test
    void includesNullPrincipalIdForAdminAccount() {
        AuthAccount account = residentAccount();
        account.setRole(Role.ADMIN);
        account.setPrincipalType(PrincipalType.ADMIN);
        account.setPrincipalId(null);

        Jwt jwt = jwtService.validateToken(jwtService.generateAccessToken(account));

        assertTrue(jwt.getClaims().containsKey("principalId"));
        assertNull(jwt.getClaim("principalId"));
    }

    @Test
    void rejectsTokenSignedByAnotherKey() throws Exception {
        KeyPair untrustedKeyPair = generateKeyPair();
        Instant now = Instant.now();
        String token = signedToken(
                untrustedKeyPair,
                ISSUER,
                now,
                now.plusSeconds(900),
                19L
        );

        assertThrows(JwtException.class, () -> jwtService.validateToken(token));
    }

    @Test
    void rejectsTokenWithWrongIssuer() throws Exception {
        Instant now = Instant.now();
        String token = signedToken(
                signingKeyPair,
                "another-service",
                now,
                now.plusSeconds(900),
                19L
        );

        assertThrows(JwtException.class, () -> jwtService.validateToken(token));
    }

    @Test
    void rejectsMalformedToken() {
        assertThrows(JwtException.class, () -> jwtService.validateToken("not-a-jwt"));
    }

    @Test
    void rejectsDisabledAccount() {
        AuthAccount account = residentAccount();
        account.setEnabled(false);

        assertThrows(IllegalStateException.class, () -> jwtService.generateAccessToken(account));
    }

    @Test
    void failsClearlyWhenSigningKeysAreMissing() {
        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> new RsaKeyLoader().load(new JwtProperties())
        );

        assertTrue(exception.getMessage().contains("AUTH_JWT_PRIVATE_KEY"));
    }

    @Test
    void loadsConfiguredPemKeysAndRejectsMismatchedPairs() throws Exception {
        JwtProperties properties = new JwtProperties();
        properties.setPrivateKeyPem(toPem(
                "PRIVATE KEY",
                signingKeyPair.getPrivate().getEncoded()
        ));
        properties.setPublicKeyPem(toPem(
                "PUBLIC KEY",
                signingKeyPair.getPublic().getEncoded()
        ));

        RSAKey loadedKey = new RsaKeyLoader().load(properties);

        assertEquals(
                ((RSAPublicKey) signingKeyPair.getPublic()).getModulus(),
                loadedKey.toRSAPublicKey().getModulus()
        );

        JwtProperties mismatchedProperties = new JwtProperties();
        mismatchedProperties.setPrivateKeyPem(properties.getPrivateKeyPem());
        mismatchedProperties.setPublicKeyPem(toPem(
                "PUBLIC KEY",
                generateKeyPair().getPublic().getEncoded()
        ));
        assertThrows(
                IllegalStateException.class,
                () -> new RsaKeyLoader().load(mismatchedProperties)
        );
    }

    @Test
    void loadsKeysFromConfiguredPemFiles(@TempDir Path tempDirectory) throws Exception {
        Path privateKeyFile = tempDirectory.resolve("private.pem");
        Path publicKeyFile = tempDirectory.resolve("public.pem");
        Files.writeString(privateKeyFile, toPem("PRIVATE KEY", signingKeyPair.getPrivate().getEncoded()));
        Files.writeString(publicKeyFile, toPem("PUBLIC KEY", signingKeyPair.getPublic().getEncoded()));
        JwtProperties properties = new JwtProperties();
        properties.setPrivateKeyFile(privateKeyFile.toString());
        properties.setPublicKeyFile(publicKeyFile.toString());

        RSAKey loadedKey = new RsaKeyLoader().load(properties);

        assertEquals(
                ((RSAPublicKey) signingKeyPair.getPublic()).getModulus(),
                loadedKey.toRSAPublicKey().getModulus()
        );
    }

    private static AuthAccount residentAccount() {
        AuthAccount account = new AuthAccount();
        account.setId(42L);
        account.setEnabled(true);
        account.setPrincipalId(19L);
        account.setRole(Role.RESIDENT);
        account.setPrincipalType(PrincipalType.RESIDENT);
        return account;
    }

    private static KeyPair generateKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private static String signedToken(
            KeyPair keyPair,
            String issuer,
            Instant issuedAt,
            Instant expiresAt,
            Long principalId
    ) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject("42")
                .issueTime(Date.from(issuedAt))
                .expirationTime(Date.from(expiresAt))
                .claim("principalId", principalId)
                .claim("role", Role.RESIDENT.name())
                .claim("principalType", PrincipalType.RESIDENT.name())
                .build();
        SignedJWT signedJwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).build(),
                claims
        );
        signedJwt.sign(new RSASSASigner((RSAPrivateKey) keyPair.getPrivate()));
        return signedJwt.serialize();
    }

    private static JwtDecoder decoderFor(KeyPair keyPair) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) keyPair.getPublic())
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        return decoder;
    }

    private static String toPem(String keyType, byte[] encodedKey) {
        String encoded = Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(encodedKey);
        return "-----BEGIN " + keyType + "-----\n"
                + encoded
                + "\n-----END " + keyType + "-----";
    }
}
