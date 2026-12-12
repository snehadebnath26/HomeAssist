package com.homeassist.maintenanceservice.exception;

public class MaintenanceRequestNotFoundException extends RuntimeException {
    public MaintenanceRequestNotFoundException(Long id) {
        super("Maintenance request not found: " + id);
    }
}
