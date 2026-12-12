package com.homeassist.maintenanceservice.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.homeassist.maintenanceservice.dto.AvailableTechnicianResponse;
import com.homeassist.maintenanceservice.dto.TechnicianJobAssignmentResponse;
import com.homeassist.maintenanceservice.entity.MaintenanceCategory;
import com.homeassist.maintenanceservice.exception.TechnicianAssignmentConflictException;
import com.homeassist.maintenanceservice.exception.TechnicianAssignmentNotFoundException;
import com.homeassist.maintenanceservice.exception.TechnicianCandidateUnavailableException;
import com.homeassist.maintenanceservice.exception.TechnicianServiceCommunicationException;
import com.homeassist.maintenanceservice.exception.TechnicianServiceUnavailableException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.util.List;

@Component
public class TechnicianServiceClient {
    private static final ParameterizedTypeReference<List<AvailableTechnicianResponse>> TECHNICIAN_LIST_TYPE =
            new ParameterizedTypeReference<>() {
            };
    private static final String INTERNAL_SERVICE_TOKEN_HEADER =
            "X-HomeAssist-Internal-Service-Token";

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String internalServiceToken;

    @Autowired
    public TechnicianServiceClient(
            @Qualifier("technicianServiceRestClient") RestClient restClient,
            ObjectMapper objectMapper,
            @Value("${homeassist.security.internal.maintenance-service-token:}") String internalServiceToken
    ) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.internalServiceToken = internalServiceToken;
    }

    public TechnicianServiceClient(
            @Qualifier("technicianServiceRestClient") RestClient restClient,
            ObjectMapper objectMapper
    ) {
        this(restClient, objectMapper, "");
    }

    public List<AvailableTechnicianResponse> findAvailable(MaintenanceCategory category) {
        try {
            List<AvailableTechnicianResponse> response = restClient.get()
                    .uri("/api/technicians/skill/{skill}?available=true", category.name())
                    .retrieve()
                    .body(TECHNICIAN_LIST_TYPE);
            return response == null ? List.of() : response;
        } catch (HttpClientErrorException.NotFound exception) {
            return List.of();
        } catch (ResourceAccessException exception) {
            throw new TechnicianServiceUnavailableException(
                    "Technician Service could not be reached during discovery.",
                    exception
            );
        } catch (HttpStatusCodeException exception) {
            if (exception.getStatusCode().is5xxServerError()) {
                throw unavailable("Technician Service failed during discovery.", exception);
            }
            throw new TechnicianServiceCommunicationException(
                    "Technician Service rejected technician discovery.",
                    exception
            );
        } catch (RestClientException exception) {
            throw new TechnicianServiceCommunicationException(
                    "Technician Service returned an invalid discovery response.",
                    exception
            );
        }
    }

    public TechnicianJobAssignmentResponse assignJob(Long technicianId, Long maintenanceRequestId) {
        if (!StringUtils.hasText(internalServiceToken)) {
            throw new TechnicianServiceUnavailableException(
                    "Automatic assignment requires HOMEASSIST_MAINTENANCE_SERVICE_TOKEN.",
                    null
            );
        }
        try {
            return restClient.put()
                    .uri("/api/technicians/{technicianId}/jobs/{maintenanceRequestId}",
                            technicianId, maintenanceRequestId)
                    .header(INTERNAL_SERVICE_TOKEN_HEADER, internalServiceToken)
                    .retrieve()
                    .body(TechnicianJobAssignmentResponse.class);
        } catch (HttpClientErrorException.Conflict exception) {
            if (isCandidateUnavailable(exception, technicianId)) {
                throw new TechnicianCandidateUnavailableException(
                        "Technician " + technicianId + " was unavailable for assignment.",
                        exception
                );
            }
            throw new TechnicianAssignmentConflictException(
                    "Technician Service returned an assignment conflict with an uncertain outcome.",
                    exception
            );
        } catch (HttpClientErrorException.NotFound exception) {
            throw new TechnicianAssignmentNotFoundException(
                    "Technician " + technicianId + " was not found during assignment.",
                    exception
            );
        } catch (ResourceAccessException exception) {
            throw new TechnicianServiceUnavailableException(
                    "Technician Service could not be reached during assignment.",
                    exception
            );
        } catch (HttpStatusCodeException exception) {
            if (exception.getStatusCode().is5xxServerError()) {
                throw unavailable("Technician Service failed during assignment.", exception);
            }
            throw new TechnicianServiceCommunicationException(
                    "Technician Service rejected the assignment request.",
                    exception
            );
        } catch (RestClientException exception) {
            throw new TechnicianServiceCommunicationException(
                    "Technician Service returned an invalid assignment response.",
                    exception
            );
        }
    }

    public TechnicianJobAssignmentResponse acceptJob(Long technicianId, Long maintenanceRequestId) {
        return transitionJob(technicianId, maintenanceRequestId, "accept");
    }

    public TechnicianJobAssignmentResponse startJob(Long technicianId, Long maintenanceRequestId) {
        return transitionJob(technicianId, maintenanceRequestId, "start");
    }

    public TechnicianJobAssignmentResponse completeJob(Long technicianId, Long maintenanceRequestId) {
        return transitionJob(technicianId, maintenanceRequestId, "complete");
    }

    public TechnicianJobAssignmentResponse getJob(Long technicianId, Long maintenanceRequestId) {
        try {
            return restClient.get()
                    .uri("/api/technicians/{technicianId}/jobs/{maintenanceRequestId}",
                            technicianId, maintenanceRequestId)
                    .retrieve()
                    .body(TechnicianJobAssignmentResponse.class);
        } catch (HttpClientErrorException.NotFound exception) {
            throw new TechnicianAssignmentNotFoundException(
                    "Technician job was not found.",
                    exception
            );
        } catch (ResourceAccessException exception) {
            throw new TechnicianServiceUnavailableException(
                    "Technician Service could not be reached while retrieving a job.",
                    exception
            );
        } catch (HttpStatusCodeException exception) {
            if (exception.getStatusCode().is5xxServerError()) {
                throw unavailable("Technician Service failed while retrieving a job.", exception);
            }
            if (exception.getStatusCode().value() == 409) {
                throw new TechnicianAssignmentConflictException(
                        "Technician Service returned a conflict while retrieving a job.",
                        exception
                );
            }
            throw new TechnicianServiceCommunicationException(
                    "Technician Service rejected the job lookup.",
                    exception
            );
        } catch (RestClientException exception) {
            throw new TechnicianServiceCommunicationException(
                    "Technician Service returned an invalid job response.",
                    exception
            );
        }
    }

    private TechnicianJobAssignmentResponse transitionJob(
            Long technicianId,
            Long maintenanceRequestId,
            String action
    ) {
        try {
            return restClient.put()
                    .uri("/api/technicians/{technicianId}/jobs/{maintenanceRequestId}/{action}",
                            technicianId, maintenanceRequestId, action)
                    .retrieve()
                    .body(TechnicianJobAssignmentResponse.class);
        } catch (HttpClientErrorException.NotFound exception) {
            throw new TechnicianAssignmentNotFoundException(
                    "Technician job was not found for the requested transition.",
                    exception
            );
        } catch (HttpStatusCodeException exception) {
            if (exception.getStatusCode().is5xxServerError()) {
                throw unavailable("Technician Service failed during a job transition.", exception);
            }
            if (exception.getStatusCode().value() == 409) {
                throw new TechnicianAssignmentConflictException(
                        "Technician Service rejected the job transition.",
                        exception
                );
            }
            throw new TechnicianServiceCommunicationException(
                    "Technician Service rejected the job transition request.",
                    exception
            );
        } catch (ResourceAccessException exception) {
            throw new TechnicianServiceUnavailableException(
                    "Technician Service could not be reached during a job transition.",
                    exception
            );
        } catch (RestClientException exception) {
            throw new TechnicianServiceCommunicationException(
                    "Technician Service returned an invalid job transition response.",
                    exception
            );
        }
    }

    private boolean isCandidateUnavailable(
            HttpClientErrorException.Conflict exception,
            Long technicianId
    ) {
        try {
            JsonNode error = objectMapper.readTree(exception.getResponseBodyAsByteArray());
            return ("Technician " + technicianId + " is unavailable").equals(
                    error.path("message").asText(null)
            );
        } catch (IOException exceptionWhileReadingError) {
            return false;
        }
    }

    private TechnicianServiceUnavailableException unavailable(String message, Throwable cause) {
        return new TechnicianServiceUnavailableException(message, cause);
    }
}
