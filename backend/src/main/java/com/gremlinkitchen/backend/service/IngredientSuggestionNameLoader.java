package com.gremlinkitchen.backend.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Reads the curated classpath list of ingredient names, isolating that I/O from the matching
 * logic of {@link IngredientSuggestionService}.
 */
@Component
class IngredientSuggestionNameLoader {

    private static final String SUGGESTIONS_FILE = "ingredient-suggestions.txt";

    List<String> load() {
        ClassPathResource resource = new ClassPathResource(SUGGESTIONS_FILE);
        if (!resource.exists()) {
            throw new IllegalStateException(
                    "Fichier de suggestions d'ingrédients introuvable dans le classpath : " + SUGGESTIONS_FILE);
        }
        try (InputStream in = resource.getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Lecture impossible de " + SUGGESTIONS_FILE, e);
        }
    }
}
