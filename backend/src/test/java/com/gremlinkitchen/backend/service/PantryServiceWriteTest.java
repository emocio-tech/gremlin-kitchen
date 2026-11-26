package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.gremlinkitchen.backend.dto.IngredientRequest;
import com.gremlinkitchen.backend.dto.IngredientResponse;
import com.gremlinkitchen.backend.model.Unit;

/** Write rules of the pantry; each test rolls back, on an in-memory database isolated from ./data. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:pantry-service-write-test;DB_CLOSE_DELAY=-1")
@Transactional
class PantryServiceWriteTest {

    private static final BigDecimal HALF = new BigDecimal("0.5");

    @Autowired
    private PantryService service;

    @Autowired
    private PantryReader pantryReader;

    // --- creation ---

    @Test
    void createStoresTrimmedNameWithTypedCase() {
        IngredientResponse created = service.createIngredient(new IngredientRequest("  Crème de Coco  ", HALF, Unit.L));

        assertThat(created.id()).isNotBlank();
        assertThat(created.name()).isEqualTo("Crème de Coco");
        assertThat(created.quantity()).isEqualByComparingTo(HALF);
        assertThat(created.unit()).isEqualTo(Unit.L);
        assertThat(names()).contains("Crème de Coco");
    }

    @Test
    void createRejectsNullOrBlankName() {
        assertInvalidCreation(new IngredientRequest(null, HALF, Unit.G));
        assertInvalidCreation(new IngredientRequest("", HALF, Unit.G));
        assertInvalidCreation(new IngredientRequest("   ", HALF, Unit.G));
    }

    @Test
    void createRejectsNameLongerThan100CodePoints() {
        assertInvalidCreation(new IngredientRequest("a".repeat(101), HALF, Unit.G));
    }

    @Test
    void createAcceptsNameOfExactly100CodePoints() {
        String hundredLetters = "é".repeat(100);

        IngredientResponse created = service.createIngredient(new IngredientRequest(hundredLetters, HALF, Unit.G));

        assertThat(created.name()).isEqualTo(hundredLetters);
    }

    @Test
    void createAcceptsNameOfExactly100CodePointsOutsideTheBasicPlane() {
        String hundredEmojis = "😀".repeat(100);

        IngredientResponse created = service.createIngredient(new IngredientRequest(hundredEmojis, HALF, Unit.G));

        assertThat(created.name()).isEqualTo(hundredEmojis);
    }

    @Test
    void createRejectsNullZeroOrNegativeQuantity() {
        assertInvalidCreation(new IngredientRequest("Sel fin", null, Unit.G));
        assertInvalidCreation(new IngredientRequest("Sel fin", BigDecimal.ZERO, Unit.G));
        assertInvalidCreation(new IngredientRequest("Sel fin", new BigDecimal("-1"), Unit.G));
    }

    /** The storage column is precision=10, scale=3: at most 9999999.999. */
    @Test
    void createAcceptsQuantityAtTheColumnCapacityLimit() {
        IngredientResponse created = service.createIngredient(
                new IngredientRequest("Farine en gros sac", new BigDecimal("9999999.999"), Unit.KG));

        assertThat(created.quantity()).isEqualByComparingTo("9999999.999");
    }

    @Test
    void createRejectsQuantityJustAboveTheColumnCapacityLimitWithAnExplicitValidationError() {
        assertThatThrownBy(() -> service.createIngredient(
                new IngredientRequest("Farine en gros sac", new BigDecimal("10000000.000"), Unit.KG)))
                .isInstanceOf(InvalidIngredientException.class);
    }

    @Test
    void createRejectsNullUnit() {
        assertInvalidCreation(new IngredientRequest("Sel fin", HALF, null));
    }

    @Test
    void createRejectsNullRequest() {
        assertThatThrownBy(() -> service.createIngredient(null)).isInstanceOf(InvalidIngredientException.class);
    }

    @Test
    void createRejectsDuplicateByNormalizedKey() {
        service.createIngredient(new IngredientRequest("Œufs de caille", new BigDecimal("6"), Unit.UNIT));

        assertThatThrownBy(() -> service.createIngredient(new IngredientRequest(" oeufs de caille ", HALF, Unit.UNIT)))
                .isInstanceOf(DuplicateIngredientException.class);
    }

    @Test
    void failedCreationLeavesPantryUnchanged() {
        int before = names().size();

        assertInvalidCreation(new IngredientRequest("", HALF, Unit.G));

        assertThat(names()).hasSize(before);
    }

    // --- update ---

    @Test
    void updateChangesAllFields() {
        IngredientResponse created = service.createIngredient(new IngredientRequest("Lait d'amande", HALF, Unit.L));

        IngredientResponse updated = service.updateIngredient(created.id(),
                new IngredientRequest("  Lait d'avoine ", new BigDecimal("2"), Unit.ML));

        assertThat(updated.id()).isEqualTo(created.id());
        assertThat(updated.name()).isEqualTo("Lait d'avoine");
        assertThat(updated.quantity()).isEqualByComparingTo("2");
        assertThat(updated.unit()).isEqualTo(Unit.ML);
        assertThat(names()).contains("Lait d'avoine").doesNotContain("Lait d'amande");
    }

    @Test
    void updateAcceptsUnchangedNameOfTheSameIngredient() {
        IngredientResponse created = service.createIngredient(new IngredientRequest("Lait d'amande", HALF, Unit.L));

        IngredientResponse updated = service.updateIngredient(created.id(),
                new IngredientRequest("LAIT D'AMANDE", new BigDecimal("3"), Unit.L));

        assertThat(updated.name()).isEqualTo("LAIT D'AMANDE");
        assertThat(updated.quantity()).isEqualByComparingTo("3");
    }

    @Test
    void updateRejectsNameCarriedByAnotherIngredient() {
        service.createIngredient(new IngredientRequest("Beurre de karité", HALF, Unit.KG));
        IngredientResponse other = service.createIngredient(new IngredientRequest("Margarine bio", HALF, Unit.KG));

        assertThatThrownBy(() -> service.updateIngredient(other.id(), new IngredientRequest("beurre de KARITE", HALF, Unit.KG)))
                .isInstanceOf(DuplicateIngredientException.class);
    }

    @Test
    void updateRejectsInvalidValues() {
        IngredientResponse created = service.createIngredient(new IngredientRequest("Lait d'amande", HALF, Unit.L));

        assertThatThrownBy(() -> service.updateIngredient(created.id(), new IngredientRequest(" ", HALF, Unit.L)))
                .isInstanceOf(InvalidIngredientException.class);
        assertThatThrownBy(() -> service.updateIngredient(created.id(),
                new IngredientRequest("Lait d'amande", BigDecimal.ZERO, Unit.L))).isInstanceOf(InvalidIngredientException.class);
        assertThatThrownBy(() -> service.updateIngredient(created.id(), new IngredientRequest("Lait d'amande", HALF, null)))
                .isInstanceOf(InvalidIngredientException.class);
    }

    @Test
    void updateOfUnknownOrNonNumericIdIsNotFoundBeforeBodyValidation() {
        IngredientRequest invalidBody = new IngredientRequest("", BigDecimal.ZERO, null);

        assertThatThrownBy(() -> service.updateIngredient("999999999", invalidBody))
                .isInstanceOf(IngredientNotFoundException.class);
        assertThatThrownBy(() -> service.updateIngredient("abc", invalidBody))
                .isInstanceOf(IngredientNotFoundException.class);
    }

    // --- deletion ---

    @Test
    void deleteRemovesIngredientFromPantryAndFromWhatGenerationReads() {
        IngredientResponse created = service.createIngredient(new IngredientRequest("Safran du Tarn", HALF, Unit.G));
        assertThat(pantryReader.read().ingredients()).extracting(IngredientResponse::name).contains("Safran du Tarn");

        service.deleteIngredient(created.id());

        assertThat(names()).doesNotContain("Safran du Tarn");
        assertThat(pantryReader.read().ingredients()).extracting(IngredientResponse::name).doesNotContain("Safran du Tarn");
    }

    @Test
    void deleteOfUnknownAlreadyDeletedOrNonNumericIdIsNotFound() {
        IngredientResponse created = service.createIngredient(new IngredientRequest("Safran du Tarn", HALF, Unit.G));
        service.deleteIngredient(created.id());

        assertThatThrownBy(() -> service.deleteIngredient(created.id())).isInstanceOf(IngredientNotFoundException.class);
        assertThatThrownBy(() -> service.deleteIngredient("999999999")).isInstanceOf(IngredientNotFoundException.class);
        assertThatThrownBy(() -> service.deleteIngredient("abc")).isInstanceOf(IngredientNotFoundException.class);
    }

    private void assertInvalidCreation(IngredientRequest request) {
        assertThatThrownBy(() -> service.createIngredient(request)).isInstanceOf(InvalidIngredientException.class);
    }

    private java.util.List<String> names() {
        return service.readPantry().ingredients().stream().map(IngredientResponse::name).toList();
    }
}
