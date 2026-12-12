package com.homeassist.technicianservice.repository;

import com.homeassist.technicianservice.entity.Technician;
import com.homeassist.technicianservice.entity.TechnicianSkill;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TechnicianRepository extends JpaRepository<Technician, Long> {
    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Technician t where t.id = :id")
    Optional<Technician> findByIdForUpdate(@Param("id") Long id);

    List<Technician> findByAvailableTrue();

    List<Technician> findDistinctBySkillsContaining(TechnicianSkill skill);

    List<Technician> findDistinctBySkillsContainingAndAvailableTrue(TechnicianSkill skill);
}
