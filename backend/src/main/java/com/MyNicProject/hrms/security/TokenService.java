package com.MyNicProject.hrms.security;

import com.MyNicProject.hrms.config.AppProperties;
import com.MyNicProject.hrms.entity.Employee;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class TokenService {

    static final String ISSUER = "nextgen-hrms";
    static final String VERSION_CLAIM = "ver";

    private final JwtEncoder encoder;
    private final AppProperties properties;
    private final Clock clock;

    public IssuedToken issue(Employee employee) {
        Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = now.plus(properties.security().tokenTtl());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(employee.getEmployeeId())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim(VERSION_CLAIM, employee.getTokenVersion())
                .build();
        String value = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new IssuedToken(value, expiresAt);
    }

    public record IssuedToken(String value, Instant expiresAt) {
    }
}
