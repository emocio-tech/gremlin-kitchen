package com.gremlinkitchen.backend.controller;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.gremlinkitchen.backend.dto.IngredientSuggestionsResponse;
import com.gremlinkitchen.backend.service.IngredientSuggestionService;
import com.gremlinkitchen.backend.service.InvalidIngredientException;

/**
 * Autocomplete suggestions ({@code GET /api/pantry/ingredients/suggestions}) following the API contract.
 */
@RestController
class IngredientSuggestionController {

    private static final int MAX_QUERY_LENGTH = 60;

    private final IngredientSuggestionService suggestionService;

    IngredientSuggestionController(IngredientSuggestionService suggestionService) {
        this.suggestionService = suggestionService;
    }

    @CrossOrigin(origins = "http://localhost:4200")
    @GetMapping("/api/pantry/ingredients/suggestions")
    IngredientSuggestionsResponse suggest(@RequestParam(required = false) String query) {
        if (query == null || query.isBlank() || query.codePointCount(0, query.length()) > MAX_QUERY_LENGTH) {
            throw new InvalidIngredientException("La saisie doit contenir de 1 à 60 caractères.");
        }
        return new IngredientSuggestionsResponse(suggestionService.suggest(query));
    }
}
