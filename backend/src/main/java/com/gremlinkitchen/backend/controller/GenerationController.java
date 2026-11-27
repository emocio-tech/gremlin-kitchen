package com.gremlinkitchen.backend.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.gremlinkitchen.backend.dto.ApiErrorResponse;
import com.gremlinkitchen.backend.dto.GenerateRecipesRequest;
import com.gremlinkitchen.backend.dto.GenerateRecipesResponse;
import com.gremlinkitchen.backend.errors.GenerationError;
import com.gremlinkitchen.backend.model.GenerationOutcome;
import com.gremlinkitchen.backend.service.GenerationService;

/**
 * {@code POST /api/recipes/generate}, conforming to {@code contract/openapi.yaml} v1.1.0
 * (200/400/422/502/503). The body is optional; its {@code craving} is passed to the service as received.
 * A 200 carries the recipes and, when there is something to report, the generation {@code notices}
 * (e.g. an allergen missing from the allergen table).
 */
@RestController
class GenerationController {

    private final GenerationService generationService;

    GenerationController(GenerationService generationService) {
        this.generationService = generationService;
    }

    @CrossOrigin(origins = "http://localhost:4200")
    @PostMapping("/api/recipes/generate")
    ResponseEntity<?> generateRecipes(@RequestBody(required = false) GenerateRecipesRequest request) {
        String craving = request == null ? null : request.craving();
        return switch (generationService.generate(craving)) {
            case GenerationOutcome.Success success ->
                    ResponseEntity.ok(new GenerateRecipesResponse(success.recipes(), success.notices()));
            case GenerationOutcome.Failure failure ->
                    ResponseEntity.status(failure.error().httpStatus())
                            .body(new ApiErrorResponse(failure.error().name(), failure.message()));
        };
    }

    /**
     * Unreadable body (invalid JSON, non-textual {@code craving}). Deliberately neither logs nor echoes
     * the exception: its message may quote the request body, i.e. the craving (FR-012).
     */
    @CrossOrigin(origins = "http://localhost:4200")
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiErrorResponse> handleUnreadableBody() {
        GenerationError error = GenerationError.INVALID_REQUEST;
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiErrorResponse(error.name(), error.defaultMessage()));
    }
}
