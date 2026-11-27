package com.gremlinkitchen.backend.service;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;

import com.fasterxml.jackson.annotation.JsonFormat;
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
            if (ProviderFailureClassifier.isUnparsableModelOutput(cause)) {
                LOGGER.warn("Model output could not be parsed as structured recipes: {}",
                        ProviderFailureClassifier.technicalDetailOf(cause));
                return new RawGenerationResult.Success(List.of());
            }
            return failure(ProviderFailureClassifier.classifyCause(cause), cause);
        } catch (InterruptedException interruptedException) {
            Thread.currentThread().interrupt();
            return failure(ProviderErrorCause.UNAVAILABLE, interruptedException);
        }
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
        return new RawGenerationResult.Failure(cause, ProviderFailureClassifier.technicalDetailOf(throwable));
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
