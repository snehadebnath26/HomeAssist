package com.homeassist.technicianservice.exception;

public class TechnicianJobNotFoundException extends RuntimeException {
    public TechnicianJobNotFoundException(Long technicianId, Long maintenanceRequestId) {
        super("No job found for technician " + technicianId
                + " and maintenance request " + maintenanceRequestId);
    }
}
