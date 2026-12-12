package com.homeassist.technicianservice.service;

import com.homeassist.technicianservice.dto.TechnicianJobResponse;
import com.homeassist.technicianservice.entity.Technician;
import com.homeassist.technicianservice.entity.TechnicianJob;
import com.homeassist.technicianservice.entity.TechnicianJobStatus;
import com.homeassist.technicianservice.exception.JobAssignmentConflictException;
import com.homeassist.technicianservice.exception.TechnicianJobNotFoundException;
import com.homeassist.technicianservice.exception.TechnicianNotFoundException;
import com.homeassist.technicianservice.repository.TechnicianJobRepository;
import com.homeassist.technicianservice.repository.TechnicianRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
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
class TechnicianJobLifecycleServiceTest {
    private static final Long TECHNICIAN_ID = 12L;
    private static final Long REQUEST_ID = 54L;
    private static final Long JOB_ID = 21L;

    @Mock
    private TechnicianRepository technicianRepository;

    @Mock
    private TechnicianJobRepository technicianJobRepository;

    @InjectMocks
    private TechnicianJobLifecycleService lifecycleService;

    @Test
    void acceptsAssignedJob() {
        Technician technician = technician(false);
        TechnicianJob job = job(TechnicianJobStatus.ASSIGNED);
        givenExistingJob(technician, job);
        when(technicianJobRepository.saveAndFlush(job)).thenReturn(job);

        TechnicianJobResponse response = lifecycleService.accept(TECHNICIAN_ID, REQUEST_ID);

        assertEquals(TechnicianJobStatus.ACCEPTED, response.status());
        assertEquals(TechnicianJobStatus.ACCEPTED, job.getStatus());
        verify(technicianJobRepository).saveAndFlush(job);
        verify(technicianRepository, never()).save(any(Technician.class));
    }

    @Test
    void startsAcceptedJob() {
        Technician technician = technician(false);
        TechnicianJob job = job(TechnicianJobStatus.ACCEPTED);
        givenExistingJob(technician, job);
        when(technicianJobRepository.saveAndFlush(job)).thenReturn(job);

        TechnicianJobResponse response = lifecycleService.start(TECHNICIAN_ID, REQUEST_ID);

        assertEquals(TechnicianJobStatus.IN_PROGRESS, response.status());
        assertEquals(TechnicianJobStatus.IN_PROGRESS, job.getStatus());
        verify(technicianJobRepository).saveAndFlush(job);
        verify(technicianRepository, never()).save(any(Technician.class));
    }

    @Test
    void completesInProgressJobAndRestoresAvailability() {
        Technician technician = technician(false);
        TechnicianJob job = job(TechnicianJobStatus.IN_PROGRESS);
        givenExistingJob(technician, job);
        when(technicianJobRepository.saveAndFlush(job)).thenReturn(job);
        when(technicianJobRepository.existsByTechnicianIdAndStatusInAndIdNot(
                TECHNICIAN_ID,
                activeStatuses(),
                JOB_ID
        )).thenReturn(false);

        TechnicianJobResponse response = lifecycleService.complete(TECHNICIAN_ID, REQUEST_ID);

        assertEquals(TechnicianJobStatus.COMPLETED, response.status());
        assertEquals(TechnicianJobStatus.COMPLETED, job.getStatus());
        assertTrue(technician.isAvailable());
        verify(technicianRepository).save(technician);
    }

    @Test
    void completionKeepsTechnicianUnavailableWhenAnotherActiveJobExists() {
        Technician technician = technician(true);
        TechnicianJob job = job(TechnicianJobStatus.IN_PROGRESS);
        givenExistingJob(technician, job);
        when(technicianJobRepository.saveAndFlush(job)).thenReturn(job);
        when(technicianJobRepository.existsByTechnicianIdAndStatusInAndIdNot(
                TECHNICIAN_ID,
                activeStatuses(),
                JOB_ID
        )).thenReturn(true);

        lifecycleService.complete(TECHNICIAN_ID, REQUEST_ID);

        assertFalse(technician.isAvailable());
        verify(technicianRepository).save(technician);
    }

    @Test
    void repeatingCurrentTransitionReturnsExistingJobWithoutSaving() {
        Technician technician = technician(false);
        TechnicianJob job = job(TechnicianJobStatus.ACCEPTED);
        givenExistingJob(technician, job);

        TechnicianJobResponse response = lifecycleService.accept(TECHNICIAN_ID, REQUEST_ID);

        assertEquals(TechnicianJobStatus.ACCEPTED, response.status());
        verify(technicianJobRepository, never()).saveAndFlush(any(TechnicianJob.class));
        verify(technicianRepository, never()).save(any(Technician.class));
    }

