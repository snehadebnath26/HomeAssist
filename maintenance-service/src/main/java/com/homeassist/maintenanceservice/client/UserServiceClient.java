package com.homeassist.maintenanceservice.client;

import com.homeassist.maintenanceservice.dto.UserValidationResponse;
import com.homeassist.maintenanceservice.exception.ResidentNotFoundException;
import com.homeassist.maintenanceservice.exception.UserServiceCommunicationException;
import com.homeassist.maintenanceservice.exception.UserServiceUnavailableException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class UserServiceClient {
    private final RestClient restClient;

    public UserServiceClient(@Qualifier("userServiceRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    public void validateResident(Long residentId) {
        UserValidationResponse resident;
        try {
            resident = restClient.get()
                    .uri("/api/users/{id}", residentId)
                    .retrieve()
                    .onStatus(status -> status.value() == 404, (request, response) -> {
                        throw new ResidentNotFoundException(residentId);
                    })
                    .onStatus(HttpStatusCode::is5xxServerError, (request, response) -> {
                        throw new UserServiceUnavailableException(
                                "User Service is unavailable; the maintenance request was not saved."
                        );
                    })
                    .onStatus(HttpStatusCode::is4xxClientError, (request, response) -> {
                        throw new UserServiceCommunicationException(
                                "User Service rejected resident validation with HTTP "
                                        + response.getStatusCode().value() + "."
                        );
                    })
                    .body(UserValidationResponse.class);
        } catch (ResidentNotFoundException
                 | UserServiceUnavailableException
                 | UserServiceCommunicationException exception) {
            throw exception;
        } catch (ResourceAccessException exception) {
            throw new UserServiceUnavailableException(
                    "User Service could not be reached; the maintenance request was not saved.",
                    exception
            );
        } catch (RestClientException exception) {
            throw new UserServiceCommunicationException(
                    "User Service returned an invalid response.",
                    exception
            );
        }

        if (resident == null || !residentId.equals(resident.id())) {
            throw new UserServiceCommunicationException(
                    "User Service returned an invalid resident response."
            );
        }
    }
}
