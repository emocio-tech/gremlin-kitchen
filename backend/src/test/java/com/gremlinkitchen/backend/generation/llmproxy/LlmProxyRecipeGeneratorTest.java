package com.gremlinkitchen.backend.generation.llmproxy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;

import com.gremlinkitchen.backend.dto.IngredientResponse;
import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.generation.GenerationProperties;
import com.gremlinkitchen.backend.generation.llmproxy.LlmProxyRecipeGenerator.GeneratedRecipes;
import com.gremlinkitchen.backend.generation.model.RawRecipe;
import com.gremlinkitchen.backend.generation.model.RecipeIngredient;
import com.gremlinkitchen.backend.generation.spi.ProviderErrorCause;
import com.gremlinkitchen.backend.generation.spi.RawGenerationResult;
import com.gremlinkitchen.backend.model.Unit;

@ExtendWith(MockitoExtension.class)
class LlmProxyRecipeGeneratorTest {

    @Mock
    private ChatClient.Builder chatClientBuilder;

    @Mock
    private ChatClient chatClient;

    @Mock
    private ChatClient.ChatClientRequestSpec requestSpec;

    @Mock
    private ChatClient.CallResponseSpec callResponseSpec;

    private LlmProxyRecipeGenerator generator;

    @BeforeEach
    void setUp() {
        when(chatClientBuilder.build()).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callResponseSpec);
    }

    private PantryResponse samplePantry() {
        return new PantryResponse(List.of(new IngredientResponse("tomate", BigDecimal.TEN, Unit.UNIT)));
    }

    @Test
    void returnsSuccessWhenModelRespondsWithStructuredRecipes() {
        generator = new LlmProxyRecipeGenerator(chatClientBuilder, generationPropertiesWithTimeout(60));
        RawRecipe recipe = new RawRecipe(
                "Salade de tomates",
                2,
                10,
                0,
                List.of(new RecipeIngredient("tomate", BigDecimal.TEN, "unit")),
                List.of("Couper les tomates", "Assaisonner"));
        when(callResponseSpec.entity(any(Class.class))).thenReturn(new GeneratedRecipes(List.of(recipe)));

        RawGenerationResult result = generator.generate(samplePantry());

        assertThat(result).isInstanceOf(RawGenerationResult.Success.class);
        assertThat(((RawGenerationResult.Success) result).recipes()).containsExactly(recipe);
    }

    @Test
    void mapsUnauthorizedResponseToInvalidKeyCause() {
        generator = new LlmProxyRecipeGenerator(chatClientBuilder, generationPropertiesWithTimeout(60));
        when(callResponseSpec.entity(any(Class.class)))
                .thenThrow(new RuntimeException("401 Unauthorized: invalid api key"));

        RawGenerationResult result = generator.generate(samplePantry());

        assertThat(result).isInstanceOf(RawGenerationResult.Failure.class);
        RawGenerationResult.Failure failure = (RawGenerationResult.Failure) result;
        assertThat(failure.cause()).isEqualTo(ProviderErrorCause.INVALID_KEY);
    }

    @Test
    void mapsQuotaExceededResponseToQuotaExceededCause() {
        generator = new LlmProxyRecipeGenerator(chatClientBuilder, generationPropertiesWithTimeout(60));
        when(callResponseSpec.entity(any(Class.class)))
                .thenThrow(new RuntimeException("429 Too Many Requests: quota exceeded"));

        RawGenerationResult result = generator.generate(samplePantry());

        assertThat(result).isInstanceOf(RawGenerationResult.Failure.class);
        RawGenerationResult.Failure failure = (RawGenerationResult.Failure) result;
        assertThat(failure.cause()).isEqualTo(ProviderErrorCause.QUOTA_EXCEEDED);
    }

    @Test
    void mapsSlowResponseExceedingConfiguredTimeoutToTimeoutCause() {
        generator = new LlmProxyRecipeGenerator(chatClientBuilder, generationPropertiesWithTimeout(1));
        when(callResponseSpec.entity(any(Class.class))).thenAnswer(invocation -> {
            Thread.sleep(2000);
            return new GeneratedRecipes(List.of());
        });

        RawGenerationResult result = generator.generate(samplePantry());

        assertThat(result).isInstanceOf(RawGenerationResult.Failure.class);
        RawGenerationResult.Failure failure = (RawGenerationResult.Failure) result;
        assertThat(failure.cause()).isEqualTo(ProviderErrorCause.TIMEOUT);
    }

    @Test
    void mapsGenericProviderFailureToUnavailableCause() {
        generator = new LlmProxyRecipeGenerator(chatClientBuilder, generationPropertiesWithTimeout(60));
        when(callResponseSpec.entity(any(Class.class)))
                .thenThrow(new RuntimeException("connection reset by peer"));

        RawGenerationResult result = generator.generate(samplePantry());

        assertThat(result).isInstanceOf(RawGenerationResult.Failure.class);
        RawGenerationResult.Failure failure = (RawGenerationResult.Failure) result;
        assertThat(failure.cause()).isEqualTo(ProviderErrorCause.UNAVAILABLE);
    }

    private GenerationProperties generationPropertiesWithTimeout(int timeoutSeconds) {
        return new GenerationProperties(null, timeoutSeconds, null, null, null, null);
    }
}
