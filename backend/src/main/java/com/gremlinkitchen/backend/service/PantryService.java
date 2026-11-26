package com.gremlinkitchen.backend.service;

import java.math.BigDecimal;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gremlinkitchen.backend.dto.IngredientRequest;
import com.gremlinkitchen.backend.dto.IngredientResponse;
import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.model.PantryIngredient;
import com.gremlinkitchen.backend.model.Unit;
import com.gremlinkitchen.backend.repository.PantryIngredientRepository;

/**
 * Reads and modifies the user's pantry. Entry point meant to be injected by other features (e.g. recipe generation).
 */
@Service
public class PantryService {

    private static final int MAX_NAME_CODE_POINTS = 100;
    /** The storage column is {@code precision = 10, scale = 3}: at most 9999999.999. */
    private static final BigDecimal MAX_QUANTITY = new BigDecimal("9999999.999");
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

    @Transactional
    public IngredientResponse createIngredient(IngredientRequest request) {
        ValidIngredient valid = validate(request);
        requireNameAvailable(valid.name(), null);
        return toResponse(saveOrReportDuplicate(
                new PantryIngredient(valid.name(), valid.quantity(), valid.unit())));
    }

    /** The unknown-id check comes first, so a missing ingredient is reported even when the body is invalid. */
    @Transactional
    public IngredientResponse updateIngredient(String id, IngredientRequest request) {
        PantryIngredient ingredient = findOrThrow(id);
        ValidIngredient valid = validate(request);
        requireNameAvailable(valid.name(), ingredient);
        ingredient.update(valid.name(), valid.quantity(), valid.unit());
        return toResponse(saveOrReportDuplicate(ingredient));
    }

    @Transactional
    public void deleteIngredient(String id) {
        repository.delete(findOrThrow(id));
    }

    private PantryIngredient findOrThrow(String id) {
        try {
            return repository.findById(Long.valueOf(id))
                    .orElseThrow(() -> new IngredientNotFoundException("Unknown ingredient " + id));
        } catch (NumberFormatException exception) {
            throw new IngredientNotFoundException("Unknown ingredient " + id);
        }
    }

    private static ValidIngredient validate(IngredientRequest request) {
        if (request == null) {
            throw new InvalidIngredientException("Le corps de la requête est absent.");
        }
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty() || name.codePointCount(0, name.length()) > MAX_NAME_CODE_POINTS) {
            throw new InvalidIngredientException("Le nom doit contenir de 1 à 100 caractères.");
        }
        if (request.quantity() == null || request.quantity().signum() <= 0) {
            throw new InvalidIngredientException("La quantité doit être strictement positive.");
        }
        if (request.quantity().compareTo(MAX_QUANTITY) > 0) {
            throw new InvalidIngredientException("La quantité ne doit pas dépasser " + MAX_QUANTITY + ".");
        }
        if (request.unit() == null) {
            throw new InvalidIngredientException("L'unité est obligatoire.");
        }
        return new ValidIngredient(name, request.quantity(), request.unit());
    }

    private void requireNameAvailable(String name, PantryIngredient updated) {
        String key = IngredientNameNormalizer.key(name);
        boolean taken = updated == null
                ? repository.existsByNormalizedName(key)
                : repository.existsByNormalizedNameAndIdNot(key, updated.getId());
        if (taken) {
            throw new DuplicateIngredientException("Ingredient already in the pantry: " + name);
        }
    }

    private PantryIngredient saveOrReportDuplicate(PantryIngredient ingredient) {
        try {
            return repository.saveAndFlush(ingredient);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateIngredientException("Ingredient already in the pantry: " + ingredient.getName());
        }
    }

    private record ValidIngredient(String name, BigDecimal quantity, Unit unit) {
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
