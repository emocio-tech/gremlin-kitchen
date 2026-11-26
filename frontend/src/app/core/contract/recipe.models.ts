export type Unit = 'g' | 'kg' | 'ml' | 'l' | 'tsp' | 'tbsp' | 'unit';

export interface Ingredient {
  readonly name: string;
  readonly quantity: number;
  readonly unit: Unit;
}

export interface Recipe {
  readonly title: string;
  readonly servings: number;
  readonly prepTimeMinutes: number;
  readonly cookTimeMinutes: number;
  readonly ingredients: readonly Ingredient[];
  readonly steps: readonly string[];
}

export interface GenerateRecipesResponse {
  readonly recipes: readonly Recipe[];
}

/** Codes returned by the recipe generation endpoint. */
export type RecipeApiErrorCode =
  | 'GENERATION_IMPOSSIBLE'
  | 'MODEL_RESPONSE_INVALID'
  | 'SERVICE_UNAVAILABLE';

export type ApiErrorCode =
  | RecipeApiErrorCode
  | 'INVALID_REQUEST'
  | 'INGREDIENT_NOT_FOUND'
  | 'INGREDIENT_ALREADY_EXISTS';

/** `UNKNOWN` = non-conforming response or unexpected failure (generic message). */
export type GenerationError = RecipeApiErrorCode | 'UNKNOWN';

export type GenerationStatus = 'idle' | 'loading' | 'success' | 'error';
