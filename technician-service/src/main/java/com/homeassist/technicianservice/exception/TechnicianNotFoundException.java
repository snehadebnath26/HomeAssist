package com.homeassist.technicianservice.exception;

public class TechnicianNotFoundException extends RuntimeException {
    public TechnicianNotFoundException(Long id) {
        super("Technician not found: " + id);
    }
}
