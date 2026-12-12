package com.homeassist.authservice.service;

import com.homeassist.authservice.client.TechnicianServiceClient;
import com.homeassist.authservice.client.UserServiceClient;
import com.homeassist.authservice.client.dto.TechnicianProfileResponse;
import com.homeassist.authservice.client.dto.UserProfileCreateRequest;
import com.homeassist.authservice.client.dto.UserProfileResponse;
import com.homeassist.authservice.config.JwtProperties;
import com.homeassist.authservice.dto.AuthAccountResponse;
import com.homeassist.authservice.dto.AuthTokenResponse;
import com.homeassist.authservice.dto.LoginRequest;
import com.homeassist.authservice.dto.ResidentRegistrationRequest;
import com.homeassist.authservice.dto.TechnicianActivationRequest;
import com.homeassist.authservice.entity.AuthAccount;
import com.homeassist.authservice.entity.PrincipalType;
import com.homeassist.authservice.entity.Role;
import com.homeassist.authservice.exception.ApiException;
import com.homeassist.authservice.repository.AuthAccountRepository;
import com.homeassist.authservice.security.TechnicianActivationAuthorizer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthAccountServiceTest {
    @Mock
    private AuthAccountRepository accountRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;
    @Mock
    private UserServiceClient userServiceClient;
    @Mock
    private TechnicianServiceClient technicianServiceClient;
    @Mock
    private TechnicianActivationAuthorizer technicianActivationAuthorizer;

    private AuthAccountService authAccountService;

    @BeforeEach
    void setUp() {
        JwtProperties jwtProperties = new JwtProperties();
        authAccountService = new AuthAccountService(
                accountRepository,
                passwordEncoder,
                jwtService,
                jwtProperties,
                userServiceClient,
                technicianServiceClient,
                technicianActivationAuthorizer
        );
    }

    @Test
    void registersResidentWithNormalizedEmailAndEncodedPassword() {
        ResidentRegistrationRequest request = residentRequest("Resident@Example.com");
        when(accountRepository.existsByEmailIgnoreCase("resident@example.com")).thenReturn(false);
        when(userServiceClient.registerResident(any(UserProfileCreateRequest.class)))
                .thenReturn(new UserProfileResponse(41L));
        when(passwordEncoder.encode("resident-password")).thenReturn("$2a$encoded-value");
        when(accountRepository.saveAndFlush(any(AuthAccount.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AuthAccountResponse response = authAccountService.registerResident(request);

        ArgumentCaptor<UserProfileCreateRequest> profileRequest =
                ArgumentCaptor.forClass(UserProfileCreateRequest.class);
        verify(userServiceClient).registerResident(profileRequest.capture());
        assertEquals("resident@example.com", profileRequest.getValue().email());
        assertEquals("resident-password", profileRequest.getValue().password());

        ArgumentCaptor<AuthAccount> accountCaptor = ArgumentCaptor.forClass(AuthAccount.class);
        verify(accountRepository).saveAndFlush(accountCaptor.capture());
        AuthAccount account = accountCaptor.getValue();
        assertEquals("resident@example.com", account.getEmail());
        assertEquals("$2a$encoded-value", account.getPasswordHash());
        assertNotEquals("resident-password", account.getPasswordHash());
        assertEquals(Role.RESIDENT, account.getRole());
        assertEquals(PrincipalType.RESIDENT, account.getPrincipalType());
        assertEquals(41L, account.getPrincipalId());
        assertEquals(Role.RESIDENT, response.role());
        assertEquals(41L, response.principalId());
    }

    @Test
    void rejectsDuplicateResidentEmailBeforeCallingUserService() {
        when(accountRepository.existsByEmailIgnoreCase("resident@example.com")).thenReturn(true);

        ApiException exception = assertThrows(
                ApiException.class,
                () -> authAccountService.registerResident(residentRequest("resident@example.com"))
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        verify(userServiceClient, never()).registerResident(any());
        verify(accountRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsPasswordsExceedingBcryptUtf8LimitBeforeCallingUserService() {
        ResidentRegistrationRequest request = new ResidentRegistrationRequest(
                "Resident Name",
                "resident@example.com",
                "é".repeat(37),
                "555-0100",
                null,
                null,
                null,
                null,
                null
        );

        ApiException exception = assertThrows(
                ApiException.class,
                () -> authAccountService.registerResident(request)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        verify(userServiceClient, never()).registerResident(any());
    }

    @Test
    void loginReturnsJwtAndBasicAccountInformation() {
        AuthAccount account = account(7L, "resident@example.com", Role.RESIDENT, PrincipalType.RESIDENT, 41L);
        when(accountRepository.findByEmailIgnoreCase("resident@example.com")).thenReturn(Optional.of(account));
        when(passwordEncoder.matches("resident-password", "stored-hash")).thenReturn(true);
        when(jwtService.generateAccessToken(account)).thenReturn("signed.jwt");

        AuthTokenResponse response = authAccountService.login(
                new LoginRequest("Resident@Example.com", "resident-password")
        );

        assertEquals("signed.jwt", response.accessToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals(Duration.ofMinutes(15).toSeconds(), response.expiresIn());
        assertEquals("resident@example.com", response.account().email());
        assertEquals(Role.RESIDENT, response.account().role());
        assertEquals(41L, response.account().principalId());
    }

    @Test
    void rejectsInvalidPasswordWithUnauthorizedStatus() {
        AuthAccount account = account(7L, "resident@example.com", Role.RESIDENT, PrincipalType.RESIDENT, 41L);
        when(accountRepository.findByEmailIgnoreCase("resident@example.com")).thenReturn(Optional.of(account));
        when(passwordEncoder.matches("wrong-password", "stored-hash")).thenReturn(false);

        ApiException exception = assertThrows(
                ApiException.class,
                () -> authAccountService.login(new LoginRequest("resident@example.com", "wrong-password"))
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatus());
        verify(jwtService, never()).generateAccessToken(any());
    }

    @Test
    void rejectsDisabledAccountWithoutIssuingJwt() {
        AuthAccount account = account(7L, "resident@example.com", Role.RESIDENT, PrincipalType.RESIDENT, 41L);
        account.setEnabled(false);
        when(accountRepository.findByEmailIgnoreCase("resident@example.com")).thenReturn(Optional.of(account));
        when(passwordEncoder.matches("resident-password", "stored-hash")).thenReturn(true);

        ApiException exception = assertThrows(
                ApiException.class,
                () -> authAccountService.login(new LoginRequest("resident@example.com", "resident-password"))
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatus());
        verify(jwtService, never()).generateAccessToken(any());
    }

    @Test
    void activatesTechnicianOnlyAfterProvisioningAndProfileValidation() {
        TechnicianActivationRequest request =
                new TechnicianActivationRequest(17L, " TECH@Example.com ", "technician-password");
        when(accountRepository.existsByEmailIgnoreCase("tech@example.com")).thenReturn(false);
        when(accountRepository.existsByPrincipalIdAndPrincipalType(17L, PrincipalType.TECHNICIAN))
                .thenReturn(false);
        when(technicianServiceClient.getTechnician(17L))
                .thenReturn(new TechnicianProfileResponse(17L, "Tech@example.com"));
        when(passwordEncoder.encode("technician-password")).thenReturn("$2a$tech-hash");
        when(accountRepository.saveAndFlush(any(AuthAccount.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AuthAccountResponse response = authAccountService.activateTechnician(request, "provisioning-key");

        verify(technicianActivationAuthorizer).authorize("provisioning-key");
        ArgumentCaptor<AuthAccount> accountCaptor = ArgumentCaptor.forClass(AuthAccount.class);
        verify(accountRepository).saveAndFlush(accountCaptor.capture());
        AuthAccount account = accountCaptor.getValue();
        assertEquals(Role.TECHNICIAN, account.getRole());
        assertEquals(PrincipalType.TECHNICIAN, account.getPrincipalType());
        assertEquals(17L, account.getPrincipalId());
        assertEquals("tech@example.com", account.getEmail());
        assertEquals("$2a$tech-hash", account.getPasswordHash());
        assertEquals(17L, response.principalId());
    }

    @Test
    void rejectsTechnicianActivationWhenProfileEmailDoesNotMatch() {
        when(accountRepository.existsByEmailIgnoreCase("someone@example.com")).thenReturn(false);
        when(accountRepository.existsByPrincipalIdAndPrincipalType(17L, PrincipalType.TECHNICIAN))
                .thenReturn(false);
        when(technicianServiceClient.getTechnician(17L))
                .thenReturn(new TechnicianProfileResponse(17L, "technician@example.com"));

        ApiException exception = assertThrows(
                ApiException.class,
                () -> authAccountService.activateTechnician(
                        new TechnicianActivationRequest(17L, "someone@example.com", "technician-password"),
                        "provisioning-key"
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        verify(accountRepository, never()).saveAndFlush(any());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void rejectsSecondTechnicianAccountForTheSameProfile() {
        when(accountRepository.existsByEmailIgnoreCase("tech@example.com")).thenReturn(false);
        when(accountRepository.existsByPrincipalIdAndPrincipalType(17L, PrincipalType.TECHNICIAN))
                .thenReturn(true);

        ApiException exception = assertThrows(
                ApiException.class,
                () -> authAccountService.activateTechnician(
                        new TechnicianActivationRequest(17L, "tech@example.com", "technician-password"),
                        "provisioning-key"
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        verify(technicianServiceClient, never()).getTechnician(any());
        verify(accountRepository, never()).saveAndFlush(any());
    }

    private static ResidentRegistrationRequest residentRequest(String email) {
        return new ResidentRegistrationRequest(
                "Resident Name",
                email,
                "resident-password",
                "555-0100",
                "1 Main Street",
                null,
                "Springfield",
                "CA",
                "90001"
        );
    }

    private static AuthAccount account(
            Long id,
            String email,
            Role role,
            PrincipalType principalType,
            Long principalId
    ) {
        AuthAccount account = new AuthAccount();
        account.setId(id);
        account.setEmail(email);
        account.setPasswordHash("stored-hash");
        account.setRole(role);
        account.setPrincipalType(principalType);
        account.setPrincipalId(principalId);
        account.setEnabled(true);
        return account;
    }
}
