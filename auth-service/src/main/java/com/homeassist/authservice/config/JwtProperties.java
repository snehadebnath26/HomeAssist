package com.homeassist.authservice.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@Getter
@Setter
@ConfigurationProperties(prefix = "homeassist.jwt")
public class JwtProperties {
    private String issuer = "homeassist-auth";
    private Duration accessTokenLifetime = Duration.ofMinutes(15);
    private String privateKeyPem;
    private String publicKeyPem;
    private String privateKeyFile;
    private String publicKeyFile;
}
