package com.homeassist.authservice.service;

import com.homeassist.authservice.entity.AuthAccount;
import com.homeassist.authservice.entity.PrincipalType;
import com.homeassist.authservice.entity.Role;
import com.homeassist.authservice.repository.AuthAccountRepository;
import com.homeassist.authservice.security.EmailNormalizer;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class AdminAccountBootstrapper implements ApplicationRunner {
    private final AuthAccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final String configuredEmail;
    private final String configuredPassword;

    public AdminAccountBootstrapper(
            AuthAccountRepository accountRepository,
            PasswordEncoder passwordEncoder,
            @Value("${homeassist.admin.email:}") String configuredEmail,
            @Value("${homeassist.admin.password:}") String configuredPassword
    ) {
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
        this.configuredEmail = configuredEmail;
        this.configuredPassword = configuredPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        boolean hasEmail = StringUtils.hasText(configuredEmail);
        boolean hasPassword = StringUtils.hasText(configuredPassword);
        if (!hasEmail && !hasPassword) {
            return;
        }
        if (!hasEmail || !hasPassword) {
            throw new IllegalStateException(
                    "Both HOMEASSIST_ADMIN_EMAIL and HOMEASSIST_ADMIN_PASSWORD must be configured together."
            );
        }

        String email = EmailNormalizer.normalize(configuredEmail);
        if (accountRepository.existsByEmailIgnoreCase(email)) {
            return;
        }

        AuthAccount account = new AuthAccount();
        account.setEmail(email);
        account.setPasswordHash(passwordEncoder.encode(configuredPassword));
        account.setRole(Role.ADMIN);
        account.setPrincipalType(PrincipalType.ADMIN);
        account.setPrincipalId(null);
        account.setEnabled(true);
        try {
            accountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException exception) {
            if (accountRepository.existsByEmailIgnoreCase(email)) {
                return;
            }
            throw exception;
        }
    }
}
