package com.homeassist.authservice.dto;

import com.homeassist.authservice.entity.AuthAccount;
import com.homeassist.authservice.entity.PrincipalType;
import com.homeassist.authservice.entity.Role;

public record AuthAccountResponse(
        Long accountId,
        String email,
        Role role,
        PrincipalType principalType,
        Long principalId
) {
    public static AuthAccountResponse from(AuthAccount account) {
        return new AuthAccountResponse(
                account.getId(),
                account.getEmail(),
                account.getRole(),
                account.getPrincipalType(),
                account.getPrincipalId()
        );
    }
}
