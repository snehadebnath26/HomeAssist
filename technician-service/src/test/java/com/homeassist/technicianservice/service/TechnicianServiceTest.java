package com.homeassist.technicianservice.service;

import com.homeassist.technicianservice.dto.TechnicianRequest;
import com.homeassist.technicianservice.dto.TechnicianResponse;
import com.homeassist.technicianservice.entity.Technician;
import com.homeassist.technicianservice.entity.TechnicianJobStatus;
import com.homeassist.technicianservice.entity.TechnicianSkill;
import com.homeassist.technicianservice.exception.EmailAlreadyRegisteredException;
import com.homeassist.technicianservice.exception.JobAssignmentConflictException;
import com.homeassist.technicianservice.repository.TechnicianJobRepository;
import com.homeassist.technicianservice.repository.TechnicianRepository;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TechnicianServiceTest {
    @Mock
    private TechnicianRepository technicianRepository;

    @Mock
    private TechnicianJobRepository technicianJobRepository;

    @InjectMocks
    private TechnicianService technicianService;

    @Test
    void registerSavesAvailableTechnician() {
        TechnicianRequest request = request("plumber@example.com");
        when(technicianRepository.existsByEmailIgnoreCase(request.getEmail())).thenReturn(false);
        when(technicianRepository.save(any(Technician.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TechnicianResponse result = technicianService.register(request);

        assertEquals("plumber@example.com", result.email());
        assertTrue(result.available());
        assertEquals(java.util.EnumSet.allOf(TechnicianSkill.class), result.skills());
        verify(technicianRepository).save(any(Technician.class));
    }

    @ParameterizedTest
    @EnumSource(TechnicianSkill.class)
    void findsAvailableTechniciansForEverySupportedSkill(TechnicianSkill skill) {
        Technician technician = new Technician();
        technician.setId(8L);
        technician.setAvailable(true);
        technician.setSkills(Set.of(skill));
        when(technicianRepository.findDistinctBySkillsContainingAndAvailableTrue(skill))
                .thenReturn(java.util.List.of(technician));

        TechnicianResponse result = technicianService.findBySkill(skill, true).get(0);

        assertTrue(result.available());
        assertEquals(Set.of(skill), result.skills());
        verify(technicianRepository).findDistinctBySkillsContainingAndAvailableTrue(skill);
    }

    @Test
    void registerRejectsDuplicateEmail() {
        TechnicianRequest request = request("plumber@example.com");
        when(technicianRepository.existsByEmailIgnoreCase(request.getEmail())).thenReturn(true);

        assertThrows(EmailAlreadyRegisteredException.class, () -> technicianService.register(request));
    }

    @Test
    void cannotMarkTechnicianAvailableWhileAnActiveJobExists() {
        Technician technician = new Technician();
        technician.setId(8L);
        technician.setAvailable(false);
        when(technicianRepository.findByIdForUpdate(8L)).thenReturn(java.util.Optional.of(technician));
        when(technicianJobRepository.existsByTechnicianIdAndStatusIn(
                8L,
                java.util.List.of(
                        TechnicianJobStatus.ASSIGNED,
                        TechnicianJobStatus.ACCEPTED,
                        TechnicianJobStatus.IN_PROGRESS
                )
        )).thenReturn(true);

        assertThrows(
                JobAssignmentConflictException.class,
                () -> technicianService.updateAvailability(8L, true)
        );

        assertFalse(technician.isAvailable());
        verify(technicianRepository, never()).save(any(Technician.class));
    }

    private TechnicianRequest request(String email) {
        TechnicianRequest request = new TechnicianRequest();
        request.setName("Test Technician");
        request.setEmail(email);
        request.setPhone("5551234567");
        request.setSkills(Set.of(TechnicianSkill.PLUMBING));
        request.setExperience(3);
        request.setAddress("10 Main Street");
        return request;
    }
}
