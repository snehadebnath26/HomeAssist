package com.homeassist.apigateway.security;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

@Component
public class JwtPublicKeyLoader {
    public RSAPublicKey load(String location) {
        try {
            String pem = Files.readString(resolvePath(location), StandardCharsets.UTF_8);
            byte[] encodedKey = decodePem(pem);
            RSAPublicKey publicKey = (RSAPublicKey) KeyFactory.getInstance("RSA")
                    .generatePublic(new X509EncodedKeySpec(encodedKey));
            if (publicKey.getModulus().bitLength() < 2048) {
                throw new IllegalStateException("Gateway JWT public key must be at least 2048 bits.");
            }
            return publicKey;
        } catch (IOException | InvalidPathException | GeneralSecurityException | ClassCastException exception) {
            throw new IllegalStateException("Unable to load the configured gateway JWT public key.", exception);
        }
    }

    private Path resolvePath(String location) {
        if (location.equals("~")) {
            return Path.of(System.getProperty("user.home"));
        }
        if (location.startsWith("~/")) {
            return Path.of(System.getProperty("user.home"), location.substring(2));
        }
        return Path.of(location);
    }

    private byte[] decodePem(String pem) {
        String beginMarker = "-----BEGIN PUBLIC KEY-----";
        String endMarker = "-----END PUBLIC KEY-----";
        int contentStart = pem.indexOf(beginMarker);
        int contentEnd = pem.indexOf(endMarker);
        if (contentStart < 0 || contentEnd <= contentStart) {
            throw new IllegalStateException("Gateway JWT public key must be X.509 PUBLIC KEY PEM.");
        }
        String encoded = pem.substring(contentStart + beginMarker.length(), contentEnd)
                .replaceAll("\\s", "");
        try {
            return Base64.getDecoder().decode(encoded);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("Gateway JWT public key contains invalid PEM data.");
        }
    }
}
