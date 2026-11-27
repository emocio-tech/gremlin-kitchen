package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

import com.gremlinkitchen.backend.dto.IngredientResponse;
import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.dto.ProfileDto;
import com.gremlinkitchen.backend.errors.GenerationError;
import com.gremlinkitchen.backend.model.Craving;
import com.gremlinkitchen.backend.model.ForbiddenIngredient;
import com.gremlinkitchen.backend.model.GenerationContext;
import com.gremlinkitchen.backend.model.GenerationOutcome;
import com.gremlinkitchen.backend.errors.ProviderErrorCause;
import com.gremlinkitchen.backend.model.RawGenerationResult;
import com.gremlinkitchen.backend.model.RawRecipe;
import com.gremlinkitchen.backend.model.RecipeIngredient;
import com.gremlinkitchen.backend.model.Unit;

/**
 * Orchestration tests for {@link GenerationService}: success, retry (US2), pantry/key short-circuits
 * (US1/US3), provider error mapping (US4) and generator interchangeability (US5). {@link
 * RecipeGenerator} and {@link PantryReader} are always mocked (constitution principle II, FR-021):
 * no test here ever reaches a real provider. {@link RecipeResponseValidator} and
 * {@link PantryConsistencyChecker} are used as real (pure, deterministic) collaborators.
 */
@ExtendWith(MockitoExtension.class)
class GenerationServiceTest {

    @Mock
    private PantryReader pantryReader;

    @Mock
    private RecipeGenerator recipeGenerator;

    @Mock
    private ProviderKeyValidator keyValidator;

    @Mock
    private ProfileService profileService;

    private final RecipeResponseValidator responseValidator = new RecipeResponseValidator();
    private final GenerationProperties properties = new GenerationProperties(null, null, null, null, null, null, null);
    private final PantryConsistencyChecker consistencyChecker = new PantryConsistencyChecker(properties);

    private final AllergenGuard allergenGuard = new AllergenGuard(new AllergenMatcher(AllergenTable.fromClasspath("allergen-table.txt")));

    @BeforeEach
    void declareNoAllergen() {
        lenient().when(profileService.readProfile()).thenReturn(new ProfileDto(List.of()));
    }

    private GenerationService newService() {
        return new GenerationService(pantryReader, recipeGenerator, responseValidator, consistencyChecker, keyValidator, properties,
                profileService, allergenGuard, CorrectorStubs.recoveringNothing());
    }

    private static PantryResponse pantryWithEgg() {
        return new PantryResponse(List.of(new IngredientResponse("id", "œuf", BigDecimal.TEN, Unit.UNIT)));
    }

    private static RawRecipe validRecipeUsingEggs(int quantity) {
        return new RawRecipe(
                "Omelette",
                2,
                5,
                5,
                List.of(new RecipeIngredient("œuf", BigDecimal.valueOf(quantity), "unit")),
                List.of("Battre les œufs.", "Cuire."));
    }

    private static RawRecipe structurallyInvalidRecipe() {
        return new RawRecipe(null, null, null, null, List.of(), List.of());
    }

    private static final String PEANUT_ALLERGEN = "arachide";
    private static final String GLUTEN_ALLERGEN = "gluten";

    private static RawRecipe recipeWithIngredients(String title, String... ingredientNames) {
        List<RecipeIngredient> ingredients = Arrays.stream(ingredientNames)
                .map(name -> new RecipeIngredient(name, BigDecimal.ONE, "unit"))
                .toList();
        return new RawRecipe(title, 2, 5, 5, ingredients, List.of("Étape."));
    }

    private static RawRecipe recipeWithForbiddenIngredient(String ingredientName) {
        return recipeWithIngredients("Recette interdite", ingredientName);
    }

    private void declareAllergens(String... allergens) {
        given(profileService.readProfile()).willReturn(new ProfileDto(List.of(allergens)));
    }

