package com.gremlinkitchen.backend.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.gremlinkitchen.backend.dto.IngredientRequest;
import com.gremlinkitchen.backend.dto.IngredientResponse;
import com.gremlinkitchen.backend.dto.PantryResponse;
import com.gremlinkitchen.backend.service.PantryService;

/**
 * Exposure of the pantry (read, create, update, delete) following the frozen API contract.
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
    }

    @CrossOrigin(origins = "http://localhost:4200")
    @PostMapping("/api/pantry/ingredients")
    IngredientResponse createIngredient(@RequestBody IngredientRequest request) {
        return pantryService.createIngredient(request);
    }

    /** The id is a string so a non-numeric one reaches the service and ends as a 404, not a 400. */
    @CrossOrigin(origins = "http://localhost:4200")
    @PutMapping("/api/pantry/ingredients/{id}")
    IngredientResponse updateIngredient(@PathVariable String id, @RequestBody(required = false) IngredientRequest request) {
        return pantryService.updateIngredient(id, request);
    }

    @CrossOrigin(origins = "http://localhost:4200")
    @DeleteMapping("/api/pantry/ingredients/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteIngredient(@PathVariable String id) {
        pantryService.deleteIngredient(id);
    }
}
