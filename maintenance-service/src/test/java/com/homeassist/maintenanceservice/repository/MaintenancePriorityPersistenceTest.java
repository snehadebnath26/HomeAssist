package com.homeassist.maintenanceservice.repository;

import com.homeassist.maintenanceservice.entity.MaintenanceCategory;
import com.homeassist.maintenanceservice.entity.MaintenancePriority;
import com.homeassist.maintenanceservice.entity.MaintenanceRequest;
import com.homeassist.maintenanceservice.entity.MaintenanceStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
class MaintenancePriorityPersistenceTest {
    @Autowired
    private MaintenanceRequestRepository maintenanceRequestRepository;

    @Autowired
    private EntityManager entityManager;

    @ParameterizedTest
    @EnumSource(MaintenancePriority.class)
    void persistsAndReadsBackEveryPriority(MaintenancePriority priority) {
        Instant now = Instant.parse("2026-01-02T03:04:05Z");
        MaintenanceRequest request = new MaintenanceRequest();
        request.setUserId(7L);
        request.setTitle("Priority persistence test");
        request.setDescription("Round-trip persistence test.");
        request.setCategory(MaintenanceCategory.PLUMBING);
        request.setPriority(priority);
        request.setStatus(MaintenanceStatus.PENDING);
        request.setCreatedAt(now);
        request.setUpdatedAt(now);

        MaintenanceRequest saved = maintenanceRequestRepository.saveAndFlush(request);
        Long requestId = saved.getId();
        entityManager.clear();

        MaintenanceRequest loaded = maintenanceRequestRepository.findById(requestId).orElseThrow();
        assertEquals(priority, loaded.getPriority());
    }
}
