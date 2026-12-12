package com.homeassist.authservice.controller;

import com.homeassist.authservice.dto.AuthAccountResponse;
import com.homeassist.authservice.dto.AuthTokenResponse;
import com.homeassist.authservice.dto.LoginRequest;
import com.homeassist.authservice.dto.ResidentRegistrationRequest;
import com.homeassist.authservice.dto.TechnicianActivationRequest;
import com.homeassist.authservice.service.AuthAccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthAccountService authAccountService;

    public AuthController(AuthAccountService authAccountService) {
        this.authAccountService = authAccountService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthAccountResponse registerResident(
            @Valid @RequestBody ResidentRegistrationRequest request
    ) {
        return authAccountService.registerResident(request);
    }

    @PostMapping("/login")
    public AuthTokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authAccountService.login(request);
    }

    @PostMapping("/technician/activate")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthAccountResponse activateTechnician(
            @Valid @RequestBody TechnicianActivationRequest request,
            @RequestHeader(name = "X-HomeAssist-Provisioning-Key", required = false) String provisioningKey
    ) {
        return authAccountService.activateTechnician(request, provisioningKey);
    }
}
