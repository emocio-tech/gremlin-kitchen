package com.gremlinkitchen.backend.generation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Detects, at startup, whether a usable provider access key is configured (FR-009): the orchestration
 * service relies on this to fail fast as "service unavailable" without any network call when no key
 * is set, instead of letting a provider request fail later. The key value itself is never logged.
 */
@Component
public class ProviderKeyValidator {

    private static final String UNSET_PLACEHOLDER = "unset";
    private static final Logger LOGGER = LoggerFactory.getLogger(ProviderKeyValidator.class);

    private final boolean keyAvailable;

    public ProviderKeyValidator(@Value("${spring.ai.openai.api-key:unset}") String apiKey) {
        this.keyAvailable = isUsableKey(apiKey);
        if (!keyAvailable) {
            LOGGER.warn("No usable LLM provider API key is configured; recipe generation will report "
                    + "service unavailable until spring.ai.openai.api-key is set.");
        }
    }

    public boolean isKeyAvailable() {
        return keyAvailable;
    }

    private static boolean isUsableKey(String apiKey) {
        return apiKey != null && !apiKey.isBlank() && !UNSET_PLACEHOLDER.equals(apiKey);
    }
}
