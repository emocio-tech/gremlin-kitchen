package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import java.io.StringReader;
import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.gremlinkitchen.backend.dto.IngredientResponse;
import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.errors.GenerationError;
import com.gremlinkitchen.backend.model.GenerationOutcome;
import com.gremlinkitchen.backend.model.Unit;

/** FR-018 / SC-008 : un profil illisible bloque la génération (fail-closed) avant tout appel au modèle. */
class GenerationServiceProfileUnreadableTest {

    private static final String TABLE = """
            [lactose]
            alias: lactose | lait
            term: lait
            """;

    private final PantryReader pantryReader = mock(PantryReader.class);
    private final RecipeGenerator recipeGenerator = mock(RecipeGenerator.class);
    private final ProviderKeyValidator keyValidator = mock(ProviderKeyValidator.class);
    private final ProfileService profileService = mock(ProfileService.class);
    private final GenerationProperties properties = new GenerationProperties(null, null, null, null, null, null, null);

    /** Without a usable key the service answers 503 before reading the profile, which would hide what these tests check. */
    @BeforeEach
    void providerKeyIsAvailable() {
        given(keyValidator.isKeyAvailable()).willReturn(true);
    }

    @Test
    void returnsServiceUnavailableWithoutCallingTheGeneratorWhenTheProfileIsUnreadable() {
        given(pantryReader.read()).willReturn(new PantryResponse(
                List.of(new IngredientResponse("id", "œuf", BigDecimal.TEN, Unit.UNIT))));
        given(profileService.readProfile())
                .willThrow(new ProfileUnreadableException("illisible", new RuntimeException()));
        GenerationService service = new GenerationService(
                pantryReader, recipeGenerator, new RecipeResponseValidator(),
                new PantryConsistencyChecker(properties), keyValidator, properties, profileService,
                new AllergenGuard(new AllergenMatcher(AllergenTable.parse(new StringReader(TABLE)))),
                CorrectorStubs.recoveringNothing());

        GenerationOutcome outcome = service.generate(null);

        assertThat(outcome).isEqualTo(new GenerationOutcome.Failure(
                GenerationError.SERVICE_UNAVAILABLE, GenerationError.SERVICE_UNAVAILABLE.defaultMessage()));
        verifyNoInteractions(recipeGenerator);
    }

    @Test
    void returnsServiceUnavailableWithoutCallingTheGeneratorWhenReadingTheProfileFailsUnexpectedly() {
        given(pantryReader.read()).willReturn(new PantryResponse(
                List.of(new IngredientResponse("id", "œuf", BigDecimal.TEN, Unit.UNIT))));
        given(profileService.readProfile()).willThrow(new IllegalStateException("unexpected"));

        GenerationOutcome outcome = serviceWithTable().generate(null);

        assertThat(outcome).isEqualTo(new GenerationOutcome.Failure(
                GenerationError.SERVICE_UNAVAILABLE, GenerationError.SERVICE_UNAVAILABLE.defaultMessage()));
        verifyNoInteractions(recipeGenerator);
    }

    @Test
    void doesNotMaskProgrammingErrorsRaisedOutsideTheProfileRead() {
        given(pantryReader.read()).willThrow(new IllegalStateException("pantry bug"));

        assertThatThrownBy(() -> serviceWithTable().generate(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("pantry bug");
    }

    private GenerationService serviceWithTable() {
        return new GenerationService(
                pantryReader, recipeGenerator, new RecipeResponseValidator(),
                new PantryConsistencyChecker(properties), keyValidator, properties, profileService,
                new AllergenGuard(new AllergenMatcher(AllergenTable.parse(new StringReader(TABLE)))),
                CorrectorStubs.recoveringNothing());
    }
}
