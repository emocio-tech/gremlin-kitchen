import { Pipe, PipeTransform } from '@angular/core';
import { PantryIngredient, Unit } from '../../models/pantry/pantry.model';

const UNIT_LABELS: Readonly<Record<Unit, string>> = {
  g: 'g',
  kg: 'kg',
  ml: 'ml',
  l: 'L',
  tsp: 'c. à café',
  tbsp: 'c. à soupe',
  unit: '',
};

const NUMBER_FORMAT = new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 3 });

/** Formats an ingredient quantity with its French unit label (e.g. "1,5 kg", "6"). */
@Pipe({ name: 'ingredientQuantity' })
export class IngredientQuantityPipe implements PipeTransform {
  transform(ingredient: PantryIngredient): string {
    const label = UNIT_LABELS[ingredient.unit];
    const quantity = NUMBER_FORMAT.format(ingredient.quantity);
    return label ? `${quantity} ${label}` : quantity;
  }
}
