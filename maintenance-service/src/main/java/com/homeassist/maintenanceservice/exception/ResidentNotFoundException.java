package com.homeassist.maintenanceservice.exception;

public class ResidentNotFoundException extends RuntimeException {
    public ResidentNotFoundException(Long residentId) {
        super("Resident does not exist: " + residentId);
    }
}