    @Test
    void returnsTheRecipeAsIsOnSuccess() {
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        RawRecipe recipe = validRecipeUsingEggs(2);
        given(recipeGenerator.generate(any(), any())).willReturn(new RawGenerationResult.Success(List.of(recipe)));

        GenerationOutcome outcome = newService().generate(null);

        assertThat(outcome).isInstanceOf(GenerationOutcome.Success.class);
        assertThat(((GenerationOutcome.Success) outcome).recipes()).containsExactly(recipe);
    }

    @Test
    void returnsOnlyTheConsistentRecipesFromAMixedResponse() {
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        RawRecipe consistent = validRecipeUsingEggs(2);
        RawRecipe tooMuchEgg = validRecipeUsingEggs(50);
        given(recipeGenerator.generate(any(), any())).willReturn(new RawGenerationResult.Success(List.of(consistent, tooMuchEgg)));

        GenerationOutcome outcome = newService().generate(null);

        assertThat(outcome).isInstanceOf(GenerationOutcome.Success.class);
        assertThat(((GenerationOutcome.Success) outcome).recipes()).containsExactly(consistent);
    }

    @Test
    void returnsGenerationImpossibleWhenNoRecipeRemainsConsistent() {
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        given(recipeGenerator.generate(any(), any())).willReturn(new RawGenerationResult.Success(List.of(validRecipeUsingEggs(50))));

        GenerationOutcome outcome = newService().generate(null);

        assertThat(outcome).isEqualTo(new GenerationOutcome.Failure(
                GenerationError.GENERATION_IMPOSSIBLE, GenerationError.GENERATION_IMPOSSIBLE.defaultMessage()));
    }

    @Test
    void returnsGenerationImpossibleImmediatelyOnEmptyPantry() {
        given(pantryReader.read()).willReturn(new PantryResponse(List.of()));

        GenerationOutcome outcome = newService().generate(null);

        assertThat(outcome).isEqualTo(new GenerationOutcome.Failure(
                GenerationError.GENERATION_IMPOSSIBLE, GenerationError.GENERATION_IMPOSSIBLE.defaultMessage()));
        verifyNoInteractions(recipeGenerator);
    }

    @Test
    void succeedsAfterOneRetryWhenFirstResponseIsStructurallyInvalid() {
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        RawRecipe valid = validRecipeUsingEggs(2);
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Success(List.of(structurallyInvalidRecipe())))
                .willReturn(new RawGenerationResult.Success(List.of(valid)));

        GenerationOutcome outcome = newService().generate(null);

