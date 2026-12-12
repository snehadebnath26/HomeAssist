package com.homeassist.maintenanceservice.exception;

public class MaintenanceStatusConflictException extends RuntimeException {
    public MaintenanceStatusConflictException(String message) {
        super(message);
    }
}
