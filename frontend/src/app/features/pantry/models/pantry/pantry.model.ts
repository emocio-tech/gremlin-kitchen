export type Unit = 'g' | 'kg' | 'ml' | 'l' | 'tsp' | 'tbsp' | 'unit';

export interface PantryIngredient {
  readonly name: string;
  readonly quantity: number;
  readonly unit: Unit;
}

export interface PantryResponse {
  readonly ingredients: readonly PantryIngredient[];
}

export type PantryStatus = 'loading' | 'loaded' | 'error';
