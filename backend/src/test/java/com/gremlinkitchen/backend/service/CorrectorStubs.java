package com.gremlinkitchen.backend.service;

import java.util.List;

import com.gremlinkitchen.backend.model.RawCorrectionResult;

/** Test stubs of {@link RecipeCorrector} for tests that do not exercise the correction (feature 016). */
final class CorrectorStubs {

    private CorrectorStubs() {
    }

    /** A corrector that always recovers nothing, like a real one that could repair no recipe. */
    static RecipeCorrector recoveringNothing() {
        return (rejectedRecipes, pantry, context) -> new RawCorrectionResult.Success(List.of());
    }
}
