package com.gremlinkitchen.backend.generation;

import org.springframework.stereotype.Component;

import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.generation.spi.PantryReader;
import com.gremlinkitchen.backend.service.PantryService;

/**
 * Real {@link PantryReader}, backed by the feature 003 {@link PantryService}. Feature 003 is
 * already delivered on this branch, so this adapter is the final implementation (tasks.md T021 and
 * T044 collapse into this single class: no placeholder/hard-coded pantry is needed).
 */
@Component
class PantryReaderAdapter implements PantryReader {

    private final PantryService pantryService;

    PantryReaderAdapter(PantryService pantryService) {
        this.pantryService = pantryService;
    }

    @Override
    public PantryResponse read() {
        return pantryService.readPantry();
    }
}
