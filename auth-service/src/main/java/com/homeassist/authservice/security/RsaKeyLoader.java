package com.homeassist.authservice.security;

import com.homeassist.authservice.config.JwtProperties;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

@Component
public class RsaKeyLoader {
    public RSAKey load(JwtProperties properties) {
        String privateKeyPem = readKey(
                properties.getPrivateKeyPem(),
                properties.getPrivateKeyFile(),
                "private",
                "AUTH_JWT_PRIVATE_KEY",
                "AUTH_JWT_PRIVATE_KEY_FILE"
        );
        String publicKeyPem = readKey(
                properties.getPublicKeyPem(),
                properties.getPublicKeyFile(),
                "public",
                "AUTH_JWT_PUBLIC_KEY",
                "AUTH_JWT_PUBLIC_KEY_FILE"
        );

        try {
            KeyFactory keyFactory = KeyFactory.getInstance("RSA");
            RSAPrivateKey privateKey = (RSAPrivateKey) keyFactory.generatePrivate(
                    new PKCS8EncodedKeySpec(decodePem(
                            privateKeyPem,
                            "-----BEGIN PRIVATE KEY-----",
                            "-----END PRIVATE KEY-----",
                            "private"
                    ))
            );
            RSAPublicKey publicKey = (RSAPublicKey) keyFactory.generatePublic(
                    new X509EncodedKeySpec(decodePem(
                            publicKeyPem,
                            "-----BEGIN PUBLIC KEY-----",
                            "-----END PUBLIC KEY-----",
                            "public"
                    ))
            );

            if (publicKey.getModulus().bitLength() < 2048) {
                throw new IllegalStateException("Configured JWT RSA keys must be at least 2048 bits.");
            }
            if (!isMatchingKeyPair(privateKey, publicKey)) {
                throw new IllegalStateException("Configured JWT RSA public and private keys do not match.");
            }

            return new RSAKey.Builder(publicKey)
                    .privateKey(privateKey)
                    .keyUse(KeyUse.SIGNATURE)
                    .algorithm(JWSAlgorithm.RS256)
                    .build();
        } catch (GeneralSecurityException | ClassCastException exception) {
            throw new IllegalStateException("Unable to load the configured JWT RSA key pair.", exception);
        }
    }

    private boolean isMatchingKeyPair(RSAPrivateKey privateKey, RSAPublicKey publicKey)
            throws GeneralSecurityException {
        byte[] challenge = "homeassist-auth-rs256-key-pair-check".getBytes(StandardCharsets.UTF_8);
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(privateKey);
        signer.update(challenge);
        byte[] signature = signer.sign();

        Signature verifier = Signature.getInstance("SHA256withRSA");
        verifier.initVerify(publicKey);
        verifier.update(challenge);
        return verifier.verify(signature);
    }

    private String readKey(
            String pem,
            String file,
            String keyType,
            String pemEnvironmentVariable,
            String fileEnvironmentVariable
    ) {
        boolean hasPem = StringUtils.hasText(pem);
        boolean hasFile = StringUtils.hasText(file);
        if (hasPem && hasFile) {
            throw new IllegalStateException(
                    "Configure either " + pemEnvironmentVariable + " or " + fileEnvironmentVariable
                            + " for the JWT " + keyType + " key, not both."
            );
        }
        if (hasPem) {
            return pem;
        }
        if (hasFile) {
            try {
                return Files.readString(Path.of(file), StandardCharsets.UTF_8);
            } catch (IOException | InvalidPathException exception) {
                throw new IllegalStateException(
                        "Unable to read the configured JWT " + keyType + " key file.",
                        exception
                );
            }
        }
        throw new IllegalStateException(
                "JWT " + keyType + " signing key is not configured. Set "
                        + pemEnvironmentVariable + " or " + fileEnvironmentVariable + "."
        );
    }

    private byte[] decodePem(String pem, String beginMarker, String endMarker, String keyType) {
        String normalizedPem = pem.replace("\\n", "\n").trim();
        int contentStart = normalizedPem.indexOf(beginMarker);
        int contentEnd = normalizedPem.indexOf(endMarker);
        if (contentStart < 0 || contentEnd <= contentStart) {
            throw new IllegalStateException(
                    "Configured JWT " + keyType + " key must use " + beginMarker + " PEM format."
            );
        }

        String encodedKey = normalizedPem.substring(
                        contentStart + beginMarker.length(),
                        contentEnd
                )
                .replaceAll("\\s", "");
        try {
            return Base64.getDecoder().decode(encodedKey);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("Configured JWT " + keyType + " key contains invalid PEM data.");
        }
    }
}
