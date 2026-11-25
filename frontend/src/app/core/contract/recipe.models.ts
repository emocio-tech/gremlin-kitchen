import type { Unit } from '../../features/pantry/models/pantry/pantry.model';

export type { Unit };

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

export type ApiErrorCode = 'GENERATION_IMPOSSIBLE' | 'MODEL_RESPONSE_INVALID' | 'SERVICE_UNAVAILABLE';

/** `UNKNOWN` = non-conforming response or unexpected failure (generic message). */
export type GenerationError = ApiErrorCode | 'UNKNOWN';

export type GenerationStatus = 'idle' | 'loading' | 'success' | 'error';
