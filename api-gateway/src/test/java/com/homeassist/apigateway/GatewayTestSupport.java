package com.homeassist.apigateway;

import com.homeassist.apigateway.security.AuthenticatedIdentityHeadersFilter;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.RSASSASigner;
import org.springframework.test.context.DynamicPropertyRegistry;
import reactor.core.publisher.Mono;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

final class GatewayTestSupport {
    private static final KeyPair SIGNING_KEY_PAIR;
    private static final Path PUBLIC_KEY_FILE;

    static {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            SIGNING_KEY_PAIR = generator.generateKeyPair();
            PUBLIC_KEY_FILE = Files.createTempFile("homeassist-gateway-test-", ".pem");
            PUBLIC_KEY_FILE.toFile().deleteOnExit();
            Files.writeString(PUBLIC_KEY_FILE, publicKeyPem(SIGNING_KEY_PAIR), StandardCharsets.UTF_8);
        } catch (Exception exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private GatewayTestSupport() {
    }

    static void registerJwtProperties(DynamicPropertyRegistry registry) {
        registry.add(
                "homeassist.security.jwt.public-key-file",
                () -> PUBLIC_KEY_FILE.toString()
        );
        registry.add("homeassist.security.jwt.issuer", () -> "homeassist-auth");
    }

    static String token(String role, String principalType, Long principalId) {
        long now = System.currentTimeMillis() / 1000;
        return createToken(
                role,
                principalType,
                principalId,
                "homeassist-auth",
                now + 600,
                SIGNING_KEY_PAIR
        );
    }

    static String expiredToken(String role, String principalType, Long principalId) {
        long now = System.currentTimeMillis() / 1000;
        return createToken(
                role,
                principalType,
                principalId,
                "homeassist-auth",
                now - 300,
                SIGNING_KEY_PAIR
        );
    }

    static String wrongIssuerToken(String role, String principalType, Long principalId) {
        long now = System.currentTimeMillis() / 1000;
        return createToken(
                role,
                principalType,
                principalId,
                "wrong-issuer",
                now + 600,
                SIGNING_KEY_PAIR
        );
    }

    static String tokenSignedByUntrustedKey(String role, String principalType, Long principalId) {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return createToken(
                    role,
                    principalType,
                    principalId,
                    "homeassist-auth",
                    System.currentTimeMillis() / 1000 + 600,
                    generator.generateKeyPair()
            );
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to create an untrusted gateway test token.", exception);
        }
    }

    private static String createToken(
            String role,
            String principalType,
            Long principalId,
            String issuer,
            long expiration,
            KeyPair signingKeyPair
    ) {
        try {
            long now = System.currentTimeMillis() / 1000;
            Map<String, Object> claims = new LinkedHashMap<>();
            claims.put("iss", issuer);
            claims.put("sub", "9001");
            claims.put("principalId", principalId);
            claims.put("role", role);
            claims.put("principalType", principalType);
            claims.put("iat", now);
            claims.put("exp", expiration);

            JWSObject jwt = new JWSObject(
                    new JWSHeader.Builder(JWSAlgorithm.RS256).build(),
                    new Payload(claims)
            );
            jwt.sign(new RSASSASigner((RSAPrivateKey) signingKeyPair.getPrivate()));
            return jwt.serialize();
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to create a gateway test token.", exception);
        }
    }

    static DisposableServer startEchoServer() {
        return HttpServer.create()
                .host("127.0.0.1")
                .port(0)
                .handle((request, response) -> response
                        .header(
                                "X-Echo-Trusted-Subject",
                                headerValue(request.requestHeaders().get(
                                        AuthenticatedIdentityHeadersFilter.SUBJECT_HEADER
                                ))
                        )
                        .header(
                                "X-Echo-Principal-Id",
                                headerValue(request.requestHeaders().get(
                                        AuthenticatedIdentityHeadersFilter.PRINCIPAL_ID_HEADER
                                ))
                        )
                        .header(
                                "X-Echo-Role",
                                headerValue(request.requestHeaders().get(
                                        AuthenticatedIdentityHeadersFilter.ROLE_HEADER
                                ))
                        )
                        .header(
                                "X-Echo-Principal-Type",
                                headerValue(request.requestHeaders().get(
                                        AuthenticatedIdentityHeadersFilter.PRINCIPAL_TYPE_HEADER
                                ))
                        )
                        .header(
                                "X-Echo-Authorization",
                                headerValue(request.requestHeaders().get("Authorization"))
                        )
                        .header(
                                "X-Echo-Spoofable-User",
                                headerValue(request.requestHeaders().get("X-Authenticated-User"))
                        )
                        .header(
                                "X-Echo-Internal-Service-Token",
                                headerValue(request.requestHeaders().get(
                                        AuthenticatedIdentityHeadersFilter.INTERNAL_SERVICE_TOKEN_HEADER
                                ))
                        )
                        .status(200)
                        .sendString(Mono.just("ok"))
                        .then())
                .bindNow();
    }

    private static String headerValue(String value) {
        return value == null ? "absent" : value;
    }

    private static String publicKeyPem(KeyPair keyPair) {
        String encoded = Base64.getMimeEncoder(64, new byte[]{'\n'})
                .encodeToString(keyPair.getPublic().getEncoded());
        return "-----BEGIN PUBLIC KEY-----\n"
                + encoded
                + "\n-----END PUBLIC KEY-----\n";
    }
}
