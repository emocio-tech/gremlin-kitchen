package com.gremlinkitchen.backend.service;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatOptions;

import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.errors.ProviderErrorCause;
import com.gremlinkitchen.backend.model.GenerationContext;
import com.gremlinkitchen.backend.model.RawCorrectionResult;
import com.gremlinkitchen.backend.model.RejectedRecipe;
import com.gremlinkitchen.backend.service.LlmProxyRecipeGenerator.GeneratedRecipes;

/**
 * Production {@link RecipeCorrector}: queries a second model through the same LLM proxy as
 * {@link LlmProxyRecipeGenerator}, reusing the {@link ChatClient.Builder} and overriding only the model per call
 * with {@link GenerationProperties#correctorModel()} (research.md R2). Any technical failure, including an
 * unreadable answer, becomes a {@link RawCorrectionResult.Failure}, never an exception, per
 * contracts/recipe-corrector-interface.md. Neither the prompts nor the recipes are logged.
 */
final class LlmProxyRecipeCorrector implements RecipeCorrector {

    private final ChatClient chatClient;
    private final GenerationProperties properties;
    private final RecipePromptBuilder promptBuilder;

    LlmProxyRecipeCorrector(ChatClient.Builder chatClientBuilder, GenerationProperties properties) {
        this.chatClient = chatClientBuilder.build();
        this.properties = properties;
        this.promptBuilder = new RecipePromptBuilder(properties);
    }

    @Override
    public RawCorrectionResult correct(List<RejectedRecipe> rejectedRecipes, PantryResponse pantry, GenerationContext context) {
        try {
            GeneratedRecipes corrected = callModelWithTimeout(rejectedRecipes, pantry, context);
            return new RawCorrectionResult.Success(corrected == null ? null : corrected.recipes());
        } catch (TimeoutException timeoutException) {
            return failure(ProviderErrorCause.TIMEOUT, timeoutException);
        } catch (ExecutionException executionException) {
            Throwable cause = executionException.getCause() != null ? executionException.getCause() : executionException;
            ProviderErrorCause errorCause = ProviderFailureClassifier.isUnparsableModelOutput(cause)
                    ? ProviderErrorCause.UNAVAILABLE
                    : ProviderFailureClassifier.classifyCause(cause);
            return failure(errorCause, cause);
        } catch (InterruptedException interruptedException) {
            Thread.currentThread().interrupt();
            return failure(ProviderErrorCause.UNAVAILABLE, interruptedException);
        }
    }

    private GeneratedRecipes callModelWithTimeout(List<RejectedRecipe> rejectedRecipes, PantryResponse pantry, GenerationContext context)
            throws TimeoutException, ExecutionException, InterruptedException {
        CompletableFuture<GeneratedRecipes> future =
                CompletableFuture.supplyAsync(() -> requestCorrection(rejectedRecipes, pantry, context));
        return future.get(properties.timeoutSeconds(), TimeUnit.SECONDS);
    }

    private GeneratedRecipes requestCorrection(List<RejectedRecipe> rejectedRecipes, PantryResponse pantry, GenerationContext context) {
        return chatClient.prompt()
                .system(promptBuilder.correctorSystemPrompt())
                .user(promptBuilder.correctorUserPrompt(rejectedRecipes, pantry, context))
                .options(OpenAiChatOptions.builder().model(properties.correctorModel()))
                .call()
                .entity(GeneratedRecipes.class);
    }

    private RawCorrectionResult failure(ProviderErrorCause cause, Throwable throwable) {
        return new RawCorrectionResult.Failure(cause, ProviderFailureClassifier.technicalDetailOf(throwable));
    }
}
