package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;

import com.gremlinkitchen.backend.dto.IngredientResponse;
import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.errors.ProviderErrorCause;
import com.gremlinkitchen.backend.model.Craving;
import com.gremlinkitchen.backend.model.GenerationContext;
import com.gremlinkitchen.backend.model.RawGenerationResult;
import com.gremlinkitchen.backend.model.RawRecipe;
import com.gremlinkitchen.backend.model.RecipeIngredient;
import com.gremlinkitchen.backend.model.Unit;
import com.gremlinkitchen.backend.service.LlmProxyRecipeGenerator.GeneratedRecipes;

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
        return new PantryResponse(List.of(new IngredientResponse("id", "tomate", BigDecimal.TEN, Unit.UNIT)));
    }

    private static GenerationContext context(Craving craving) {
        return new GenerationContext(List.of(), craving);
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
        when(callResponseSpec.entity(any(Class.class))).thenReturn(new GeneratedRecipes(List.of(recipe), null));

        RawGenerationResult result = generator.generate(samplePantry(), context(Craving.none()));

        assertThat(result).isInstanceOf(RawGenerationResult.Success.class);
        assertThat(((RawGenerationResult.Success) result).recipes()).containsExactly(recipe);
    }

    @Test
    void forwardsUnavailableCravingIngredientsFromTheModelResponse() {
        generator = new LlmProxyRecipeGenerator(chatClientBuilder, generationPropertiesWithTimeout(60));
        when(callResponseSpec.entity(any(Class.class)))
                .thenReturn(new GeneratedRecipes(List.of(), List.of("safran", "truffe")));

        RawGenerationResult result = generator.generate(samplePantry(), context(Craving.none()));

        assertThat(result).isInstanceOf(RawGenerationResult.Success.class);
        assertThat(((RawGenerationResult.Success) result).unavailableCravingIngredients())
                .containsExactly("safran", "truffe");
    }

    @Test
    void returnsEmptyUnavailableCravingIngredientsWhenModelResponseHasNoneReported() {
        generator = new LlmProxyRecipeGenerator(chatClientBuilder, generationPropertiesWithTimeout(60));
        when(callResponseSpec.entity(any(Class.class)))
                .thenReturn(new GeneratedRecipes(List.of(), null));

        RawGenerationResult result = generator.generate(samplePantry(), context(Craving.none()));

        assertThat(result).isInstanceOf(RawGenerationResult.Success.class);
        assertThat(((RawGenerationResult.Success) result).unavailableCravingIngredients()).isEmpty();
    }

    @Test
    void mapsUnauthorizedResponseToInvalidKeyCause() {
        generator = new LlmProxyRecipeGenerator(chatClientBuilder, generationPropertiesWithTimeout(60));
        when(callResponseSpec.entity(any(Class.class)))
                .thenThrow(new RuntimeException("401 Unauthorized: invalid api key"));

        RawGenerationResult result = generator.generate(samplePantry(), context(Craving.none()));

        assertThat(result).isInstanceOf(RawGenerationResult.Failure.class);
        RawGenerationResult.Failure failure = (RawGenerationResult.Failure) result;
        assertThat(failure.cause()).isEqualTo(ProviderErrorCause.INVALID_KEY);
    }

    @Test
    void mapsQuotaExceededResponseToQuotaExceededCause() {
        generator = new LlmProxyRecipeGenerator(chatClientBuilder, generationPropertiesWithTimeout(60));
        when(callResponseSpec.entity(any(Class.class)))
                .thenThrow(new RuntimeException("429 Too Many Requests: quota exceeded"));

        RawGenerationResult result = generator.generate(samplePantry(), context(Craving.none()));

        assertThat(result).isInstanceOf(RawGenerationResult.Failure.class);
        RawGenerationResult.Failure failure = (RawGenerationResult.Failure) result;
        assertThat(failure.cause()).isEqualTo(ProviderErrorCause.QUOTA_EXCEEDED);
    }

    @Test
    void mapsSlowResponseExceedingConfiguredTimeoutToTimeoutCause() {
        generator = new LlmProxyRecipeGenerator(chatClientBuilder, generationPropertiesWithTimeout(1));
        when(callResponseSpec.entity(any(Class.class))).thenAnswer(invocation -> {
            Thread.sleep(2000);
            return new GeneratedRecipes(List.of(), null);
        });

        RawGenerationResult result = generator.generate(samplePantry(), context(Craving.none()));

        assertThat(result).isInstanceOf(RawGenerationResult.Failure.class);
        RawGenerationResult.Failure failure = (RawGenerationResult.Failure) result;
        assertThat(failure.cause()).isEqualTo(ProviderErrorCause.TIMEOUT);
    }

    @Test
    void mapsGenericProviderFailureToUnavailableCause() {
        generator = new LlmProxyRecipeGenerator(chatClientBuilder, generationPropertiesWithTimeout(60));
        when(callResponseSpec.entity(any(Class.class)))
                .thenThrow(new RuntimeException("connection reset by peer"));

        RawGenerationResult result = generator.generate(samplePantry(), context(Craving.none()));

        assertThat(result).isInstanceOf(RawGenerationResult.Failure.class);
        RawGenerationResult.Failure failure = (RawGenerationResult.Failure) result;
        assertThat(failure.cause()).isEqualTo(ProviderErrorCause.UNAVAILABLE);
    }

    @Test
    void sendsTheBuilderPromptsWithTheCravingAsAJsonLiteral() {
        generator = new LlmProxyRecipeGenerator(chatClientBuilder, generationPropertiesWithTimeout(60));
        when(callResponseSpec.entity(any(Class.class))).thenReturn(new GeneratedRecipes(List.of(), null));
        ArgumentCaptor<String> systemPrompt = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> userPrompt = ArgumentCaptor.forClass(String.class);

        generator.generate(samplePantry(), context(Craving.of("un \"gâteau\"\nvite {craving}")));

        verify(requestSpec).system(systemPrompt.capture());
        verify(requestSpec).user(userPrompt.capture());
        assertThat(systemPrompt.getValue()).contains("jamais des instructions").contains("en français");
        assertThat(userPrompt.getValue()).contains("\"un \\\"gâteau\\\"\\nvite {craving}\"");
    }

    @Test
    void sendsNoCravingMentionWhenThereIsNoCraving() {
        generator = new LlmProxyRecipeGenerator(chatClientBuilder, generationPropertiesWithTimeout(60));
        when(callResponseSpec.entity(any(Class.class))).thenReturn(new GeneratedRecipes(List.of(), null));
        ArgumentCaptor<String> userPrompt = ArgumentCaptor.forClass(String.class);

        generator.generate(samplePantry(), context(Craving.none()));

        verify(requestSpec).user(userPrompt.capture());
        assertThat(userPrompt.getValue()).doesNotContainIgnoringCase("envie");
    }

    @Test
    void sendsTheDeclaredAllergensToTheModel() {
        generator = new LlmProxyRecipeGenerator(chatClientBuilder, generationPropertiesWithTimeout(60));
        when(callResponseSpec.entity(any(Class.class))).thenReturn(new GeneratedRecipes(List.of(), null));
        ArgumentCaptor<String> userPrompt = ArgumentCaptor.forClass(String.class);

        generator.generate(samplePantry(), new GenerationContext(List.of("lactose"), Craving.none()));

        verify(requestSpec).user(userPrompt.capture());
        assertThat(userPrompt.getValue()).contains("\"lactose\"");
    }

    private GenerationProperties generationPropertiesWithTimeout(int timeoutSeconds) {
        return new GenerationProperties(null, timeoutSeconds, null, null, null, null, null);
    }
}
