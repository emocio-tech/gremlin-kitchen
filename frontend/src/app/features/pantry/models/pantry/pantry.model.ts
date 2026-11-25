import type { Unit } from '../../../../core/contract/recipe.models';

export interface PantryIngredient {
  readonly name: string;
  readonly quantity: number;
  readonly unit: Unit;
}

export interface PantryResponse {
  readonly ingredients: readonly PantryIngredient[];
}

export type PantryStatus = 'loading' | 'loaded' | 'error';
