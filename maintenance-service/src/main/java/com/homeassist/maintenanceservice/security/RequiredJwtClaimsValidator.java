package com.homeassist.maintenanceservice.security;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Set;

public class RequiredJwtClaimsValidator implements OAuth2TokenValidator<Jwt> {
    private static final Set<String> ROLES = Set.of("RESIDENT", "TECHNICIAN", "ADMIN");
    private static final Set<String> PRINCIPAL_TYPES = Set.of("RESIDENT", "TECHNICIAN", "ADMIN");
    private static final OAuth2Error INVALID_TOKEN = new OAuth2Error(
            "invalid_token",
            "Required JWT claims are missing or invalid.",
            null
    );

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        String subject = jwt.getSubject();
        String role = jwt.getClaimAsString("role");
        String principalType = jwt.getClaimAsString("principalType");
        Object principalId = jwt.getClaims().get("principalId");
        if (!jwt.getClaims().containsKey("iss")
                || !jwt.getClaims().containsKey("principalId")
                || subject == null
                || !isPositiveLong(subject)
                || jwt.getIssuedAt() == null
                || jwt.getExpiresAt() == null
                || !ROLES.contains(role)
                || !PRINCIPAL_TYPES.contains(principalType)
                || !role.equals(principalType)
                || !isValidPrincipalId(role, principalId)) {
            return OAuth2TokenValidatorResult.failure(INVALID_TOKEN);
        }
        return OAuth2TokenValidatorResult.success();
    }

    private boolean isValidPrincipalId(String role, Object principalId) {
        if (principalId == null) {
            return "ADMIN".equals(role);
        }
        return principalId instanceof Number number
                && number.doubleValue() == number.longValue()
                && number.longValue() > 0;
    }

    private boolean isPositiveLong(String value) {
        try {
            return Long.parseLong(value) > 0;
        } catch (NumberFormatException exception) {
            return false;
        }
    }
}
