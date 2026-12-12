package com.homeassist.apigateway.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtPublicKeyLoaderTest {
    @Test
    void loadsRsaPublicKeyFromPemFile(@TempDir Path tempDirectory) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keyPair = generator.generateKeyPair();
        String encodedKey = Base64.getMimeEncoder(64, new byte[]{'\n'})
                .encodeToString(keyPair.getPublic().getEncoded());
        Path publicKeyFile = tempDirectory.resolve("public.pem");
        Files.writeString(
                publicKeyFile,
                "-----BEGIN PUBLIC KEY-----\n" + encodedKey + "\n-----END PUBLIC KEY-----\n",
                StandardCharsets.UTF_8
        );

        RSAPublicKey publicKey = new JwtPublicKeyLoader().load(publicKeyFile.toString());

        assertThat(publicKey.getModulus())
                .isEqualTo(((RSAPublicKey) keyPair.getPublic()).getModulus());
    }

    @Test
    void failsClearlyForMissingPublicKeyFile(@TempDir Path tempDirectory) {
        Path missingKey = tempDirectory.resolve("missing.pem");

        assertThrows(IllegalStateException.class, () -> new JwtPublicKeyLoader().load(missingKey.toString()));
    }
}
