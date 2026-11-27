package com.gremlinkitchen.mcpserver.dto;

/** Error body of the back end ({@code ApiError} schema). */
public record ApiError(String code, String message) {
}
