package com.homeassist.authservice.repository;

import com.homeassist.authservice.entity.AuthAccount;
import com.homeassist.authservice.entity.PrincipalType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AuthAccountRepository extends JpaRepository<AuthAccount, Long> {
    Optional<AuthAccount> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByPrincipalIdAndPrincipalType(Long principalId, PrincipalType principalType);
}
