package com.homeassist.maintenanceservice.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(MaintenanceRequestNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(MaintenanceRequestNotFoundException exception) {
        return build(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(ResidentNotFoundException.class)
    public ResponseEntity<ApiError> handleResidentNotFound(ResidentNotFoundException exception) {
        return build(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(UserServiceUnavailableException.class)
    public ResponseEntity<ApiError> handleUserServiceUnavailable(
            UserServiceUnavailableException exception
    ) {
        return build(HttpStatus.SERVICE_UNAVAILABLE, exception.getMessage());
    }

    @ExceptionHandler(UserServiceCommunicationException.class)
    public ResponseEntity<ApiError> handleUserServiceCommunication(
            UserServiceCommunicationException exception
    ) {
        return build(HttpStatus.BAD_GATEWAY, exception.getMessage());
    }

    @ExceptionHandler(MaintenanceStatusConflictException.class)
    public ResponseEntity<ApiError> handleMaintenanceStatusConflict(
            MaintenanceStatusConflictException exception
    ) {
        return build(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(TechnicianServiceUnavailableException.class)
    public ResponseEntity<ApiError> handleTechnicianServiceUnavailable(
            TechnicianServiceUnavailableException exception
    ) {
        return build(HttpStatus.SERVICE_UNAVAILABLE, exception.getMessage());
    }

    @ExceptionHandler(TechnicianAssignmentNotFoundException.class)
    public ResponseEntity<ApiError> handleTechnicianJobNotFound(
            TechnicianAssignmentNotFoundException exception
    ) {
        return build(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler({
            TechnicianAssignmentConflictException.class,
            TechnicianCandidateUnavailableException.class,
            OptimisticLockingFailureException.class
    })
    public ResponseEntity<ApiError> handleTechnicianTransitionConflict(Exception exception) {
        return build(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(TechnicianServiceException.class)
    public ResponseEntity<ApiError> handleTechnicianServiceCommunication(
            TechnicianServiceException exception
    ) {
        return build(HttpStatus.BAD_GATEWAY, exception.getMessage());
    }

    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<ApiError> handleInvalidRequest(Exception exception) {
        String message = exception instanceof MethodArgumentNotValidException validationException
                ? validationException.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .orElse("Invalid request")
                : "Invalid request";
        return build(HttpStatus.BAD_REQUEST, message);
    }

    private ResponseEntity<ApiError> build(HttpStatus status, String message) {
        ApiError error = new ApiError(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                message
        );
        return ResponseEntity.status(status).body(error);
    }
}
