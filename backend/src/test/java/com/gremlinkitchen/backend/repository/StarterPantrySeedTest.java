package com.gremlinkitchen.backend.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import com.gremlinkitchen.backend.model.PantryIngredient;

@DataJpaTest
class StarterPantrySeedTest {

    private static final Set<String> REFERENCE_INGREDIENTS = Set.of(
            "Farine de blé", "Œufs", "Tomates", "Pommes", "Sel", "Huile d’olive", "Sucre");

    @Autowired
    private PantryIngredientRepository repository;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void loadsBetween35And45Ingredients() {
        assertThat(repository.count()).isBetween(35L, 45L);
    }

    @Test
    void everyIngredientHasUniqueNamePositiveQuantityAndUnit() {
        List<PantryIngredient> ingredients = repository.findAll();

        Set<String> distinctNames = ingredients.stream()
                .map(PantryIngredient::getName)
                .collect(Collectors.toSet());

        assertThat(distinctNames).hasSameSizeAs(ingredients);
        assertThat(ingredients).allSatisfy(ingredient -> {
            assertThat(ingredient.getQuantity()).isGreaterThan(BigDecimal.ZERO);
            assertThat(ingredient.getUnit()).isNotNull();
        });
    }

    @Test
    void containsAtLeastOneReferenceIngredientPerCategory() {
        Set<String> names = repository.findAll().stream()
                .map(PantryIngredient::getName)
                .collect(Collectors.toSet());

        assertThat(names).containsAll(REFERENCE_INGREDIENTS);
        assertThat(names).contains("Crème fraîche");
    }

    @Test
    void rerunningSeedScriptDoesNotChangeRowCount() {
        long countBefore = repository.count();

        new ResourceDatabasePopulator(new ClassPathResource("data.sql")).execute(dataSource);

        assertThat(repository.count()).isEqualTo(countBefore);
    }

    @Test
    void rerunningSeedScriptRestoresExactlyTheStarterSetAfterModifications() {
        List<String> starterSnapshot = snapshot();

        jdbcTemplate.update("UPDATE pantry_ingredient SET quantity = 999, unit = 'L' WHERE name = 'Pâtes'");
        jdbcTemplate.update("DELETE FROM pantry_ingredient WHERE name = 'Sel'");
        jdbcTemplate.update(
                "INSERT INTO pantry_ingredient (name, normalized_name, quantity, unit) VALUES ('Extra', 'extra', 1, 'G')");
        assertThat(snapshot()).isNotEqualTo(starterSnapshot);

        new ResourceDatabasePopulator(new ClassPathResource("data.sql")).execute(dataSource);

        assertThat(snapshot()).isEqualTo(starterSnapshot);
    }

    private List<String> snapshot() {
        return jdbcTemplate.queryForList(
                "SELECT name || '|' || quantity || '|' || unit FROM pantry_ingredient ORDER BY name",
                String.class);
    }
}
