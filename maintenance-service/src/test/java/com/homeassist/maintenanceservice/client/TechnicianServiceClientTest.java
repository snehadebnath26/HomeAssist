package com.homeassist.maintenanceservice.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.homeassist.maintenanceservice.dto.AvailableTechnicianResponse;
import com.homeassist.maintenanceservice.dto.TechnicianJobAssignmentResponse;
import com.homeassist.maintenanceservice.entity.MaintenanceCategory;
import com.homeassist.maintenanceservice.exception.TechnicianAssignmentConflictException;
import com.homeassist.maintenanceservice.exception.TechnicianAssignmentNotFoundException;
import com.homeassist.maintenanceservice.exception.TechnicianCandidateUnavailableException;
import com.homeassist.maintenanceservice.exception.TechnicianServiceUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class TechnicianServiceClientTest {
    private MockRestServiceServer server;
    private TechnicianServiceClient technicianServiceClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        technicianServiceClient = new TechnicianServiceClient(
                builder.baseUrl("http://technician-service").build(),
                new ObjectMapper(),
                "test-maintenance-service-token"
        );
    }

    @Test
    void discoveryDeserializesOnlyTheRequiredFields() {
        server.expect(requestTo("http://technician-service/api/technicians/skill/PLUMBING?available=true"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        "[{\"id\":17,\"name\":\"Technician\",\"skills\":[\"PLUMBING\"],"
                                + "\"available\":true,\"experience\":5}]",
                        MediaType.APPLICATION_JSON
                ));

        List<AvailableTechnicianResponse> result =
                technicianServiceClient.findAvailable(MaintenanceCategory.PLUMBING);

        assertEquals(1, result.size());
        assertEquals(17L, result.get(0).id());
        assertEquals(true, result.get(0).available());
        assertEquals(java.util.Set.of("PLUMBING"), result.get(0).skills());
        server.verify();
    }

    @Test
    void discoveryNotFoundMeansNoCandidates() {
        server.expect(requestTo("http://technician-service/api/technicians/skill/PLUMBING?available=true"))
                .andRespond(withStatus(NOT_FOUND));

        assertEquals(List.of(), technicianServiceClient.findAvailable(MaintenanceCategory.PLUMBING));
        server.verify();
    }

    @Test
    void discoveryConnectionFailureIsUnavailable() {
        server.expect(requestTo("http://technician-service/api/technicians/skill/PLUMBING?available=true"))
                .andRespond(withException(new IOException("Connection refused")));

        assertThrows(
                TechnicianServiceUnavailableException.class,
                () -> technicianServiceClient.findAvailable(MaintenanceCategory.PLUMBING)
        );
        server.verify();
    }

    @Test
    void discoveryServerErrorIsUnavailable() {
        server.expect(requestTo("http://technician-service/api/technicians/skill/PLUMBING?available=true"))
                .andRespond(withStatus(SERVICE_UNAVAILABLE));

        assertThrows(
                TechnicianServiceUnavailableException.class,
                () -> technicianServiceClient.findAvailable(MaintenanceCategory.PLUMBING)
        );
        server.verify();
    }

    @Test
    void assignmentUsesPutWithoutARequestBodyAndDeserializesResponse() {
        server.expect(requestTo("http://technician-service/api/technicians/17/jobs/44"))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(header(
                        "X-HomeAssist-Internal-Service-Token",
                        "test-maintenance-service-token"
                ))
                .andExpect(content().string(""))
                .andRespond(withSuccess(
                        "{\"id\":21,\"maintenanceRequestId\":44,\"technicianId\":17,"
                                + "\"status\":\"ASSIGNED\","
                                + "\"assignedAt\":\"2026-01-02T03:04:05Z\","
                                + "\"updatedAt\":\"2026-01-02T03:04:05Z\"}",
                        MediaType.APPLICATION_JSON
                ));

        TechnicianJobAssignmentResponse result = technicianServiceClient.assignJob(17L, 44L);

        assertEquals(44L, result.maintenanceRequestId());
        assertEquals(17L, result.technicianId());
        assertEquals("ASSIGNED", result.status());
        server.verify();
    }

    @Test
    void assignmentConflictIsCandidateUnavailableOnlyForTheKnownUnavailableMessage() {
        server.expect(requestTo("http://technician-service/api/technicians/17/jobs/44"))
                .andRespond(withStatus(CONFLICT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"status\":409,\"message\":\"Technician 17 is unavailable\"}"));

        assertThrows(
                TechnicianCandidateUnavailableException.class,
                () -> technicianServiceClient.assignJob(17L, 44L)
        );
        server.verify();
    }

    @Test
    void assignmentConflictWithUncertainMeaningIsNotTreatedAsRetryable() {
        server.expect(requestTo("http://technician-service/api/technicians/17/jobs/44"))
                .andRespond(withStatus(CONFLICT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"status\":409,\"message\":\"Maintenance request 44 is already assigned\"}"));

        assertThrows(
                TechnicianAssignmentConflictException.class,
                () -> technicianServiceClient.assignJob(17L, 44L)
        );
        server.verify();
    }

    @Test
    void assignmentNotFoundIsReportedSeparately() {
        server.expect(requestTo("http://technician-service/api/technicians/17/jobs/44"))
                .andRespond(withStatus(NOT_FOUND));

        assertThrows(
                TechnicianAssignmentNotFoundException.class,
                () -> technicianServiceClient.assignJob(17L, 44L)
        );
        server.verify();
    }

    @Test
    void assignmentServerErrorIsUnavailable() {
        server.expect(requestTo("http://technician-service/api/technicians/17/jobs/44"))
                .andRespond(withStatus(SERVICE_UNAVAILABLE));

        assertThrows(
                TechnicianServiceUnavailableException.class,
                () -> technicianServiceClient.assignJob(17L, 44L)
        );
        server.verify();
    }

    @Test
    void assignmentConnectionFailureIsUnavailable() {
        server.expect(requestTo("http://technician-service/api/technicians/17/jobs/44"))
                .andRespond(withException(new IOException("Connection refused")));

        assertThrows(
                TechnicianServiceUnavailableException.class,
                () -> technicianServiceClient.assignJob(17L, 44L)
        );
        server.verify();
    }

    @Test
    void acceptTransitionUsesTheExpectedPutEndpointWithoutBody() {
        server.expect(requestTo("http://technician-service/api/technicians/17/jobs/44/accept"))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(content().string(""))
                .andRespond(withSuccess(
                        "{\"id\":21,\"maintenanceRequestId\":44,\"technicianId\":17,"
                                + "\"status\":\"ACCEPTED\"}",
                        MediaType.APPLICATION_JSON
                ));

        TechnicianJobAssignmentResponse result = technicianServiceClient.acceptJob(17L, 44L);

        assertEquals("ACCEPTED", result.status());
        server.verify();
    }

    @Test
    void startTransitionUsesTheExpectedPutEndpoint() {
        server.expect(requestTo("http://technician-service/api/technicians/17/jobs/44/start"))
                .andExpect(method(HttpMethod.PUT))
                .andRespond(withSuccess(
                        "{\"id\":21,\"maintenanceRequestId\":44,\"technicianId\":17,"
                                + "\"status\":\"IN_PROGRESS\"}",
                        MediaType.APPLICATION_JSON
                ));

        TechnicianJobAssignmentResponse result = technicianServiceClient.startJob(17L, 44L);

        assertEquals("IN_PROGRESS", result.status());
        server.verify();
    }

    @Test
    void completeTransitionUsesTheExpectedPutEndpoint() {
        server.expect(requestTo("http://technician-service/api/technicians/17/jobs/44/complete"))
                .andExpect(method(HttpMethod.PUT))
                .andRespond(withSuccess(
                        "{\"id\":21,\"maintenanceRequestId\":44,\"technicianId\":17,"
                                + "\"status\":\"COMPLETED\"}",
                        MediaType.APPLICATION_JSON
                ));

        TechnicianJobAssignmentResponse result = technicianServiceClient.completeJob(17L, 44L);

        assertEquals("COMPLETED", result.status());
        server.verify();
    }

    @Test
    void jobLookupUsesTheExistingGetEndpoint() {
        server.expect(requestTo("http://technician-service/api/technicians/17/jobs/44"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        "{\"id\":21,\"maintenanceRequestId\":44,\"technicianId\":17,"
                                + "\"status\":\"COMPLETED\"}",
                        MediaType.APPLICATION_JSON
                ));

        TechnicianJobAssignmentResponse result = technicianServiceClient.getJob(17L, 44L);

        assertEquals(44L, result.maintenanceRequestId());
        assertEquals(17L, result.technicianId());
        assertEquals("COMPLETED", result.status());
        server.verify();
    }

    @Test
    void lifecycle404IsMappedToNotFound() {
        server.expect(requestTo("http://technician-service/api/technicians/17/jobs/44/accept"))
                .andRespond(withStatus(NOT_FOUND));

        assertThrows(
                TechnicianAssignmentNotFoundException.class,
                () -> technicianServiceClient.acceptJob(17L, 44L)
        );
        server.verify();
    }

    @Test
    void lifecycle409IsMappedToConflict() {
        server.expect(requestTo("http://technician-service/api/technicians/17/jobs/44/start"))
                .andRespond(withStatus(CONFLICT));

        assertThrows(
                TechnicianAssignmentConflictException.class,
                () -> technicianServiceClient.startJob(17L, 44L)
        );
        server.verify();
    }

    @Test
    void lifecycle5xxIsMappedToUnavailable() {
        server.expect(requestTo("http://technician-service/api/technicians/17/jobs/44/complete"))
                .andRespond(withStatus(SERVICE_UNAVAILABLE));

        assertThrows(
                TechnicianServiceUnavailableException.class,
                () -> technicianServiceClient.completeJob(17L, 44L)
        );
        server.verify();
    }

    @Test
    void lifecycleConnectionFailureIsMappedToUnavailable() {
        server.expect(requestTo("http://technician-service/api/technicians/17/jobs/44/accept"))
                .andRespond(withException(new IOException("Connection refused")));

        assertThrows(
                TechnicianServiceUnavailableException.class,
                () -> technicianServiceClient.acceptJob(17L, 44L)
        );
        server.verify();
    }
}
