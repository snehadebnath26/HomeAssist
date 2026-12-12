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
import com.homeassist.authservice.security.EmailNormalizer;
import com.homeassist.authservice.security.TechnicianActivationAuthorizer;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

@Service
public class AuthAccountService {
    private final AuthAccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final UserServiceClient userServiceClient;
    private final TechnicianServiceClient technicianServiceClient;
    private final TechnicianActivationAuthorizer technicianActivationAuthorizer;

    public AuthAccountService(
            AuthAccountRepository accountRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            JwtProperties jwtProperties,
            UserServiceClient userServiceClient,
            TechnicianServiceClient technicianServiceClient,
            TechnicianActivationAuthorizer technicianActivationAuthorizer
    ) {
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
        this.userServiceClient = userServiceClient;
        this.technicianServiceClient = technicianServiceClient;
        this.technicianActivationAuthorizer = technicianActivationAuthorizer;
    }

    public AuthAccountResponse registerResident(ResidentRegistrationRequest request) {
        validatePasswordLength(request.password());
        String email = EmailNormalizer.normalize(request.email());
        ensureEmailAvailable(email);

        UserProfileCreateRequest profileRequest = new UserProfileCreateRequest(
                request.name().trim(),
                email,
                request.password(),
                request.phone().trim(),
                request.addressLine1(),
                request.addressLine2(),
                request.city(),
                request.state(),
                request.postalCode()
        );
        UserProfileResponse profile = userServiceClient.registerResident(profileRequest);

        AuthAccount account = new AuthAccount();
        account.setEmail(email);
        account.setPasswordHash(passwordEncoder.encode(request.password()));
        account.setRole(Role.RESIDENT);
        account.setPrincipalType(PrincipalType.RESIDENT);
        account.setPrincipalId(profile.id());
        return AuthAccountResponse.from(saveAccount(account));
    }

    public AuthTokenResponse login(LoginRequest request) {
        if (exceedsBcryptByteLimit(request.password())) {
            throw invalidCredentials();
        }
        String email = EmailNormalizer.normalize(request.email());
        AuthAccount account = accountRepository.findByEmailIgnoreCase(email)
                .orElseThrow(this::invalidCredentials);
        if (!passwordEncoder.matches(request.password(), account.getPasswordHash()) || !account.isEnabled()) {
            throw invalidCredentials();
        }

        String token = jwtService.generateAccessToken(account);
        return new AuthTokenResponse(
                token,
                "Bearer",
                jwtProperties.getAccessTokenLifetime().toSeconds(),
                AuthAccountResponse.from(account)
        );
    }

    public AuthAccountResponse activateTechnician(
            TechnicianActivationRequest request,
            String provisioningKey
    ) {
        technicianActivationAuthorizer.authorize(provisioningKey);
        validatePasswordLength(request.password());
        String email = EmailNormalizer.normalize(request.email());
        ensureEmailAvailable(email);
        if (accountRepository.existsByPrincipalIdAndPrincipalType(
                request.technicianId(),
                PrincipalType.TECHNICIAN
        )) {
            throw new ApiException(HttpStatus.CONFLICT, "An account already exists for this technician.");
        }

        TechnicianProfileResponse technician = technicianServiceClient.getTechnician(request.technicianId());
        if (!email.equals(EmailNormalizer.normalize(technician.email()))) {
            throw new ApiException(HttpStatus.CONFLICT, "Email does not match the technician profile.");
        }

        AuthAccount account = new AuthAccount();
        account.setEmail(email);
        account.setPasswordHash(passwordEncoder.encode(request.password()));
        account.setRole(Role.TECHNICIAN);
        account.setPrincipalType(PrincipalType.TECHNICIAN);
        account.setPrincipalId(technician.id());
        return AuthAccountResponse.from(saveAccount(account));
    }

    private void ensureEmailAvailable(String email) {
        if (accountRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }
    }

    private void validatePasswordLength(String password) {
        if (exceedsBcryptByteLimit(password)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Password must not exceed 72 UTF-8 bytes."
            );
        }
    }

    private boolean exceedsBcryptByteLimit(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > 72;
    }

    private AuthAccount saveAccount(AuthAccount account) {
        try {
            return accountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException exception) {
            if (accountRepository.existsByEmailIgnoreCase(account.getEmail())) {
                throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
            }
            if (account.getPrincipalId() != null
                    && accountRepository.existsByPrincipalIdAndPrincipalType(
                    account.getPrincipalId(),
                    account.getPrincipalType()
            )) {
                throw new ApiException(HttpStatus.CONFLICT, "An account already exists for this profile.");
            }
            throw exception;
        }
    }

    private ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
    }
}
