package com.gremlinkitchen.backend.repository;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import com.gremlinkitchen.backend.model.PantryIngredient;
import com.gremlinkitchen.backend.model.Unit;

@DataJpaTest
class PantryIngredientConstraintsTest {

    @Autowired
    private PantryIngredientRepository repository;

    @Test
    void acceptsValidIngredient() {
        assertThatCode(() -> save("Sarrasin", "1", Unit.KG)).doesNotThrowAnyException();
    }

    @Test
    void refusesDuplicateName() {
        save("Sarrasin", "1", Unit.KG);

        assertThatThrownBy(() -> save("Sarrasin", "2", Unit.G))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesZeroQuantity() {
        assertThatThrownBy(() -> save("Sel", "0", Unit.G))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesNegativeQuantity() {
        assertThatThrownBy(() -> save("Sel", "-1", Unit.G))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesMissingUnit() {
        assertThatThrownBy(() -> save("Sel", "1", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesMissingName() {
        assertThatThrownBy(() -> save(null, "1", Unit.G))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refusesMissingQuantity() {
        assertThatThrownBy(() -> repository.saveAndFlush(new PantryIngredient("Sel", null, Unit.G)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private void save(String name, String quantity, Unit unit) {
        repository.saveAndFlush(new PantryIngredient(name, new BigDecimal(quantity), unit));
    }
}