    @Test
    void rejectsSkippedTransitionWithoutChangingPersistentState() {
        Technician technician = technician(false);
        TechnicianJob job = job(TechnicianJobStatus.ASSIGNED);
        givenExistingJob(technician, job);

        assertThrows(
                JobAssignmentConflictException.class,
                () -> lifecycleService.start(TECHNICIAN_ID, REQUEST_ID)
        );

        assertEquals(TechnicianJobStatus.ASSIGNED, job.getStatus());
        assertFalse(technician.isAvailable());
        verify(technicianJobRepository, never()).saveAndFlush(any(TechnicianJob.class));
        verify(technicianRepository, never()).save(any(Technician.class));
    }

    @Test
    void rejectsBackwardTransitionWithoutChangingPersistentState() {
        Technician technician = technician(false);
        TechnicianJob job = job(TechnicianJobStatus.IN_PROGRESS);
        givenExistingJob(technician, job);

        assertThrows(
                JobAssignmentConflictException.class,
                () -> lifecycleService.accept(TECHNICIAN_ID, REQUEST_ID)
        );

        assertEquals(TechnicianJobStatus.IN_PROGRESS, job.getStatus());
        assertFalse(technician.isAvailable());
        verify(technicianJobRepository, never()).saveAndFlush(any(TechnicianJob.class));
        verify(technicianRepository, never()).save(any(Technician.class));
    }

    @Test
    void rejectsNonexistentTechnician() {
        when(technicianRepository.findByIdForUpdate(TECHNICIAN_ID)).thenReturn(Optional.empty());

        assertThrows(
                TechnicianNotFoundException.class,
                () -> lifecycleService.accept(TECHNICIAN_ID, REQUEST_ID)
        );

        verify(technicianJobRepository, never()).findByMaintenanceRequestIdForUpdate(REQUEST_ID);
    }

    @Test
    void rejectsNonexistentJob() {
        when(technicianRepository.findByIdForUpdate(TECHNICIAN_ID))
                .thenReturn(Optional.of(technician(false)));
        when(technicianJobRepository.findByMaintenanceRequestIdForUpdate(REQUEST_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                TechnicianJobNotFoundException.class,
                () -> lifecycleService.accept(TECHNICIAN_ID, REQUEST_ID)
        );

        verify(technicianJobRepository, never()).saveAndFlush(any(TechnicianJob.class));
    }

    @Test
    void rejectsJobAssignedToAnotherTechnician() {
        Technician technician = technician(false);
        TechnicianJob job = job(TechnicianJobStatus.ASSIGNED);
        job.setTechnicianId(99L);
        givenExistingJob(technician, job);

        assertThrows(
                JobAssignmentConflictException.class,
                () -> lifecycleService.accept(TECHNICIAN_ID, REQUEST_ID)
        );

        verify(technicianJobRepository, never()).saveAndFlush(any(TechnicianJob.class));
        verify(technicianRepository, never()).save(any(Technician.class));
    }

    @Test
    void rejectsCompletionBeforeJobIsInProgress() {
        Technician technician = technician(false);
        TechnicianJob job = job(TechnicianJobStatus.ACCEPTED);
        givenExistingJob(technician, job);

        assertThrows(
                JobAssignmentConflictException.class,
                () -> lifecycleService.complete(TECHNICIAN_ID, REQUEST_ID)
        );

        assertEquals(TechnicianJobStatus.ACCEPTED, job.getStatus());
        assertFalse(technician.isAvailable());
        verify(technicianJobRepository, never()).saveAndFlush(any(TechnicianJob.class));
        verify(technicianRepository, never()).save(any(Technician.class));
    }

    private void givenExistingJob(Technician technician, TechnicianJob job) {
        when(technicianRepository.findByIdForUpdate(TECHNICIAN_ID))
                .thenReturn(Optional.of(technician));
        when(technicianJobRepository.findByMaintenanceRequestIdForUpdate(REQUEST_ID))
                .thenReturn(Optional.of(job));
    }

    private Technician technician(boolean available) {
        Technician technician = new Technician();
        technician.setId(TECHNICIAN_ID);
        technician.setAvailable(available);
        return technician;
    }

    private TechnicianJob job(TechnicianJobStatus status) {
        TechnicianJob job = new TechnicianJob();
        job.setId(JOB_ID);
        job.setTechnicianId(TECHNICIAN_ID);
        job.setMaintenanceRequestId(REQUEST_ID);
        job.setStatus(status);
        return job;
    }

    private List<TechnicianJobStatus> activeStatuses() {
        return List.of(
                TechnicianJobStatus.ASSIGNED,
                TechnicianJobStatus.ACCEPTED,
                TechnicianJobStatus.IN_PROGRESS
        );
    }
}
