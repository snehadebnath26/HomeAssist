package com.homeassist.authservice.dto;

public record ApiErrorResponse(int status, String error, String message) {
}
