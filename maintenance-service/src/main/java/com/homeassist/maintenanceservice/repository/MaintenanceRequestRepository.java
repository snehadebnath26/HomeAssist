package com.homeassist.maintenanceservice.repository;

import com.homeassist.maintenanceservice.entity.MaintenanceRequest;
import com.homeassist.maintenanceservice.entity.MaintenanceStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MaintenanceRequestRepository extends JpaRepository<MaintenanceRequest, Long> {
    List<MaintenanceRequest> findAllByOrderByCreatedAtDesc();

    List<MaintenanceRequest> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<MaintenanceRequest> findByTechnicianIdOrderByCreatedAtDesc(Long technicianId);

    List<MaintenanceRequest> findByStatusOrderByCreatedAtDesc(MaintenanceStatus status);
}
