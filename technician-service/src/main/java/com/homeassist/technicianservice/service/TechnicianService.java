package com.homeassist.technicianservice.service;

import com.homeassist.technicianservice.dto.TechnicianRequest;
import com.homeassist.technicianservice.dto.TechnicianResponse;
import com.homeassist.technicianservice.entity.Technician;
import com.homeassist.technicianservice.entity.TechnicianJobStatus;
import com.homeassist.technicianservice.entity.TechnicianSkill;
import com.homeassist.technicianservice.exception.EmailAlreadyRegisteredException;
import com.homeassist.technicianservice.exception.JobAssignmentConflictException;
import com.homeassist.technicianservice.exception.TechnicianNotFoundException;
import com.homeassist.technicianservice.repository.TechnicianJobRepository;
import com.homeassist.technicianservice.repository.TechnicianRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class TechnicianService {
    private final TechnicianRepository technicianRepository;
    private final TechnicianJobRepository technicianJobRepository;

    @Transactional
    public TechnicianResponse register(TechnicianRequest request) {
        if (technicianRepository.existsByEmailIgnoreCase(request.getEmail())) {
            throw new EmailAlreadyRegisteredException(request.getEmail());
        }

        Technician technician = new Technician();
        applyProfile(technician, request);
        technician.setSkills(EnumSet.allOf(TechnicianSkill.class));
        technician.setAvailable(true);
        return toResponse(technicianRepository.save(technician));
    }

    @Transactional(readOnly = true)
    public List<TechnicianResponse> getAll() {
        return technicianRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public TechnicianResponse getById(Long id) {
        return toResponse(findById(id));
    }

    @Transactional
    public TechnicianResponse update(Long id, TechnicianRequest request) {
        Technician technician = findById(id);
        if (technicianRepository.existsByEmailIgnoreCaseAndIdNot(request.getEmail(), id)) {
            throw new EmailAlreadyRegisteredException(request.getEmail());
        }

        applyProfile(technician, request);
        return toResponse(technicianRepository.save(technician));
    }

    @Transactional
    public void delete(Long id) {
        technicianRepository.delete(findById(id));
    }

    @Transactional
    public TechnicianResponse updateSkills(Long id, Set<TechnicianSkill> skills) {
        Technician technician = findById(id);
        technician.setSkills(new HashSet<>(skills));
        return toResponse(technicianRepository.save(technician));
    }

    @Transactional
    public TechnicianResponse updateAvailability(Long id, boolean available) {
        Technician technician = technicianRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new TechnicianNotFoundException(id));
        if (available && technicianJobRepository.existsByTechnicianIdAndStatusIn(
                id,
                List.of(
                        TechnicianJobStatus.ASSIGNED,
                        TechnicianJobStatus.ACCEPTED,
                        TechnicianJobStatus.IN_PROGRESS
                )
        )) {
            throw new JobAssignmentConflictException(
                    "Technician " + id + " has an active job and cannot be marked available"
            );
        }
        technician.setAvailable(available);
        return toResponse(technicianRepository.save(technician));
    }

    @Transactional(readOnly = true)
    public List<TechnicianResponse> getAvailable() {
        return technicianRepository.findByAvailableTrue().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<TechnicianResponse> findBySkill(TechnicianSkill skill, boolean availableOnly) {
        List<Technician> technicians = availableOnly
                ? technicianRepository.findDistinctBySkillsContainingAndAvailableTrue(skill)
                : technicianRepository.findDistinctBySkillsContaining(skill);
        return technicians.stream().map(this::toResponse).toList();
    }

    private Technician findById(Long id) {
        return technicianRepository.findById(id)
                .orElseThrow(() -> new TechnicianNotFoundException(id));
    }

    private void applyProfile(Technician technician, TechnicianRequest request) {
        technician.setName(request.getName().trim());
        technician.setEmail(request.getEmail().trim());
        technician.setPhone(request.getPhone().trim());
        technician.setSkills(new HashSet<>(request.getSkills()));
        technician.setExperience(request.getExperience());
        technician.setAddress(request.getAddress());
    }

    private TechnicianResponse toResponse(Technician technician) {
        return new TechnicianResponse(
                technician.getId(),
                technician.getName(),
                technician.getEmail(),
                technician.getPhone(),
                Set.copyOf(technician.getSkills()),
                technician.isAvailable(),
                technician.getExperience(),
                technician.getAddress()
        );
    }
}
