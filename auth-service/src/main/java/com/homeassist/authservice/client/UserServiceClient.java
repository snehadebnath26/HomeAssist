package com.homeassist.authservice.client;

import com.homeassist.authservice.client.dto.UserProfileCreateRequest;
import com.homeassist.authservice.client.dto.UserProfileResponse;
import com.homeassist.authservice.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class UserServiceClient {
    private static final String INTERNAL_SERVICE_TOKEN_HEADER =
            "X-HomeAssist-Internal-Service-Token";

    private final RestClient restClient;
    private final String internalServiceToken;

    public UserServiceClient(
            RestClient.Builder builder,
            @Value("${homeassist.services.user-base-url}") String baseUrl,
            @Value("${homeassist.services.internal-service-token:}") String internalServiceToken
    ) {
        this.restClient = builder.baseUrl(baseUrl).build();
        this.internalServiceToken = internalServiceToken;
    }

    public UserProfileResponse registerResident(UserProfileCreateRequest request) {
        if (!StringUtils.hasText(internalServiceToken)) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Auth Service profile provisioning requires HOMEASSIST_AUTH_SERVICE_TOKEN."
            );
        }
        UserProfileResponse response;
        try {
            response = restClient.post()
                    .uri("/api/users/register")
                    .header(INTERNAL_SERVICE_TOKEN_HEADER, internalServiceToken)
                    .body(request)
                    .retrieve()
                    .body(UserProfileResponse.class);
        } catch (RestClientResponseException exception) {
            throw mapResponseFailure(exception);
        } catch (ResourceAccessException exception) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "User Service is unavailable.");
        } catch (RestClientException exception) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "User Service returned an invalid response.");
        }

        if (response == null || response.id() == null || response.id() <= 0) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "User Service returned an invalid response.");
        }
        return response;
    }

    private ApiException mapResponseFailure(RestClientResponseException exception) {
        HttpStatus status = HttpStatus.resolve(exception.getStatusCode().value());
        if (status == HttpStatus.CONFLICT) {
            return new ApiException(HttpStatus.CONFLICT, "A profile with this email already exists.");
        }
        if (status == HttpStatus.BAD_REQUEST) {
            return new ApiException(HttpStatus.BAD_REQUEST, "User profile data was rejected.");
        }
        if (status != null && status.is5xxServerError()) {
            return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "User Service is unavailable.");
        }
        return new ApiException(HttpStatus.BAD_GATEWAY, "User Service could not create the resident profile.");
    }
}
