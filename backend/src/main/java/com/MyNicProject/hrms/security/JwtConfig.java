package com.MyNicProject.hrms.security;

import com.MyNicProject.hrms.config.AppProperties;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

@Slf4j
@Configuration
public class JwtConfig {

    private static final int MINIMUM_KEY_BYTES = 32;

    @Bean
    SecretKey jwtSigningKey(AppProperties properties, Environment environment) {
        String configured = properties.security().jwtSecret();
        byte[] key;
        if (configured.isBlank()) {
            if (environment.acceptsProfiles(Profiles.of("prod"))) {
                throw new IllegalStateException("JWT_SECRET is required in the prod profile");
            }
            key = new byte[MINIMUM_KEY_BYTES];
            new SecureRandom().nextBytes(key);
            log.warn("JWT_SECRET is not set: using a random key, so sign-ins end when the server restarts.");
        } else {
            key = configured.getBytes(StandardCharsets.UTF_8);
            if (key.length < MINIMUM_KEY_BYTES) {
                throw new IllegalStateException("JWT_SECRET must be at least 32 bytes long");
            }
        }
        return new SecretKeySpec(key, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtSigningKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSigningKey));
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtSigningKey) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSigningKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(TokenService.ISSUER));
        return decoder;
    }
}
