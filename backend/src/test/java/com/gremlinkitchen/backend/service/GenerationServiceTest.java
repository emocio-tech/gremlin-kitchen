package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.gremlinkitchen.backend.dto.IngredientResponse;
import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.dto.ProfileDto;
import com.gremlinkitchen.backend.errors.GenerationError;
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
    private final GenerationProperties properties = new GenerationProperties(null, null, null, null, null, null);
    private final PantryConsistencyChecker consistencyChecker = new PantryConsistencyChecker(properties);

    private final AllergenGuard allergenGuard = new AllergenGuard(new AllergenMatcher(AllergenTable.fromClasspath("allergen-table.txt")));

    @BeforeEach
    void declareNoAllergen() {
        lenient().when(profileService.readProfile()).thenReturn(new ProfileDto(List.of()));
    }

    private GenerationService newService() {
        return new GenerationService(pantryReader, recipeGenerator, responseValidator, consistencyChecker, keyValidator, properties,
                profileService, allergenGuard);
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
                profileService, allergenGuard);

        GenerationOutcome outcome = service.generate(null);

        assertThat(outcome).isInstanceOf(GenerationOutcome.Success.class);
        assertThat(((GenerationOutcome.Success) outcome).recipes()).containsExactly(recipe);
    }
}
