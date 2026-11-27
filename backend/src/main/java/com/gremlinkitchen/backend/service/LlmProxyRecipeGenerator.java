package com.gremlinkitchen.backend.service;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.core.JsonProcessingException;
import tools.jackson.core.JacksonException;

import com.openai.errors.OpenAIServiceException;
import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.errors.ProviderErrorCause;
import com.gremlinkitchen.backend.model.GenerationContext;
import com.gremlinkitchen.backend.model.RawGenerationResult;
import com.gremlinkitchen.backend.model.RawRecipe;

/**
 * Production {@link RecipeGenerator}: queries the configured model through the project's internal LLM proxy
 * (OpenAI-compatible, Spring AI {@link ChatClient}, see research.md). Any technical failure (network,
 * timeout, provider rejection) is translated into a {@link RawGenerationResult.Failure}, never
 * rethrown, per contracts/recipe-generator-interface.md. The prompt and the craving are never logged
 * (FR-012): the craving is data, handled only by {@link RecipePromptBuilder}.
 */
final class LlmProxyRecipeGenerator implements RecipeGenerator {

    private static final Logger LOGGER = LoggerFactory.getLogger(LlmProxyRecipeGenerator.class);

    private final ChatClient chatClient;
    private final GenerationProperties properties;
    private final RecipePromptBuilder promptBuilder;

    LlmProxyRecipeGenerator(ChatClient.Builder chatClientBuilder, GenerationProperties properties) {
        this.chatClient = chatClientBuilder.build();
        this.properties = properties;
        this.promptBuilder = new RecipePromptBuilder(properties);
    }

    @Override
    public RawGenerationResult generate(PantryResponse pantry, GenerationContext context) {
        try {
            GeneratedRecipes generatedRecipes = callModelWithTimeout(pantry, context);
            return generatedRecipes == null
                    ? new RawGenerationResult.Success(null, null)
                    : new RawGenerationResult.Success(generatedRecipes.recipes(), generatedRecipes.unavailableCravingIngredients());
        } catch (TimeoutException timeoutException) {
            return failure(ProviderErrorCause.TIMEOUT, timeoutException);
        } catch (ExecutionException executionException) {
            Throwable cause = executionException.getCause() != null ? executionException.getCause() : executionException;
            if (isUnparsableModelOutput(cause)) {
                LOGGER.warn("Model output could not be parsed as structured recipes: {}", technicalDetailOf(cause));
                return new RawGenerationResult.Success(List.of());
            }
            return failure(classifyCause(cause), cause);
        } catch (InterruptedException interruptedException) {
            Thread.currentThread().interrupt();
            return failure(ProviderErrorCause.UNAVAILABLE, interruptedException);
        }
    }

    /** A parse failure means the model answered badly (retryable), not that the provider is unavailable. */
    private boolean isUnparsableModelOutput(Throwable throwable) {
        for (Throwable current = throwable; current != null; current = current.getCause()) {
            if (current instanceof JsonProcessingException || current instanceof JacksonException) {
                return true;
            }
        }
        return false;
    }

    private GeneratedRecipes callModelWithTimeout(PantryResponse pantry, GenerationContext context)
            throws TimeoutException, ExecutionException, InterruptedException {
        CompletableFuture<GeneratedRecipes> future = CompletableFuture.supplyAsync(() -> requestRecipes(pantry, context));
        return future.get(properties.timeoutSeconds(), TimeUnit.SECONDS);
    }

    private GeneratedRecipes requestRecipes(PantryResponse pantry, GenerationContext context) {
        return chatClient.prompt()
                .system(promptBuilder.systemPrompt())
                .user(promptBuilder.userPrompt(pantry, context))
                .call()
                .entity(GeneratedRecipes.class);
    }

    private RawGenerationResult failure(ProviderErrorCause cause, Throwable throwable) {
        return new RawGenerationResult.Failure(cause, technicalDetailOf(throwable));
    }

    private String technicalDetailOf(Throwable throwable) {
        return throwable.getClass().getSimpleName() + ": " + throwable.getMessage();
    }

    private ProviderErrorCause classifyCause(Throwable cause) {
        if (cause instanceof OpenAIServiceException serviceException) {
            return classifyByStatusCode(serviceException.statusCode());
        }
        return classifyByMessage(cause.getMessage());
    }

    private ProviderErrorCause classifyByStatusCode(int statusCode) {
        return switch (statusCode) {
            case 401 -> ProviderErrorCause.INVALID_KEY;
            case 429 -> ProviderErrorCause.QUOTA_EXCEEDED;
            default -> ProviderErrorCause.UNAVAILABLE;
        };
    }

    private ProviderErrorCause classifyByMessage(String message) {
        String normalizedMessage = message == null ? "" : message.toLowerCase(Locale.ROOT);
        if (containsAny(normalizedMessage, "401", "unauthorized", "invalid api key", "invalid_api_key")) {
            return ProviderErrorCause.INVALID_KEY;
        }
        if (containsAny(normalizedMessage, "429", "quota", "rate limit", "rate_limit")) {
            return ProviderErrorCause.QUOTA_EXCEEDED;
        }
        return ProviderErrorCause.UNAVAILABLE;
    }

    private boolean containsAny(String message, String... markers) {
        for (String marker : markers) {
            if (message.contains(marker)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Intermediate record for Spring AI structured output deserialization (sealed interfaces are unsupported).
     * The model sometimes answers a single name as a bare string instead of an array: accepted for that field only.
     */
    record GeneratedRecipes(
            List<RawRecipe> recipes,
            @JsonFormat(with = JsonFormat.Feature.ACCEPT_SINGLE_VALUE_AS_ARRAY) List<String> unavailableCravingIngredients) {
    }
}
