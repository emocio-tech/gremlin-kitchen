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
  /** Messages informatifs facultatifs, à afficher tels que reçus. */
  readonly notices?: readonly string[];
}

/** Résultat d'une génération côté client : `notices` vaut `[]` quand la réponse n'en porte pas. */
export interface GenerationResult {
  readonly recipes: readonly Recipe[];
  readonly notices: readonly string[];
}

/** Codes returned by the recipe generation endpoint. */
export type RecipeApiErrorCode =
  'GENERATION_IMPOSSIBLE' | 'MODEL_RESPONSE_INVALID' | 'SERVICE_UNAVAILABLE';

export type ApiErrorCode =
  RecipeApiErrorCode | 'INVALID_REQUEST' | 'INGREDIENT_NOT_FOUND' | 'INGREDIENT_ALREADY_EXISTS';

/** Maximum craving length, counted in Unicode code points (openapi.yaml `maxLength`). */
export const CRAVING_MAX_LENGTH = 200;

/** Request body of the generate endpoint; an absent `craving` means no craving. */
export interface GenerateRecipesRequest {
  readonly craving?: string;
}

/**
 * `INVALID_REQUEST` = 400 on the generate endpoint (craving too long or body unreadable).
 * `UNKNOWN` = non-conforming response or unexpected failure (generic message).
 */
export type GenerationError = RecipeApiErrorCode | 'INVALID_REQUEST' | 'UNKNOWN';

export type GenerationStatus = 'idle' | 'loading' | 'success' | 'error';
