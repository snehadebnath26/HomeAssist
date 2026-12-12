package com.homeassist.technicianservice.service;

import com.homeassist.technicianservice.dto.TechnicianJobResponse;
import com.homeassist.technicianservice.entity.Technician;
import com.homeassist.technicianservice.entity.TechnicianJob;
import com.homeassist.technicianservice.entity.TechnicianJobStatus;
import com.homeassist.technicianservice.exception.JobAssignmentConflictException;
import com.homeassist.technicianservice.exception.TechnicianNotFoundException;
import com.homeassist.technicianservice.repository.TechnicianJobRepository;
import com.homeassist.technicianservice.repository.TechnicianRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TechnicianJobAssignmentTransactionTest {
    @Mock
    private TechnicianRepository technicianRepository;

    @Mock
    private TechnicianJobRepository technicianJobRepository;

    @InjectMocks
    private TechnicianJobAssignmentTransaction assignmentTransaction;

    @Test
    void assignsJobAndMarksTechnicianUnavailable() {
        Technician technician = technician(12L, true);
        when(technicianRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(technician));
        when(technicianJobRepository.findByMaintenanceRequestId(54L)).thenReturn(Optional.empty());
        when(technicianJobRepository.saveAndFlush(any(TechnicianJob.class))).thenAnswer(invocation -> {
            TechnicianJob job = invocation.getArgument(0);
            job.setId(21L);
            return job;
        });

        TechnicianJobResponse response = assignmentTransaction.assign(12L, 54L);

        assertEquals(21L, response.id());
        assertEquals(54L, response.maintenanceRequestId());
        assertEquals(12L, response.technicianId());
        assertEquals(TechnicianJobStatus.ASSIGNED, response.status());
        assertFalse(technician.isAvailable());
        verify(technicianJobRepository).saveAndFlush(any(TechnicianJob.class));
        verify(technicianRepository).save(technician);
    }

    @Test
    void repeatedAssignmentForSameTechnicianReturnsExistingJob() {
        Technician technician = technician(12L, false);
        TechnicianJob existingJob = job(21L, 54L, 12L);
        when(technicianRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(technician));
        when(technicianJobRepository.findByMaintenanceRequestId(54L)).thenReturn(Optional.of(existingJob));

        TechnicianJobResponse response = assignmentTransaction.assign(12L, 54L);

        assertEquals(21L, response.id());
        assertEquals(TechnicianJobStatus.ASSIGNED, response.status());
        verify(technicianJobRepository, never()).saveAndFlush(any(TechnicianJob.class));
        verify(technicianRepository, never()).save(any(Technician.class));
    }

    @Test
    void rejectsAssignmentWhenRequestBelongsToAnotherTechnician() {
        Technician technician = technician(12L, true);
        when(technicianRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(technician));
        when(technicianJobRepository.findByMaintenanceRequestId(54L))
                .thenReturn(Optional.of(job(21L, 54L, 99L)));

        assertThrows(
                JobAssignmentConflictException.class,
                () -> assignmentTransaction.assign(12L, 54L)
        );

        assertTrue(technician.isAvailable());
        verify(technicianJobRepository, never()).saveAndFlush(any(TechnicianJob.class));
        verify(technicianRepository, never()).save(any(Technician.class));
    }

    @Test
    void rejectsUnavailableTechnicianWithoutCreatingJob() {
        Technician technician = technician(12L, false);
        when(technicianRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(technician));
        when(technicianJobRepository.findByMaintenanceRequestId(54L)).thenReturn(Optional.empty());

        assertThrows(
                JobAssignmentConflictException.class,
                () -> assignmentTransaction.assign(12L, 54L)
        );

        assertFalse(technician.isAvailable());
        verify(technicianJobRepository, never()).saveAndFlush(any(TechnicianJob.class));
        verify(technicianRepository, never()).save(any(Technician.class));
    }

    @Test
    void rejectsMissingTechnicianWithoutCreatingJob() {
        when(technicianRepository.findByIdForUpdate(12L)).thenReturn(Optional.empty());

        assertThrows(
                TechnicianNotFoundException.class,
                () -> assignmentTransaction.assign(12L, 54L)
        );

        verify(technicianJobRepository, never()).saveAndFlush(any(TechnicianJob.class));
        verify(technicianRepository, never()).save(any(Technician.class));
    }

    private Technician technician(Long id, boolean available) {
        Technician technician = new Technician();
        technician.setId(id);
        technician.setAvailable(available);
        return technician;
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
