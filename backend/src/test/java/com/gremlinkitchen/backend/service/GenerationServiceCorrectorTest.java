package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.io.StringReader;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;

import com.gremlinkitchen.backend.dto.IngredientResponse;
import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.dto.ProfileDto;
import com.gremlinkitchen.backend.errors.GenerationError;
import com.gremlinkitchen.backend.errors.ProviderErrorCause;
import com.gremlinkitchen.backend.model.Craving;
import com.gremlinkitchen.backend.model.GenerationContext;
import com.gremlinkitchen.backend.model.GenerationOutcome;
import com.gremlinkitchen.backend.model.RawCorrectionResult;
import com.gremlinkitchen.backend.model.RawGenerationResult;
import com.gremlinkitchen.backend.model.RawRecipe;
import com.gremlinkitchen.backend.model.RecipeIngredient;
import com.gremlinkitchen.backend.model.RecipeValidationResult.RejectionReason;
import com.gremlinkitchen.backend.model.RejectedRecipe;
import com.gremlinkitchen.backend.model.Unit;

/**
 * Correction step of {@link GenerationService} (feature 016, US1): real validators and allergen guard,
 * generator, pantry, profile and {@link RecipeCorrector} mocked (constitution II, FR-014).
 */
class GenerationServiceCorrectorTest {

    private static final String TABLE = """
            [lactose]
            alias: lactose | lait
            term: lait | crème | beurre
            exclude: lait de coco
            """;

    private final PantryReader pantryReader = mock(PantryReader.class);
    private final RecipeGenerator recipeGenerator = mock(RecipeGenerator.class);
    private final RecipeCorrector recipeCorrector = mock(RecipeCorrector.class);
    private final ProviderKeyValidator keyValidator = mock(ProviderKeyValidator.class);
    private final ProfileService profileService = mock(ProfileService.class);
    private final GenerationProperties properties = new GenerationProperties(null, null, null, null, null, null, null);

    private final GenerationService service = new GenerationService(
            pantryReader, recipeGenerator, new RecipeResponseValidator(), new PantryConsistencyChecker(properties),
            keyValidator, properties, profileService,
            new AllergenGuard(new AllergenMatcher(AllergenTable.parse(new StringReader(TABLE)))), recipeCorrector);

    @BeforeEach
    void setUp() {
        given(keyValidator.isKeyAvailable()).willReturn(true);
        given(profileService.readProfile()).willReturn(new ProfileDto(List.of()));
    }

    private static IngredientResponse pantryIngredient(String name) {
        return new IngredientResponse("id-" + name, name, BigDecimal.valueOf(100), Unit.UNIT);
    }

    private static PantryResponse pantryOf(String... names) {
        return new PantryResponse(Arrays.stream(names).map(GenerationServiceCorrectorTest::pantryIngredient).toList());
    }

    private void givenPantry(String... names) {
        given(pantryReader.read()).willReturn(pantryOf(names));
    }

    private void givenAllergens(String... allergens) {
        given(profileService.readProfile()).willReturn(new ProfileDto(List.of((Object[]) allergens)));
    }

    private static RawRecipe recipe(String title, String... ingredientNames) {
        return new RawRecipe(title, 2, 5, 5,
                Arrays.stream(ingredientNames).map(name -> new RecipeIngredient(name, BigDecimal.ONE, "unit")).toList(),
                List.of("Cuire."));
    }

    private static RawRecipe structurallyInvalidRecipe(String title) {
        return new RawRecipe(title, null, null, null, List.of(), List.of());
    }

    private void givenGeneratorReturns(RawRecipe... recipes) {
        given(recipeGenerator.generate(any(), any())).willReturn(new RawGenerationResult.Success(List.of(recipes)));
    }

    private void givenCorrectorReturns(RawRecipe... recipes) {
        given(recipeCorrector.correct(any(), any(), any())).willReturn(new RawCorrectionResult.Success(List.of(recipes)));
    }

    private static List<RawRecipe> recipesOf(GenerationOutcome outcome) {
        assertThat(outcome).isInstanceOf(GenerationOutcome.Success.class);
        return ((GenerationOutcome.Success) outcome).recipes();
    }

    // --- CT2 : what the corrector receives ---

