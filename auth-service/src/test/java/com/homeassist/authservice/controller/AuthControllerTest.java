package com.homeassist.authservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.homeassist.authservice.dto.AuthAccountResponse;
import com.homeassist.authservice.dto.AuthTokenResponse;
import com.homeassist.authservice.dto.ResidentRegistrationRequest;
import com.homeassist.authservice.dto.TechnicianActivationRequest;
import com.homeassist.authservice.entity.PrincipalType;
import com.homeassist.authservice.entity.Role;
import com.homeassist.authservice.exception.GlobalExceptionHandler;
import com.homeassist.authservice.service.AuthAccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerTest {
    private final AuthAccountService authAccountService = mock(AuthAccountService.class);
    private final ObjectMapper objectMapper = new ObjectMapper();
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(authAccountService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void residentRegistrationReturnsCreatedAccountWithoutHash() throws Exception {
        when(authAccountService.registerResident(any(ResidentRegistrationRequest.class)))
                .thenReturn(new AuthAccountResponse(
                        9L,
                        "resident@example.com",
                        Role.RESIDENT,
                        PrincipalType.RESIDENT,
                        14L
                ));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(residentRequest())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountId").value(9))
                .andExpect(jsonPath("$.role").value("RESIDENT"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void loginReturnsTokenAndProfileDetails() throws Exception {
        when(authAccountService.login(any()))
                .thenReturn(new AuthTokenResponse(
                        "signed.jwt",
                        "Bearer",
                        900,
                        new AuthAccountResponse(
                                9L,
                                "resident@example.com",
                                Role.RESIDENT,
                                PrincipalType.RESIDENT,
                                14L
                        )
                ));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"resident@example.com","password":"resident-password"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("signed.jwt"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.account.role").value("RESIDENT"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void technicianActivationPassesProvisioningHeaderToService() throws Exception {
        when(authAccountService.activateTechnician(
                any(TechnicianActivationRequest.class),
                eq("valid-provisioning-key")
        )).thenReturn(new AuthAccountResponse(
                12L,
                "tech@example.com",
                Role.TECHNICIAN,
                PrincipalType.TECHNICIAN,
                33L
        ));

        mockMvc.perform(post("/api/auth/technician/activate")
                        .header("X-HomeAssist-Provisioning-Key", "valid-provisioning-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"technicianId":33,"email":"tech@example.com","password":"tech-password"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("TECHNICIAN"));

        verify(authAccountService).activateTechnician(
                any(TechnicianActivationRequest.class),
                eq("valid-provisioning-key")
        );
    }

    @Test
    void rejectsInvalidRegistrationRequest() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"","email":"not-an-email","password":"","phone":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Request validation failed."));
    }

    private static ResidentRegistrationRequest residentRequest() {
        return new ResidentRegistrationRequest(
                "Resident Name",
                "resident@example.com",
                "resident-password",
                "555-0100",
                "1 Main Street",
                null,
                "Springfield",
                "CA",
                "90001"
        );
    }
}
