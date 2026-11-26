package com.gremlinkitchen.backend.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

/**
 * Suggests ingredient names from the curated classpath list, independently of the pantry content.
 * The list is read once at startup; startup fails if the file is missing or invalid.
 */
@Service
public class IngredientSuggestionService {

    static final int MAX_SUGGESTIONS = 10;

    private static final String SUGGESTIONS_FILE = "ingredient-suggestions.txt";

    private record Candidate(String name, String key) {
    }

    private final List<Candidate> candidates;

    @Autowired
    public IngredientSuggestionService() {
        this(loadNames());
    }

    IngredientSuggestionService(List<String> names) {
        if (names.isEmpty()) {
            throw new IllegalStateException("La liste de suggestions d'ingrédients est vide.");
        }
        this.candidates = names.stream()
                .map(name -> new Candidate(name, IngredientNameNormalizer.key(name)))
                .toList();
    }

    /** Names starting with the query first, then names containing it, in list order, at most 10. */
    public List<String> suggest(String query) {
        String queryKey = IngredientNameNormalizer.key(query);
        List<String> prefixMatches = new ArrayList<>();
        List<String> containedMatches = new ArrayList<>();
        for (Candidate candidate : candidates) {
            if (candidate.key().startsWith(queryKey)) {
                prefixMatches.add(candidate.name());
            } else if (candidate.key().contains(queryKey)) {
                containedMatches.add(candidate.name());
            }
        }
        prefixMatches.addAll(containedMatches);
        return List.copyOf(prefixMatches.subList(0, Math.min(MAX_SUGGESTIONS, prefixMatches.size())));
    }

    private static List<String> loadNames() {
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
