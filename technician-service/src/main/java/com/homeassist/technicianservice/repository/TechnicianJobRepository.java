package com.homeassist.technicianservice.repository;

import com.homeassist.technicianservice.entity.TechnicianJob;
import com.homeassist.technicianservice.entity.TechnicianJobStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;

public interface TechnicianJobRepository extends JpaRepository<TechnicianJob, Long> {
    Optional<TechnicianJob> findByMaintenanceRequestId(Long maintenanceRequestId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select j from TechnicianJob j where j.maintenanceRequestId = :maintenanceRequestId")
    Optional<TechnicianJob> findByMaintenanceRequestIdForUpdate(
            @Param("maintenanceRequestId") Long maintenanceRequestId
    );

    Optional<TechnicianJob> findByTechnicianIdAndMaintenanceRequestId(
            Long technicianId,
            Long maintenanceRequestId
    );

    boolean existsByTechnicianIdAndStatusIn(Long technicianId, Collection<TechnicianJobStatus> statuses);

    boolean existsByTechnicianIdAndStatusInAndIdNot(
            Long technicianId,
            Collection<TechnicianJobStatus> statuses,
            Long id
    );
}
