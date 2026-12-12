package com.homeassist.maintenanceservice.client;

import com.homeassist.maintenanceservice.exception.ResidentNotFoundException;
import com.homeassist.maintenanceservice.exception.UserServiceUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

class UserServiceClientTest {
    private MockRestServiceServer server;
    private UserServiceClient userServiceClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        userServiceClient = new UserServiceClient(builder.baseUrl("http://user-service").build());
    }

    @Test
    void validationAcceptsAValidUserResponse() {
        server.expect(requestTo("http://user-service/api/users/17"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        "{\"id\":17,\"name\":\"Resident\",\"email\":\"resident@example.com\"}",
                        MediaType.APPLICATION_JSON
                ));

        assertDoesNotThrow(() -> userServiceClient.validateResident(17L));
        server.verify();
    }

    @Test
    void validationMapsNotFoundToResidentNotFound() {
        server.expect(requestTo("http://user-service/api/users/404"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(NOT_FOUND));

        assertThrows(
                ResidentNotFoundException.class,
                () -> userServiceClient.validateResident(404L)
        );
        server.verify();
    }

    @Test
    void validationMapsServerErrorToUnavailable() {
        server.expect(requestTo("http://user-service/api/users/17"))
                .andRespond(withStatus(SERVICE_UNAVAILABLE));

        assertThrows(
                UserServiceUnavailableException.class,
                () -> userServiceClient.validateResident(17L)
        );
        server.verify();
    }

    @Test
    void validationMapsConnectionFailureToUnavailable() {
        server.expect(requestTo("http://user-service/api/users/17"))
                .andRespond(withException(new IOException("Connection refused")));

        assertThrows(
                UserServiceUnavailableException.class,
                () -> userServiceClient.validateResident(17L)
        );
        server.verify();
    }
}
