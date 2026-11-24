package com.gremlinkitchen.backend.pantry;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only exposure of the pantry ({@code GET /api/pantry}) following the frozen API contract.
 */
@RestController
class PantryController {

    private final PantryService pantryService;

    PantryController(PantryService pantryService) {
        this.pantryService = pantryService;
    }

    @CrossOrigin(origins = "http://localhost:4200")
    @GetMapping("/api/pantry")
    PantryResponse readPantry() {
        return pantryService.readPantry();
    }}
