package com.gremlinkitchen.backend.generation.spi;

/**
 * Low-level provider failure causes, translated by the orchestration service into the contract's
 * {@code SERVICE_UNAVAILABLE} error (never exposed as-is to the caller).
 */
public enum ProviderErrorCause {
    INVALID_KEY, QUOTA_EXCEEDED, UNAVAILABLE, TIMEOUT
}
