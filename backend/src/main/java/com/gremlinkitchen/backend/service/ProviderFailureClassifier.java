package com.gremlinkitchen.backend.service;

import java.util.Locale;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.gremlinkitchen.backend.errors.ProviderErrorCause;
import com.openai.errors.OpenAIServiceException;

import tools.jackson.core.JacksonException;

/**
 * Translates a technical failure of a call to the LLM proxy into a {@link ProviderErrorCause}; shared by
 * every implementation that queries the proxy ({@link LlmProxyRecipeGenerator},
 * {@link LlmProxyRecipeCorrector}).
 */
final class ProviderFailureClassifier {

    private ProviderFailureClassifier() {
    }

    /** A parse failure means the model answered badly (retryable), not that the provider is unavailable. */
    static boolean isUnparsableModelOutput(Throwable throwable) {
        for (Throwable current = throwable; current != null; current = current.getCause()) {
            if (current instanceof JsonProcessingException || current instanceof JacksonException) {
                return true;
            }
        }
        return false;
    }

    static String technicalDetailOf(Throwable throwable) {
        return throwable.getClass().getSimpleName() + ": " + throwable.getMessage();
    }

    static ProviderErrorCause classifyCause(Throwable cause) {
        if (cause instanceof OpenAIServiceException serviceException) {
            return classifyByStatusCode(serviceException.statusCode());
        }
        return classifyByMessage(cause.getMessage());
    }

    private static ProviderErrorCause classifyByStatusCode(int statusCode) {
        return switch (statusCode) {
            case 401 -> ProviderErrorCause.INVALID_KEY;
            case 429 -> ProviderErrorCause.QUOTA_EXCEEDED;
            default -> ProviderErrorCause.UNAVAILABLE;
        };
    }

    private static ProviderErrorCause classifyByMessage(String message) {
        String normalizedMessage = message == null ? "" : message.toLowerCase(Locale.ROOT);
        if (containsAny(normalizedMessage, "401", "unauthorized", "invalid api key", "invalid_api_key")) {
            return ProviderErrorCause.INVALID_KEY;
        }
        if (containsAny(normalizedMessage, "429", "quota", "rate limit", "rate_limit")) {
            return ProviderErrorCause.QUOTA_EXCEEDED;
        }
        return ProviderErrorCause.UNAVAILABLE;
    }

    private static boolean containsAny(String message, String... markers) {
        for (String marker : markers) {
            if (message.contains(marker)) {
                return true;
            }
        }
        return false;
    }
}