        assertThat(outcome).isInstanceOf(GenerationOutcome.Success.class);
        assertThat(((GenerationOutcome.Success) outcome).recipes()).containsExactly(valid);
    }

    @Test
    void returnsModelResponseInvalidAfterMaxAttemptsOfStructurallyInvalidResponses() {
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Success(List.of(structurallyInvalidRecipe())));

        GenerationOutcome outcome = newService().generate(null);

        assertThat(outcome).isEqualTo(new GenerationOutcome.Failure(
                GenerationError.MODEL_RESPONSE_INVALID, GenerationError.MODEL_RESPONSE_INVALID.defaultMessage()));
    }

    @Test
    void returnsServiceUnavailableImmediatelyWhenNoKeyIsAvailable() {
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(false);

        GenerationOutcome outcome = newService().generate(null);

        assertThat(outcome).isEqualTo(new GenerationOutcome.Failure(
                GenerationError.SERVICE_UNAVAILABLE, GenerationError.SERVICE_UNAVAILABLE.defaultMessage()));
        verifyNoInteractions(recipeGenerator);
    }

    @Test
    void mapsInvalidKeyProviderFailureToServiceUnavailable() {
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Failure(ProviderErrorCause.INVALID_KEY, "401"));

        GenerationOutcome outcome = newService().generate(null);

        assertThat(outcome).isInstanceOf(GenerationOutcome.Failure.class);
        assertThat(((GenerationOutcome.Failure) outcome).error()).isEqualTo(GenerationError.SERVICE_UNAVAILABLE);
    }

    @Test
    void mapsQuotaExceededProviderFailureToServiceUnavailableWithARetryLaterMessage() {
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Failure(ProviderErrorCause.QUOTA_EXCEEDED, "429"));

        GenerationOutcome outcome = newService().generate(null);

        assertThat(outcome).isInstanceOf(GenerationOutcome.Failure.class);
        GenerationOutcome.Failure failure = (GenerationOutcome.Failure) outcome;
        assertThat(failure.error()).isEqualTo(GenerationError.SERVICE_UNAVAILABLE);
        assertThat(failure.message()).containsIgnoringCase("plus tard");
    }

    @Test
    void mapsUnavailableAndTimeoutProviderFailuresToServiceUnavailable() {
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);

        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Failure(ProviderErrorCause.UNAVAILABLE, "connection refused"));
        assertThat(((GenerationOutcome.Failure) newService().generate(null)).error())
                .isEqualTo(GenerationError.SERVICE_UNAVAILABLE);

        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Failure(ProviderErrorCause.TIMEOUT, "timed out"));
        assertThat(((GenerationOutcome.Failure) newService().generate(null)).error())
                .isEqualTo(GenerationError.SERVICE_UNAVAILABLE);
    }

    @Test
    void behavesIdenticallyWithASecondGeneratorImplementation() {
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        RawRecipe recipe = validRecipeUsingEggs(2);
        RecipeGenerator anotherProviderGenerator = (pantry, context) -> new RawGenerationResult.Success(List.of(recipe));

        GenerationService service = new GenerationService(
                pantryReader, anotherProviderGenerator, responseValidator, consistencyChecker, keyValidator, properties,
                profileService, allergenGuard, CorrectorStubs.recoveringNothing());

        GenerationOutcome outcome = service.generate(null);

        assertThat(outcome).isInstanceOf(GenerationOutcome.Success.class);
        assertThat(((GenerationOutcome.Success) outcome).recipes()).containsExactly(recipe);
    }

    // --- Spec 014: allergen catch-up loop (US1) ---

    @Test
    void retriesWithForbiddenIngredientFeedbackWhenFirstAttemptIsFullyRejectedForAllergen() {
        // AS1
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        declareAllergens(PEANUT_ALLERGEN);
        RawRecipe rejected = recipeWithForbiddenIngredient("cacahuète");
        RawRecipe safe = validRecipeUsingEggs(2);
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Success(List.of(rejected)))
                .willReturn(new RawGenerationResult.Success(List.of(safe)));

        GenerationOutcome outcome = newService().generate(null);

        assertThat(outcome).isInstanceOf(GenerationOutcome.Success.class);
        assertThat(((GenerationOutcome.Success) outcome).recipes()).containsExactly(safe);

        ArgumentCaptor<GenerationContext> contextCaptor = ArgumentCaptor.forClass(GenerationContext.class);
        verify(recipeGenerator, times(2)).generate(any(), contextCaptor.capture());
        List<GenerationContext> capturedContexts = contextCaptor.getAllValues();
        assertThat(capturedContexts.get(0).forbiddenIngredients()).isEmpty();
        assertThat(capturedContexts.get(1).forbiddenIngredients())
                .containsExactly(new ForbiddenIngredient("cacahuète", PEANUT_ALLERGEN));
    }

    @Test
    void returnsGenerationImpossibleWhenEveryAttemptIsFullyRejectedForAllergen() {
        // AS2
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        declareAllergens(PEANUT_ALLERGEN);
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Success(List.of(recipeWithForbiddenIngredient("cacahuète"))));

        GenerationOutcome outcome = newService().generate(null);

        assertThat(outcome).isEqualTo(new GenerationOutcome.Failure(
                GenerationError.GENERATION_IMPOSSIBLE, GenerationError.GENERATION_IMPOSSIBLE.defaultMessage()));
        verify(recipeGenerator, times(properties.maxAttempts())).generate(any(), any());
    }

    @Test
    void returnsOnlySafeRecipeFromAMixedAllergenResponseWithoutRetrying() {
        // AS3
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        declareAllergens(PEANUT_ALLERGEN);
        RawRecipe rejected = recipeWithForbiddenIngredient("cacahuète");
        RawRecipe safe = validRecipeUsingEggs(2);
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Success(List.of(safe, rejected)));

        GenerationOutcome outcome = newService().generate(null);

        assertThat(outcome).isInstanceOf(GenerationOutcome.Success.class);
        assertThat(((GenerationOutcome.Success) outcome).recipes()).containsExactly(safe);
        verify(recipeGenerator, times(1)).generate(any(), any());
    }

    @Test
    void behavesIdenticallyToBeforeTheGuardrailsWhenNoAllergenIsDeclared() {
        // AS4 / SC-004: no-surcharge regression test
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        RawRecipe consistent = validRecipeUsingEggs(2);
        RawRecipe tooMuchEgg = validRecipeUsingEggs(50);
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Success(List.of(consistent, tooMuchEgg)));

        GenerationOutcome outcome = newService().generate(null);

        assertThat(outcome).isInstanceOf(GenerationOutcome.Success.class);
        assertThat(((GenerationOutcome.Success) outcome).recipes()).containsExactly(consistent);
        verify(recipeGenerator, times(1)).generate(any(), any());
    }

    @Test
    void callsGeneratorOnlyOnceWhenFirstAttemptIsFullySafeDespiteADeclaredAllergen() {
        // AS5
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        declareAllergens(PEANUT_ALLERGEN);
        RawRecipe safe = validRecipeUsingEggs(2);
        given(recipeGenerator.generate(any(), any())).willReturn(new RawGenerationResult.Success(List.of(safe)));

        GenerationOutcome outcome = newService().generate(null);

        assertThat(outcome).isInstanceOf(GenerationOutcome.Success.class);
        assertThat(((GenerationOutcome.Success) outcome).recipes()).containsExactly(safe);
        verify(recipeGenerator, times(1)).generate(any(), any());
    }

    @Test
    void neverTrustsTheCorrectiveFeedbackAndReevaluatesTheRetryResponse() {
        // AS6
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        declareAllergens(PEANUT_ALLERGEN);
        RawRecipe firstRejected = recipeWithForbiddenIngredient("cacahuète");
        RawRecipe secondRejected = recipeWithForbiddenIngredient("cacahuète");
        RawRecipe secondSafe = validRecipeUsingEggs(2);
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Success(List.of(firstRejected)))
                .willReturn(new RawGenerationResult.Success(List.of(secondSafe, secondRejected)));

        GenerationOutcome outcome = newService().generate(null);

        assertThat(outcome).isInstanceOf(GenerationOutcome.Success.class);
        assertThat(((GenerationOutcome.Success) outcome).recipes()).containsExactly(secondSafe);
        verify(recipeGenerator, times(2)).generate(any(), any());
    }

    @Test
    void truncatesAndStripsForbiddenIngredientNamesBeforeTheRetryPrompt() {
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        declareAllergens(PEANUT_ALLERGEN);
        String oversizedName = "  cacahuète " + "x".repeat(5000) + "  ";
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Success(List.of(recipeWithIngredients("Tarte", oversizedName))))
                .willReturn(new RawGenerationResult.Success(List.of(validRecipeUsingEggs(2))));

        newService().generate(null);

        ArgumentCaptor<GenerationContext> contextCaptor = ArgumentCaptor.forClass(GenerationContext.class);
        verify(recipeGenerator, times(2)).generate(any(), contextCaptor.capture());
        List<ForbiddenIngredient> forbidden = contextCaptor.getAllValues().get(1).forbiddenIngredients();
        assertThat(forbidden).hasSize(1);
        assertThat(forbidden.get(0).ingredientName()).hasSize(100).startsWith("cacahuète x");
        assertThat(forbidden.get(0).allergen()).isEqualTo(PEANUT_ALLERGEN);
    }

    @Test
    void capsTheNumberOfForbiddenIngredientsSentOnARetry() {
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        declareAllergens(PEANUT_ALLERGEN);
        String[] manyPeanutNames = java.util.stream.IntStream.range(0, 50)
                .mapToObj(index -> "cacahuète " + index)
                .toArray(String[]::new);
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Success(List.of(recipeWithIngredients("Tarte", manyPeanutNames))))
                .willReturn(new RawGenerationResult.Success(List.of(validRecipeUsingEggs(2))));

        newService().generate(null);

        ArgumentCaptor<GenerationContext> contextCaptor = ArgumentCaptor.forClass(GenerationContext.class);
        verify(recipeGenerator, times(2)).generate(any(), contextCaptor.capture());
        assertThat(contextCaptor.getAllValues().get(1).forbiddenIngredients()).hasSize(20);
    }

    @Test
    void cumulatesForbiddenIngredientsAcrossRetriesWithoutDuplicates() {
        // Edge case: attempt 1 and attempt 2 each reject a DIFFERENT ingredient (no overlap), so only
        // true cross-attempt accumulation (not a reset per attempt) can make the 3rd context hold both.
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        declareAllergens(PEANUT_ALLERGEN);
        RawRecipe firstRejected = recipeWithIngredients("Tarte 1", "cacahuète");
        RawRecipe secondRejected = recipeWithIngredients("Tarte 2", "huile d'arachide");
        RawRecipe safe = validRecipeUsingEggs(2);
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Success(List.of(firstRejected)))
                .willReturn(new RawGenerationResult.Success(List.of(secondRejected)))
                .willReturn(new RawGenerationResult.Success(List.of(safe)));

        GenerationOutcome outcome = newService().generate(null);

        assertThat(outcome).isInstanceOf(GenerationOutcome.Success.class);

        ArgumentCaptor<GenerationContext> contextCaptor = ArgumentCaptor.forClass(GenerationContext.class);
        verify(recipeGenerator, times(3)).generate(any(), contextCaptor.capture());
        List<GenerationContext> capturedContexts = contextCaptor.getAllValues();
        assertThat(capturedContexts.get(1).forbiddenIngredients())
                .containsExactly(new ForbiddenIngredient("cacahuète", PEANUT_ALLERGEN));
        assertThat(capturedContexts.get(2).forbiddenIngredients()).containsExactlyInAnyOrder(
                new ForbiddenIngredient("cacahuète", PEANUT_ALLERGEN),
                new ForbiddenIngredient("huile d'arachide", PEANUT_ALLERGEN));
    }

    @Test
    void returnsModelResponseInvalidWhenTheLastAttemptIsStructurallyInvalidDespiteEarlierAllergenRejections() {
        // FR-008 tie-break (ruling): the final error reflects the LAST attempt's own classification,
        // never a history of prior attempts: attempts 1-2 are allergen-rejections, attempt 3 (the last,
        // exhausting the budget) is structurally invalid, so MODEL_RESPONSE_INVALID is returned, not
        // GENERATION_IMPOSSIBLE.
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        declareAllergens(PEANUT_ALLERGEN);
        RawRecipe rejected = recipeWithForbiddenIngredient("cacahuète");
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Success(List.of(rejected)))
                .willReturn(new RawGenerationResult.Success(List.of(rejected)))
                .willReturn(new RawGenerationResult.Success(List.of(structurallyInvalidRecipe())));

        GenerationOutcome outcome = newService().generate(null);

        assertThat(outcome).isEqualTo(new GenerationOutcome.Failure(
                GenerationError.MODEL_RESPONSE_INVALID, GenerationError.MODEL_RESPONSE_INVALID.defaultMessage()));
        verify(recipeGenerator, times(properties.maxAttempts())).generate(any(), any());
    }

    @Test
    void groupsForbiddenIngredientsByTheirOwnAllergenWhenMultipleAreDeclared() {
        // Edge case: several declared allergens, each with its own forbidden ingredient
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        declareAllergens(PEANUT_ALLERGEN, GLUTEN_ALLERGEN);
        RawRecipe rejected = recipeWithIngredients("Tarte mixte", "cacahuète", "farine");
        RawRecipe safe = validRecipeUsingEggs(2);
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Success(List.of(rejected)))
                .willReturn(new RawGenerationResult.Success(List.of(safe)));

        GenerationOutcome outcome = newService().generate(null);

        assertThat(outcome).isInstanceOf(GenerationOutcome.Success.class);

        ArgumentCaptor<GenerationContext> contextCaptor = ArgumentCaptor.forClass(GenerationContext.class);
        verify(recipeGenerator, times(2)).generate(any(), contextCaptor.capture());
        assertThat(contextCaptor.getAllValues().get(1).forbiddenIngredients()).containsExactlyInAnyOrder(
                new ForbiddenIngredient("cacahuète", PEANUT_ALLERGEN),
                new ForbiddenIngredient("farine", GLUTEN_ALLERGEN));
    }

    // --- Spec 014: shared attempt cap and logging (US3) ---

    @Test
    void neverExceedsMaxAttemptsWhateverTheMixOfRetryReasons() {
        // SC-003 / FR-005: structurally-invalid and allergen-rejection retries share one counter.
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        declareAllergens(PEANUT_ALLERGEN);
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Success(List.of(structurallyInvalidRecipe())))
                .willReturn(new RawGenerationResult.Success(List.of(recipeWithForbiddenIngredient("cacahuète"))))
                .willReturn(new RawGenerationResult.Success(List.of(structurallyInvalidRecipe())));

        GenerationOutcome outcome = newService().generate(null);

        assertThat(outcome).isEqualTo(new GenerationOutcome.Failure(
                GenerationError.MODEL_RESPONSE_INVALID, GenerationError.MODEL_RESPONSE_INVALID.defaultMessage()));
        verify(recipeGenerator, times(properties.maxAttempts())).generate(any(), any());
    }

    @Test
    void countsThePerPeriodRateLimitPerRequestNotPerInternalAttempt() {
        // US3 AS2 / FR-006: several requests each consuming multiple internal attempts must exhaust
        // the per-period cap after that many REQUESTS, not after that many underlying generator calls.
        GenerationProperties limitedProperties = new GenerationProperties(2, null, 2, null, null, null, null);
        PantryConsistencyChecker limitedConsistencyChecker = new PantryConsistencyChecker(limitedProperties);
        GenerationService service = new GenerationService(pantryReader, recipeGenerator, responseValidator,
                limitedConsistencyChecker, keyValidator, limitedProperties, profileService, allergenGuard,
                CorrectorStubs.recoveringNothing());
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Success(List.of(structurallyInvalidRecipe())));

        GenerationOutcome firstRequest = service.generate(null);
        GenerationOutcome secondRequest = service.generate(null);
        GenerationOutcome thirdRequest = service.generate(null);

        assertThat(firstRequest).isEqualTo(new GenerationOutcome.Failure(
                GenerationError.MODEL_RESPONSE_INVALID, GenerationError.MODEL_RESPONSE_INVALID.defaultMessage()));
        assertThat(secondRequest).isEqualTo(new GenerationOutcome.Failure(
                GenerationError.MODEL_RESPONSE_INVALID, GenerationError.MODEL_RESPONSE_INVALID.defaultMessage()));
        assertThat(thirdRequest).isEqualTo(new GenerationOutcome.Failure(
                GenerationError.SERVICE_UNAVAILABLE, GenerationError.SERVICE_UNAVAILABLE.defaultMessage()));
        // 2 requests * 2 attempts each = 4 generator calls; the 3rd request is rate-limited before any
        // further call, so the count never climbs past what the first 2 requests themselves used.
        verify(recipeGenerator, times(4)).generate(any(), any());
    }

    @Test
    void appliesTheExistingProviderFailureMappingWhenAFailureOccursDuringARetry() {
        // US3 AS3: a provider failure surfacing on a retry attempt is mapped exactly like a first-attempt
        // failure (mapProviderFailure), no new error code, no recipe returned.
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Success(List.of(structurallyInvalidRecipe())))
                .willReturn(new RawGenerationResult.Failure(ProviderErrorCause.UNAVAILABLE, "connection refused"));

        GenerationOutcome outcome = newService().generate(null);

        assertThat(outcome).isInstanceOf(GenerationOutcome.Failure.class);
        assertThat(((GenerationOutcome.Failure) outcome).error()).isEqualTo(GenerationError.SERVICE_UNAVAILABLE);
        verify(recipeGenerator, times(2)).generate(any(), any());
    }

    // --- FR-015: attempt count logged on every exit path, including early returns before any attempt ---

    @Test
    void logsTheActualAttemptCountOnASuccessfulRetry() {
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        RawRecipe valid = validRecipeUsingEggs(2);
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Success(List.of(structurallyInvalidRecipe())))
                .willReturn(new RawGenerationResult.Success(List.of(valid)));

        List<String> attemptLogs = captureAttemptLogs(() -> newService().generate(null));

        assertThat(attemptLogs).containsExactly("Generation request used 2 attempt(s)");
    }

    @Test
    void logsZeroAttemptsWhenTheCravingIsTooLong() {
        String tooLongCraving = "a".repeat(Craving.MAX_LENGTH + 1);

        List<String> attemptLogs = captureAttemptLogs(() -> newService().generate(tooLongCraving));

        assertThat(attemptLogs).containsExactly("Generation request used 0 attempt(s)");
        verifyNoInteractions(pantryReader, recipeGenerator);
    }

    @Test
    void logsZeroAttemptsOnTheEmptyPantryEarlyReturn() {
        given(pantryReader.read()).willReturn(new PantryResponse(List.of()));

        List<String> attemptLogs = captureAttemptLogs(() -> newService().generate(null));

        assertThat(attemptLogs).containsExactly("Generation request used 0 attempt(s)");
    }

    @Test
    void logsZeroAttemptsWhenTheRateLimitIsReached() {
        GenerationProperties limitedProperties = new GenerationProperties(1, null, 1, null, null, null, null);
        PantryConsistencyChecker limitedConsistencyChecker = new PantryConsistencyChecker(limitedProperties);
        GenerationService service = new GenerationService(pantryReader, recipeGenerator, responseValidator,
                limitedConsistencyChecker, keyValidator, limitedProperties, profileService, allergenGuard,
                CorrectorStubs.recoveringNothing());
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        given(recipeGenerator.generate(any(), any()))
                .willReturn(new RawGenerationResult.Success(List.of(validRecipeUsingEggs(2))));
        service.generate(null); // consumes the single generation allowed in this window

        List<String> attemptLogs = captureAttemptLogs(() -> service.generate(null));

        assertThat(attemptLogs).containsExactly("Generation request used 0 attempt(s)");
    }

    @Test
    void logsZeroAttemptsWhenNoProviderKeyIsAvailable() {
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(false);

        List<String> attemptLogs = captureAttemptLogs(() -> newService().generate(null));

        assertThat(attemptLogs).containsExactly("Generation request used 0 attempt(s)");
    }

    @Test
    void logsZeroAttemptsWhenTheProfileIsUnreadable() {
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        given(profileService.readProfile()).willThrow(new RuntimeException("boom"));

        List<String> attemptLogs = captureAttemptLogs(() -> newService().generate(null));

        assertThat(attemptLogs).containsExactly("Generation request used 0 attempt(s)");
    }

    @Test
    void logsZeroAttemptsWhenEveryPantryIngredientMatchesADeclaredAllergen() {
        given(pantryReader.read()).willReturn(pantryWithEgg());
        given(keyValidator.isKeyAvailable()).willReturn(true);
        declareAllergens("œuf");

        List<String> attemptLogs = captureAttemptLogs(() -> newService().generate(null));

        assertThat(attemptLogs).containsExactly("Generation request used 0 attempt(s)");
    }

    /** Captures the FR-015 attempt-count log lines emitted by {@code scenario} (ListAppender, Logback). */
    private List<String> captureAttemptLogs(Runnable scenario) {
        Logger logbackLogger = (Logger) LoggerFactory.getLogger(GenerationService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logbackLogger.addAppender(appender);
        try {
            scenario.run();
        } finally {
            logbackLogger.detachAppender(appender);
            appender.stop();
        }
        return appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .filter(message -> message.contains("attempt(s)"))
                .toList();
    }
}
