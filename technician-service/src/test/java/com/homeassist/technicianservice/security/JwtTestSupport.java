package com.homeassist.technicianservice.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.RSASSASigner;
import org.springframework.test.context.DynamicPropertyRegistry;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

final class JwtTestSupport {
    private static final KeyPair SIGNING_KEY_PAIR;
    private static final Path PUBLIC_KEY_FILE;

    static {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            SIGNING_KEY_PAIR = generator.generateKeyPair();
            PUBLIC_KEY_FILE = Files.createTempFile("technician-service-test-", ".pem");
            PUBLIC_KEY_FILE.toFile().deleteOnExit();
            String publicKey = Base64.getMimeEncoder(64, new byte[]{'\n'})
                    .encodeToString(SIGNING_KEY_PAIR.getPublic().getEncoded());
            Files.writeString(
                    PUBLIC_KEY_FILE,
                    "-----BEGIN PUBLIC KEY-----\n" + publicKey + "\n-----END PUBLIC KEY-----\n",
                    StandardCharsets.UTF_8
            );
        } catch (Exception exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private JwtTestSupport() {
    }

    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("homeassist.security.jwt.public-key-file", () -> PUBLIC_KEY_FILE.toString());
        registry.add("homeassist.security.jwt.issuer", () -> "homeassist-auth");
        registry.add("homeassist.security.internal.auth-service-token", () -> "test-auth-service-token");
        registry.add(
                "homeassist.security.internal.maintenance-service-token",
                () -> "test-maintenance-service-token"
        );
    }

    static String token(String role, Long principalId) {
        try {
            long now = System.currentTimeMillis() / 1000;
            Map<String, Object> claims = new LinkedHashMap<>();
            claims.put("iss", "homeassist-auth");
            claims.put("sub", "8003");
            claims.put("principalId", principalId);
            claims.put("role", role);
            claims.put("principalType", role);
            claims.put("iat", now);
            claims.put("exp", now + 600);
            JWSObject jwt = new JWSObject(
                    new JWSHeader.Builder(JWSAlgorithm.RS256).build(),
                    new Payload(claims)
            );
            jwt.sign(new RSASSASigner((RSAPrivateKey) SIGNING_KEY_PAIR.getPrivate()));
            return jwt.serialize();
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to create technician-service test JWT.", exception);
        }
    }
}
