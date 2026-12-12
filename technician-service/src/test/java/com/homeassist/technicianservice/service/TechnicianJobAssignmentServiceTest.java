package com.homeassist.technicianservice.service;

import com.homeassist.technicianservice.dto.TechnicianJobResponse;
import com.homeassist.technicianservice.entity.TechnicianJob;
import com.homeassist.technicianservice.entity.TechnicianJobStatus;
import com.homeassist.technicianservice.exception.JobAssignmentConflictException;
import com.homeassist.technicianservice.repository.TechnicianJobRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TechnicianJobAssignmentServiceTest {
    @Mock
    private TechnicianJobAssignmentTransaction assignmentTransaction;

    @Mock
    private TechnicianJobRepository technicianJobRepository;

    @InjectMocks
    private TechnicianJobAssignmentService assignmentService;

    @Test
    void resolvesConcurrentDuplicateForSameTechnicianAsIdempotent() {
        TechnicianJob existingJob = job(21L, 54L, 12L);
        when(assignmentTransaction.assign(12L, 54L))
                .thenThrow(new DataIntegrityViolationException("duplicate maintenance request"));
        when(technicianJobRepository.findByMaintenanceRequestId(54L))
                .thenReturn(Optional.of(existingJob));

        TechnicianJobResponse response = assignmentService.assign(12L, 54L);

        assertEquals(21L, response.id());
        assertEquals(12L, response.technicianId());
        assertEquals(TechnicianJobStatus.ASSIGNED, response.status());
    }

    @Test
    void resolvesConcurrentDuplicateForDifferentTechnicianAsConflict() {
        when(assignmentTransaction.assign(12L, 54L))
                .thenThrow(new DataIntegrityViolationException("duplicate maintenance request"));
        when(technicianJobRepository.findByMaintenanceRequestId(54L))
                .thenReturn(Optional.of(job(21L, 54L, 99L)));

        assertThrows(JobAssignmentConflictException.class, () -> assignmentService.assign(12L, 54L));
    }

    @Test
    void propagatesIntegrityFailureWhenNoConcurrentAssignmentExists() {
        DataIntegrityViolationException failure =
                new DataIntegrityViolationException("unexpected database constraint");
        when(assignmentTransaction.assign(12L, 54L)).thenThrow(failure);
        when(technicianJobRepository.findByMaintenanceRequestId(54L)).thenReturn(Optional.empty());

        DataIntegrityViolationException result = assertThrows(
                DataIntegrityViolationException.class,
                () -> assignmentService.assign(12L, 54L)
        );

        assertEquals(failure, result);
    }

    @Test
    void technicianCannotReadAJobAssignedToAnotherTechnician() {
        when(technicianJobRepository.findByMaintenanceRequestId(54L))
                .thenReturn(Optional.of(job(21L, 54L, 99L)));

        assertThrows(AccessDeniedException.class, () -> assignmentService.getJobForTechnician(12L, 54L));

        verify(technicianJobRepository, never()).findByTechnicianIdAndMaintenanceRequestId(12L, 54L);
    }

    @Test
    void technicianCanReadTheirOwnAssignedJob() {
        TechnicianJob ownJob = job(21L, 54L, 12L);
        when(technicianJobRepository.findByMaintenanceRequestId(54L)).thenReturn(Optional.of(ownJob));
        when(technicianJobRepository.findByTechnicianIdAndMaintenanceRequestId(12L, 54L))
                .thenReturn(Optional.of(ownJob));

        TechnicianJobResponse response = assignmentService.getJobForTechnician(12L, 54L);

        assertEquals(12L, response.technicianId());
        assertEquals(54L, response.maintenanceRequestId());
    }

    private TechnicianJob job(Long id, Long maintenanceRequestId, Long technicianId) {
        TechnicianJob job = new TechnicianJob();
        job.setId(id);
        job.setMaintenanceRequestId(maintenanceRequestId);
        job.setTechnicianId(technicianId);
        job.setStatus(TechnicianJobStatus.ASSIGNED);
        return job;
    }
}
