package com.gremlinkitchen.backend.service;

import java.math.BigDecimal;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gremlinkitchen.backend.dto.IngredientResponse;
import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.model.PantryIngredient;
import com.gremlinkitchen.backend.repository.PantryIngredientRepository;

/**
 * Reads the user's pantry. Entry point meant to be injected by other features (e.g. recipe generation).
 */
@Service
public class PantryService {

    private static final Sort STABLE_ORDER = Sort.by(Sort.Direction.ASC, "id");

    private final PantryIngredientRepository repository;

    PantryService(PantryIngredientRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public PantryResponse readPantry() {
        return new PantryResponse(repository.findAll(STABLE_ORDER).stream()
                .map(PantryService::toResponse)
                .toList());
    }

    private static IngredientResponse toResponse(PantryIngredient ingredient) {
        return new IngredientResponse(
                String.valueOf(ingredient.getId()),
                ingredient.getName(),
                cleanQuantity(ingredient.getQuantity()),
                ingredient.getUnit());
    }

    /** Drops the storage scale so 500.000 is sent as 500 and 1.500 as 1.5 (never as 5E+2). */
    private static BigDecimal cleanQuantity(BigDecimal quantity) {
        BigDecimal stripped = quantity.stripTrailingZeros();
        return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
    }
}
