package com.homeassist.authservice.service;

import com.homeassist.authservice.entity.AuthAccount;
import com.homeassist.authservice.entity.PrincipalType;
import com.homeassist.authservice.entity.Role;
import com.homeassist.authservice.repository.AuthAccountRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAccountBootstrapperTest {
    @Mock
    private AuthAccountRepository accountRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    @Test
    void createsAdminWithHashedPasswordWhenAccountDoesNotExist() {
        when(accountRepository.existsByEmailIgnoreCase("admin@example.com")).thenReturn(false);
        when(passwordEncoder.encode("bootstrap-password")).thenReturn("$2a$admin-hash");

        AdminAccountBootstrapper bootstrapper = new AdminAccountBootstrapper(
                accountRepository,
                passwordEncoder,
                " ADMIN@Example.com ",
                "bootstrap-password"
        );
        bootstrapper.run(new DefaultApplicationArguments(new String[0]));

        ArgumentCaptor<AuthAccount> accountCaptor = ArgumentCaptor.forClass(AuthAccount.class);
        verify(accountRepository).saveAndFlush(accountCaptor.capture());
        AuthAccount account = accountCaptor.getValue();
        assertEquals("admin@example.com", account.getEmail());
        assertEquals(Role.ADMIN, account.getRole());
        assertEquals(PrincipalType.ADMIN, account.getPrincipalType());
        assertNull(account.getPrincipalId());
        assertEquals("$2a$admin-hash", account.getPasswordHash());
        assertNotEquals("bootstrap-password", account.getPasswordHash());
    }

    @Test
    void doesNotOverwriteAnExistingAccount() {
        when(accountRepository.existsByEmailIgnoreCase("admin@example.com")).thenReturn(true);

        AdminAccountBootstrapper bootstrapper = new AdminAccountBootstrapper(
                accountRepository,
                passwordEncoder,
                "admin@example.com",
                "new-password"
        );
        bootstrapper.run(new DefaultApplicationArguments(new String[0]));

        verify(accountRepository, never()).saveAndFlush(org.mockito.ArgumentMatchers.any());
        verify(passwordEncoder, never()).encode(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void ignoresConcurrentAdminCreationWithoutOverwritingIt() {
        when(accountRepository.existsByEmailIgnoreCase("admin@example.com")).thenReturn(false, true);
        when(passwordEncoder.encode("bootstrap-password")).thenReturn("$2a$admin-hash");
        when(accountRepository.saveAndFlush(org.mockito.ArgumentMatchers.any()))
                .thenThrow(new DataIntegrityViolationException("unique email"));

        AdminAccountBootstrapper bootstrapper = new AdminAccountBootstrapper(
                accountRepository,
                passwordEncoder,
                "admin@example.com",
                "bootstrap-password"
        );

        bootstrapper.run(new DefaultApplicationArguments(new String[0]));

        verify(accountRepository).saveAndFlush(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void requiresAdminBootstrapVariablesAsAPair() {
        AdminAccountBootstrapper bootstrapper = new AdminAccountBootstrapper(
                accountRepository,
                passwordEncoder,
                "admin@example.com",
                ""
        );

        assertThrows(
                IllegalStateException.class,
                () -> bootstrapper.run(new DefaultApplicationArguments(new String[0]))
        );
    }
}
