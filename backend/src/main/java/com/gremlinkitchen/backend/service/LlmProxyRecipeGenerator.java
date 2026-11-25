package com.gremlinkitchen.backend.service;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;

import com.fasterxml.jackson.core.JsonProcessingException;
import tools.jackson.core.JacksonException;

import com.openai.errors.OpenAIServiceException;
import com.gremlinkitchen.backend.dto.IngredientResponse;
import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.errors.ProviderErrorCause;
import com.gremlinkitchen.backend.model.RawGenerationResult;
import com.gremlinkitchen.backend.model.RawRecipe;

/**
 * Production {@link RecipeGenerator}: queries the configured model through the project's internal LLM proxy
 * (OpenAI-compatible, Spring AI {@link ChatClient}, see research.md). Any technical failure (network,
 * timeout, provider rejection) is translated into a {@link RawGenerationResult.Failure}, never
 * rethrown, per contracts/recipe-generator-interface.md.
 */
final class LlmProxyRecipeGenerator implements RecipeGenerator {

    private static final String SYSTEM_PROMPT = """
            Tu es un assistant culinaire. Tu réponds uniquement avec une structure JSON conforme au
            schéma demandé : une liste de recettes, chacune avec un titre, un nombre de couverts, un
            temps de préparation et de cuisson en minutes, une liste d'ingrédients (nom, quantité,
            unité) et une liste d'étapes de préparation. N'ajoute aucun texte hors de cette structure :
            pas de phrase d'introduction ou de conclusion, pas de bloc de code markdown (pas de
            ```json ni de backticks), uniquement le JSON brut.

            Pour le champ "unit" de chaque ingrédient, tu dois utiliser EXCLUSIVEMENT l'une des
            valeurs suivantes, telles quelles (en anglais, sans accord ni variante) : g, kg, ml, l,
            tsp, tbsp, unit. Toute autre valeur rend la recette invalide. Convertis les unités
            courantes vers ces valeurs, par exemple :
            - une pincée, un peu de, au goût -> g (estime une petite quantité, ex. 1 g)
            - une cuillère à soupe / cuillères à soupe -> tbsp
            - une cuillère à café / cuillères à café -> tsp
            - une/des pièce(s), unité(s), gousse(s), feuille(s), branche(s), tranche(s) -> unit
            - un litre / des litres / L -> l
            - un centilitre / des centilitres / cl -> ml (convertis la quantité : 1 cl = 10 ml)
            """;

    private static final Logger LOGGER = LoggerFactory.getLogger(LlmProxyRecipeGenerator.class);

    private final ChatClient chatClient;
    private final GenerationProperties properties;

    LlmProxyRecipeGenerator(ChatClient.Builder chatClientBuilder, GenerationProperties properties) {
        this.chatClient = chatClientBuilder.build();
        this.properties = properties;
    }

    @Override
    public RawGenerationResult generate(PantryResponse pantry) {
        try {
            GeneratedRecipes generatedRecipes = callModelWithTimeout(pantry);
            return new RawGenerationResult.Success(generatedRecipes == null ? null : generatedRecipes.recipes());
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

    private GeneratedRecipes callModelWithTimeout(PantryResponse pantry)
            throws TimeoutException, ExecutionException, InterruptedException {
        CompletableFuture<GeneratedRecipes> future = CompletableFuture.supplyAsync(() -> requestRecipes(pantry));
        return future.get(properties.timeoutSeconds(), TimeUnit.SECONDS);
    }

    private GeneratedRecipes requestRecipes(PantryResponse pantry) {
        return chatClient.prompt()
                .system(SYSTEM_PROMPT)
                .user(buildUserPrompt(pantry))
                .call()
                .entity(GeneratedRecipes.class);
    }

    private String buildUserPrompt(PantryResponse pantry) {
        String ingredientsDescription = pantry.ingredients().stream()
                .map(this::describeIngredient)
                .collect(Collectors.joining(", "));
        return "Propose %d recettes candidates différentes, réalisables avec tout ou partie des ingrédients suivants : %s"
                .formatted(properties.candidateRecipesRequested(), ingredientsDescription);
    }

    private String describeIngredient(IngredientResponse ingredient) {
        return "%s: %s %s".formatted(ingredient.name(), ingredient.quantity(), ingredient.unit());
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

    /** Intermediate record for Spring AI structured output deserialization (sealed interfaces are unsupported). */
    record GeneratedRecipes(List<RawRecipe> recipes) {
    }
}
