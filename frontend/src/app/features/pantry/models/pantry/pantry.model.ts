import type { Unit } from '../../../../core/contract/recipe.models';

export interface PantryIngredient {
  readonly id: string;
  readonly name: string;
  readonly quantity: number;
  readonly unit: Unit;
}

export interface PantryResponse {
  readonly ingredients: readonly PantryIngredient[];
}

export type PantryStatus = 'loading' | 'loaded' | 'error';

/** Form input: may be invalid or incomplete. */
export interface IngredientDraft {
  name: string;
  quantity: number | null;
  unit: Unit | null;
}

export interface IngredientFormErrors {
  name?: string;
  quantity?: string;
  unit?: string;
}

export type SaveStatus = 'idle' | 'saving' | 'error';

/** Body of the create and update requests (no id: it lives in the URL or is generated server-side). */
export interface IngredientWriteRequest {
  readonly name: string;
  readonly quantity: number;
  readonly unit: Unit;
}

export interface IngredientSuggestions {
  readonly suggestions: readonly string[];
}
