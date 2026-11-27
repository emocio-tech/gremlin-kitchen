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
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.openai.OpenAiChatOptions;

import com.gremlinkitchen.backend.dto.IngredientResponse;
import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.errors.ProviderErrorCause;
import com.gremlinkitchen.backend.model.Craving;
import com.gremlinkitchen.backend.model.GenerationContext;
import com.gremlinkitchen.backend.model.RawCorrectionResult;
import com.gremlinkitchen.backend.model.RawRecipe;
import com.gremlinkitchen.backend.model.RecipeIngredient;
import com.gremlinkitchen.backend.model.RecipeValidationResult.RejectionReason;
import com.gremlinkitchen.backend.model.RejectedRecipe;
import com.gremlinkitchen.backend.model.Unit;
import com.gremlinkitchen.backend.service.LlmProxyRecipeGenerator.GeneratedRecipes;

/** {@link LlmProxyRecipeCorrector} with a mocked {@link ChatClient}: never a real model (FR-014). */
@ExtendWith(MockitoExtension.class)
class LlmProxyRecipeCorrectorTest {

    @Mock
    private ChatClient.Builder chatClientBuilder;

    @Mock
    private ChatClient chatClient;

    @Mock
    private ChatClient.ChatClientRequestSpec requestSpec;

    @Mock
    private ChatClient.CallResponseSpec callResponseSpec;

    @BeforeEach
    void setUp() {
        when(chatClientBuilder.build()).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.options(any(ChatOptions.Builder.class))).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callResponseSpec);
    }

    private LlmProxyRecipeCorrector corrector(String correctorModel, int timeoutSeconds) {
        return new LlmProxyRecipeCorrector(
                chatClientBuilder, new GenerationProperties(null, timeoutSeconds, null, null, null, null, correctorModel));
    }

    private static PantryResponse pantry() {
        return new PantryResponse(List.of(new IngredientResponse("id", "tomate", BigDecimal.TEN, Unit.UNIT)));
    }

    private static RawRecipe recipe() {
        return new RawRecipe("Salade", 2, 10, 0,
                List.of(new RecipeIngredient("tomate", BigDecimal.ONE, "unit")), List.of("Couper."));
    }

    private static List<RejectedRecipe> rejected() {
        return List.of(new RejectedRecipe(recipe(), RejectionReason.MISSING_INGREDIENT, "basilic"));
    }

    private static GenerationContext context() {
        return new GenerationContext(List.of("lactose"), Craving.none());
    }

    @Test
    void returnsTheRecipesParsedFromTheModelResponse() {
        RawRecipe corrected = recipe();
        when(callResponseSpec.entity(any(Class.class))).thenReturn(new GeneratedRecipes(List.of(corrected), null));

        RawCorrectionResult result = corrector("any-model", 60).correct(rejected(), pantry(), context());

        assertThat(result).isEqualTo(new RawCorrectionResult.Success(List.of(corrected)));
    }

    @Test
    void overridesTheModelPerCallWithTheConfiguredCorrectorModel() {
        when(callResponseSpec.entity(any(Class.class))).thenReturn(new GeneratedRecipes(List.of(), null));
        ArgumentCaptor<ChatOptions.Builder<?>> options = ArgumentCaptor.captor();

        corrector("corrector-model-x", 60).correct(rejected(), pantry(), context());

        verify(requestSpec).options(options.capture());
        assertThat(options.getValue().build().getModel()).isEqualTo("corrector-model-x");
    }

    @Test
    void usesTheDefaultCorrectorModelWhenNoneIsConfigured() {
        when(callResponseSpec.entity(any(Class.class))).thenReturn(new GeneratedRecipes(List.of(), null));
        ArgumentCaptor<ChatOptions.Builder<?>> options = ArgumentCaptor.captor();

        corrector(null, 60).correct(rejected(), pantry(), context());

        verify(requestSpec).options(options.capture());
        assertThat(options.getValue().build().getModel()).isEqualTo("claude-haiku-4-5-20251001");
        assertThat(options.getValue()).isInstanceOf(OpenAiChatOptions.Builder.class);
    }

    @Test
    void sendsTheCorrectorPromptsBuiltByThePromptBuilder() {
        when(callResponseSpec.entity(any(Class.class))).thenReturn(new GeneratedRecipes(List.of(), null));
        ArgumentCaptor<String> systemPrompt = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> userPrompt = ArgumentCaptor.forClass(String.class);

        corrector("any-model", 60).correct(rejected(), pantry(), context());

        verify(requestSpec).system(systemPrompt.capture());
        verify(requestSpec).user(userPrompt.capture());
        assertThat(systemPrompt.getValue()).contains("modifications minimales");
        assertThat(userPrompt.getValue()).contains("MISSING_INGREDIENT").contains("\"basilic\"").contains("\"lactose\"");
    }

    @Test
    void treatsAnEmptyModelAnswerAsNoRecoveredRecipe() {
        when(callResponseSpec.entity(any(Class.class))).thenReturn(null);

        RawCorrectionResult result = corrector("any-model", 60).correct(rejected(), pantry(), context());

        assertThat(result).isEqualTo(new RawCorrectionResult.Success(List.of()));
    }

    @Test
    void returnsAFailureWhenTheJsonIsUnreadable() {
        when(callResponseSpec.entity(any(Class.class)))
                .thenThrow(new RuntimeException(new com.fasterxml.jackson.core.JsonParseException(null, "unexpected token")));

        RawCorrectionResult result = corrector("any-model", 60).correct(rejected(), pantry(), context());

        assertThat(result).isInstanceOf(RawCorrectionResult.Failure.class);
        assertThat(((RawCorrectionResult.Failure) result).cause()).isEqualTo(ProviderErrorCause.UNAVAILABLE);
    }

    @Test
    void mapsAQuotaResponseToTheQuotaExceededCause() {
        when(callResponseSpec.entity(any(Class.class))).thenThrow(new RuntimeException("429 Too Many Requests: quota exceeded"));

        RawCorrectionResult result = corrector("any-model", 60).correct(rejected(), pantry(), context());

        assertThat(((RawCorrectionResult.Failure) result).cause()).isEqualTo(ProviderErrorCause.QUOTA_EXCEEDED);
    }

    @Test
    void mapsAnUnauthorizedResponseToTheInvalidKeyCause() {
        when(callResponseSpec.entity(any(Class.class))).thenThrow(new RuntimeException("401 Unauthorized"));

        RawCorrectionResult result = corrector("any-model", 60).correct(rejected(), pantry(), context());

        assertThat(((RawCorrectionResult.Failure) result).cause()).isEqualTo(ProviderErrorCause.INVALID_KEY);
    }

    @Test
    void mapsAGenericProviderFailureToTheUnavailableCause() {
        when(callResponseSpec.entity(any(Class.class))).thenThrow(new RuntimeException("connection reset by peer"));

        RawCorrectionResult result = corrector("any-model", 60).correct(rejected(), pantry(), context());

        assertThat(((RawCorrectionResult.Failure) result).cause()).isEqualTo(ProviderErrorCause.UNAVAILABLE);
    }

    @Test
    void mapsASlowResponseToTheTimeoutCause() {
        when(callResponseSpec.entity(any(Class.class))).thenAnswer(invocation -> {
            Thread.sleep(2000);
            return new GeneratedRecipes(List.of(), null);
        });

        RawCorrectionResult result = corrector("any-model", 1).correct(rejected(), pantry(), context());

        assertThat(((RawCorrectionResult.Failure) result).cause()).isEqualTo(ProviderErrorCause.TIMEOUT);
    }
}
