package com.homeassist.authservice.client;

import com.homeassist.authservice.client.dto.UserProfileCreateRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class InternalServiceClientTest {
    @Test
    void residentProfileProvisioningUsesTheAuthServiceCredential() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        UserServiceClient client = new UserServiceClient(
                builder,
                "http://user-service",
                "auth-service-test-secret"
        );
        server.expect(requestTo("http://user-service/api/users/register"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(
                        "X-HomeAssist-Internal-Service-Token",
                        "auth-service-test-secret"
                ))
                .andRespond(withSuccess("{\"id\":17}", MediaType.APPLICATION_JSON));

        var response = client.registerResident(new UserProfileCreateRequest(
                "Resident",
                "resident@example.com",
                "password",
                "555-0101",
                "1 Main Street",
                null,
                "Springfield",
                "CA",
                "90210"
        ));

        assertEquals(17L, response.id());
        server.verify();
    }

    @Test
    void technicianProfileVerificationUsesTheAuthServiceCredential() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        TechnicianServiceClient client = new TechnicianServiceClient(
                builder,
                "http://technician-service",
                "auth-service-test-secret"
        );
        server.expect(requestTo("http://technician-service/api/technicians/29"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(
                        "X-HomeAssist-Internal-Service-Token",
                        "auth-service-test-secret"
                ))
                .andRespond(withSuccess(
                        "{\"id\":29,\"email\":\"tech@example.com\"}",
                        MediaType.APPLICATION_JSON
                ));

        var response = client.getTechnician(29L);

        assertEquals(29L, response.id());
        assertEquals("tech@example.com", response.email());
        server.verify();
    }
}