    @Test
    void sendsEachRejectedRecipeWithItsReasonAndOffendingValueToTheCorrector() {
        givenPantry("riz", "tomate", "crème");
        givenAllergens("lactose");
        RawRecipe healthy = recipe("Riz", "riz");
        RawRecipe trapped = recipe("Piège", "riz", "crème");
        RawRecipe missing = recipe("Absent", "riz", "poulet");
        RawRecipe malformed = structurallyInvalidRecipe("Cassée");
        givenGeneratorReturns(healthy, trapped, missing, malformed);
        givenCorrectorReturns();

        service.generate("une envie");

        ArgumentCaptor<List<RejectedRecipe>> rejected = ArgumentCaptor.captor();
        ArgumentCaptor<PantryResponse> pantry = ArgumentCaptor.captor();
        ArgumentCaptor<GenerationContext> context = ArgumentCaptor.captor();
        verify(recipeCorrector).correct(rejected.capture(), pantry.capture(), context.capture());
        assertThat(rejected.getValue()).containsExactly(
                new RejectedRecipe(trapped, RejectionReason.ALLERGEN, "lactose"),
                new RejectedRecipe(missing, RejectionReason.MISSING_INGREDIENT, "poulet"),
                new RejectedRecipe(malformed, RejectionReason.INVALID_STRUCTURE, ""));
        assertThat(pantry.getValue()).isEqualTo(pantryOf("riz", "tomate"));
        assertThat(context.getValue()).isEqualTo(new GenerationContext(List.of("lactose"), Craving.of("une envie")));
    }

    // --- CT5 : full revalidation of the corrected recipes ---

    @Test
    void revalidatesCorrectedRecipesWithEveryCheckAndKeepsOnlyTheValidOnes() {
        givenPantry("riz", "tomate", "crème");
        givenAllergens("lactose");
        givenGeneratorReturns(recipe("Absent", "riz", "poulet"));
        RawRecipe fixed = recipe("Riz corrigé", "riz");
        givenCorrectorReturns(
                recipe("Encore piégée", "riz", "beurre"),
                recipe("Encore absente", "riz", "poulet"),
                structurallyInvalidRecipe("Encore cassée"),
                fixed);

        assertThat(recipesOf(service.generate(null))).containsExactly(fixed);
    }

    // --- CT13 : order and cap ---

    @Test
    void returnsTheOriginalValidRecipesBeforeTheCorrectedOnesCappedAtRecipesPerRequest() {
        givenPantry("riz", "tomate");
        RawRecipe valid1 = recipe("Riz", "riz");
        RawRecipe valid2 = recipe("Tomate", "tomate");
        givenGeneratorReturns(recipe("Absent", "poulet"), valid1, valid2);
        RawRecipe corrected1 = recipe("Corrigée 1", "riz", "tomate");
        RawRecipe corrected2 = recipe("Corrigée 2", "tomate", "riz");
        givenCorrectorReturns(corrected1, corrected2);

        assertThat(recipesOf(service.generate(null))).containsExactly(valid1, valid2, corrected1);
    }

    // --- Every attempt globally invalid ---

    @Test
    void sendsTheLastAttemptRejectionsToTheCorrectorWhenEveryAttemptIsGloballyInvalid() {
        givenPantry("riz");
        RawRecipe malformed = structurallyInvalidRecipe("Cassée");
        givenGeneratorReturns(malformed);
        RawRecipe fixed = recipe("Riz", "riz");
        givenCorrectorReturns(fixed);

        GenerationOutcome outcome = service.generate(null);

        assertThat(recipesOf(outcome)).containsExactly(fixed);
        verify(recipeGenerator, times(properties.maxAttempts())).generate(any(), any());
        ArgumentCaptor<List<RejectedRecipe>> rejected = ArgumentCaptor.captor();
        verify(recipeCorrector).correct(rejected.capture(), any(), any());
        assertThat(rejected.getValue()).containsExactly(new RejectedRecipe(malformed, RejectionReason.INVALID_STRUCTURE, ""));
    }

    private void givenCorrectorFails(ProviderErrorCause cause) {
        given(recipeCorrector.correct(any(), any(), any())).willReturn(new RawCorrectionResult.Failure(cause, "technical detail"));
    }

    private static void assertFailure(GenerationOutcome outcome, GenerationError expectedError) {
        assertThat(outcome).isInstanceOf(GenerationOutcome.Failure.class);
        assertThat(((GenerationOutcome.Failure) outcome).error()).isEqualTo(expectedError);
    }

    // --- US2 / CT4 : when the corrector is called (D3) ---

    @Test
    void neverCallsTheCorrectorWhenNoRecipeIsRejected() {
        givenPantry("riz", "tomate");
        givenGeneratorReturns(recipe("Riz", "riz"), recipe("Tomate", "tomate"));

        service.generate(null);

        verify(recipeCorrector, never()).correct(any(), any(), any());
    }

    @Test
    void neverCallsTheCorrectorWhenEnoughValidRecipesRemainDespiteARejection() {
        givenPantry("riz", "tomate", "oignon");
        givenGeneratorReturns(
                recipe("Riz", "riz"), recipe("Tomate", "tomate"), recipe("Oignon", "oignon"), recipe("Absent", "poulet"));

        assertThat(recipesOf(service.generate(null))).hasSize(properties.recipesPerRequest());

        verify(recipeCorrector, never()).correct(any(), any(), any());
    }

