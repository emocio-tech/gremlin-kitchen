package com.gremlinkitchen.backend.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import com.gremlinkitchen.backend.dto.ApiErrorResponse;
import com.gremlinkitchen.backend.dto.GenerateRecipesResponse;
import com.gremlinkitchen.backend.model.GenerationOutcome;
import com.gremlinkitchen.backend.service.GenerationService;

/**
 * {@code POST /api/recipes/generate}, conforming to {@code contract/openapi.yaml} v1.0.0
 * (200/422/502/503).
 */
@RestController
class GenerationController {

    private final GenerationService generationService;

    GenerationController(GenerationService generationService) {
        this.generationService = generationService;
    }

    @CrossOrigin(origins = "http://localhost:4200")
    @PostMapping("/api/recipes/generate")
    ResponseEntity<?> generateRecipes() {
        return switch (generationService.generate()) {
            case GenerationOutcome.Success success ->
                    ResponseEntity.ok(new GenerateRecipesResponse(success.recipes()));
            case GenerationOutcome.Failure failure ->
                    ResponseEntity.status(failure.error().httpStatus())
                            .body(new ApiErrorResponse(failure.error().name(), failure.message()));
        };
    }
}
