package com.homeassist.authservice.client;

import com.homeassist.authservice.client.dto.TechnicianProfileResponse;
import com.homeassist.authservice.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class TechnicianServiceClient {
    private static final String INTERNAL_SERVICE_TOKEN_HEADER =
            "X-HomeAssist-Internal-Service-Token";

    private final RestClient restClient;
    private final String internalServiceToken;

    public TechnicianServiceClient(
            RestClient.Builder builder,
            @Value("${homeassist.services.technician-base-url}") String baseUrl,
            @Value("${homeassist.services.internal-service-token:}") String internalServiceToken
    ) {
        this.restClient = builder.baseUrl(baseUrl).build();
        this.internalServiceToken = internalServiceToken;
    }

    public TechnicianProfileResponse getTechnician(Long technicianId) {
        if (!StringUtils.hasText(internalServiceToken)) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Technician verification requires HOMEASSIST_AUTH_SERVICE_TOKEN."
            );
        }
        TechnicianProfileResponse response;
        try {
            response = restClient.get()
                    .uri("/api/technicians/{id}", technicianId)
                    .header(INTERNAL_SERVICE_TOKEN_HEADER, internalServiceToken)
                    .retrieve()
                    .body(TechnicianProfileResponse.class);
        } catch (RestClientResponseException exception) {
            HttpStatus status = HttpStatus.resolve(exception.getStatusCode().value());
            if (status == HttpStatus.NOT_FOUND) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Technician profile was not found.");
            }
            if (status != null && status.is5xxServerError()) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Technician Service is unavailable.");
            }
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Technician Service could not verify the profile.");
        } catch (ResourceAccessException exception) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Technician Service is unavailable.");
        } catch (RestClientException exception) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Technician Service returned an invalid response.");
        }

        if (response == null
                || response.id() == null
                || !response.id().equals(technicianId)
                || !StringUtils.hasText(response.email())) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Technician Service returned an invalid response.");
        }
        return response;
    }
}
