package com.gremlinkitchen.backend.dto;

/**
 * Body of any error response conforming to the API contract ({@code ApiError} schema).
 */
public record ApiErrorResponse(String code, String message) {
}