    @Test
    void callsTheCorrectorWhenARecipeIsRejectedAndFewerThanRecipesPerRequestAreValid() {
        givenPantry("riz", "tomate");
        givenGeneratorReturns(recipe("Riz", "riz"), recipe("Tomate", "tomate"), recipe("Absent", "poulet"));
        givenCorrectorReturns();

        service.generate(null);

        verify(recipeCorrector, times(1)).correct(any(), any(), any());
    }

    // --- US2 / CT6 : corrector failure degrades (D7) ---

    @ParameterizedTest
    @EnumSource(ProviderErrorCause.class)
    void keepsTheOriginalValidRecipesWhenTheCorrectorFails(ProviderErrorCause cause) {
        givenPantry("riz");
        RawRecipe valid = recipe("Riz", "riz");
        givenGeneratorReturns(valid, recipe("Absent", "poulet"));
        givenCorrectorFails(cause);

        assertThat(recipesOf(service.generate(null))).containsExactly(valid);
    }

    @ParameterizedTest
    @EnumSource(ProviderErrorCause.class)
    void returnsGenerationImpossibleWhenTheCorrectorFailsAndNoRecipeIsValid(ProviderErrorCause cause) {
        givenPantry("riz");
        givenGeneratorReturns(recipe("Absent", "poulet"));
        givenCorrectorFails(cause);

        assertFailure(service.generate(null), GenerationError.GENERATION_IMPOSSIBLE);
    }

    @ParameterizedTest
    @EnumSource(ProviderErrorCause.class)
    void returnsModelResponseInvalidWhenEveryAttemptIsInvalidAndTheCorrectorFails(ProviderErrorCause cause) {
        givenPantry("riz");
        givenGeneratorReturns(structurallyInvalidRecipe("Cassée"));
        givenCorrectorFails(cause);

        assertFailure(service.generate(null), GenerationError.MODEL_RESPONSE_INVALID);
    }

    @Test
    void returnsNoCorrectorSpecificErrorWhenTheCorrectorFails() {
        assertThat(GenerationError.values()).containsExactlyInAnyOrder(
                GenerationError.INVALID_REQUEST, GenerationError.GENERATION_IMPOSSIBLE,
                GenerationError.MODEL_RESPONSE_INVALID, GenerationError.SERVICE_UNAVAILABLE);
    }

    // --- US2 / CT7 and CT8 : a single pass, no second call (D5, D6) ---

    @Test
    void discardsACorrectedRecipeThatIsStillInvalidWithoutCallingTheCorrectorAgain() {
        givenPantry("riz");
        RawRecipe valid = recipe("Riz", "riz");
        givenGeneratorReturns(valid, recipe("Absent", "poulet"));
        givenCorrectorReturns(recipe("Encore absente", "poulet"));

        assertThat(recipesOf(service.generate(null))).containsExactly(valid);

        verify(recipeCorrector, times(1)).correct(any(), any(), any());
    }

    @Test
    void callsTheCorrectorAtMostOncePerRequestEvenWhenEveryAttemptIsRejected() {
        givenPantry("riz");
        givenGeneratorReturns(recipe("Absent", "poulet"));
        givenCorrectorReturns(recipe("Encore absente", "poulet"));

        assertFailure(service.generate(null), GenerationError.GENERATION_IMPOSSIBLE);

        verify(recipeCorrector, times(1)).correct(any(), any(), any());
        verify(recipeGenerator, times(1)).generate(any(), any());
    }

    // --- US2 / CT9 : one request = one generation for the cap (D9) ---

    @Test
    void aRequestWithCorrectionCountsAsASingleGenerationInTheRateLimit() {
        givenPantry("riz");
        givenGeneratorReturns(recipe("Riz", "riz"), recipe("Absent", "poulet"));
        givenCorrectorReturns(recipe("Riz bis", "riz"));
        GenerationProperties cappedAtTwo = new GenerationProperties(null, null, 2, null, null, null, null);
        GenerationService cappedService = new GenerationService(
                pantryReader, recipeGenerator, new RecipeResponseValidator(), new PantryConsistencyChecker(cappedAtTwo),
                keyValidator, cappedAtTwo, profileService,
                new AllergenGuard(new AllergenMatcher(AllergenTable.parse(new StringReader(TABLE)))), recipeCorrector);

        assertThat(cappedService.generate(null)).isInstanceOf(GenerationOutcome.Success.class);
        assertThat(cappedService.generate(null)).isInstanceOf(GenerationOutcome.Success.class);
        assertFailure(cappedService.generate(null), GenerationError.SERVICE_UNAVAILABLE);

        verify(recipeCorrector, times(2)).correct(any(), any(), any());
    }
}
