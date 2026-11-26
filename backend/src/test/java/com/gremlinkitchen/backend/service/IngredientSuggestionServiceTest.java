package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

class IngredientSuggestionServiceTest {

    private static final String SUGGESTIONS_FILE = "/ingredient-suggestions.txt";

    private final IngredientSuggestionService service = new IngredientSuggestionService(
            List.of("Œufs", "Crème fraîche", "Tomate", "Tomate cerise", "Sauce tomate", "Pomme de terre"));

    @Test
    void ignoresCaseAccentsAndLigature() {
        assertThat(service.suggest("oeuf")).containsExactly("Œufs");
        assertThat(service.suggest("ŒUFS")).containsExactly("Œufs");
        assertThat(service.suggest("creme")).containsExactly("Crème fraîche");
        assertThat(service.suggest("  CRÈME ")).containsExactly("Crème fraîche");
    }

    @Test
    void putsPrefixMatchesBeforeContainedMatchesKeepingFileOrder() {
        assertThat(service.suggest("tomate")).containsExactly("Tomate", "Tomate cerise", "Sauce tomate");
    }

    @Test
    void returnsAtMostTenSuggestions() {
        List<String> names = IntStream.rangeClosed(1, 15).mapToObj(i -> "Poivron " + i).toList();

        assertThat(new IngredientSuggestionService(names).suggest("poivron")).hasSize(10)
                .startsWith("Poivron 1", "Poivron 2");
    }

    @Test
    void returnsEmptyListWhenNothingMatches() {
        assertThat(service.suggest("zzz")).isEmpty();
    }

    @Test
    void curatedFileFindsEggsAndCreamFromAccentlessInput() {
        IngredientSuggestionService real = new IngredientSuggestionService(new IngredientSuggestionNameLoader());

        assertThat(real.suggest("oeuf")).contains("Œufs");
        assertThat(real.suggest("creme")).contains("Crème fraîche");
    }

    @Test
    void curatedFileIsValid() throws IOException {
        List<String> lines = readSuggestionsFile();

        assertThat(lines).isNotEmpty();
        assertThat(lines.size()).isBetween(150, 500);
        assertThat(lines).noneMatch(String::isBlank);
        assertThat(lines).allSatisfy(name -> assertThat(name.codePointCount(0, name.length())).isLessThanOrEqualTo(100));
        Set<String> keys = new HashSet<>();
        lines.forEach(name -> assertThat(keys.add(IngredientNameNormalizer.key(name)))
                .as("duplicate key for %s", name).isTrue());
        assertThat(lines).contains("Œufs", "Crème fraîche");
    }

    @Test
    void rejectsEmptyNameList() {
        assertThatThrownBy(() -> new IngredientSuggestionService(List.of()))
                .isInstanceOf(IllegalStateException.class);
    }

    private static List<String> readSuggestionsFile() throws IOException {
        try (InputStream in = IngredientSuggestionServiceTest.class.getResourceAsStream(SUGGESTIONS_FILE)) {
            assertThat(in).as("classpath file %s", SUGGESTIONS_FILE).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        }
    }
}
