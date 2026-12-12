package com.homeassist.maintenanceservice.exception;

public class TechnicianServiceCommunicationException extends TechnicianServiceException {
    public TechnicianServiceCommunicationException(String message) {
        super(message);
    }

    public TechnicianServiceCommunicationException(String message, Throwable cause) {
        super(message, cause);
    }
}
