import type {
  IngredientDraft,
  IngredientFormErrors,
  IngredientWriteRequest,
} from '../../models/pantry/pantry.model';

const NAME_MAX_LENGTH = 100;

/** Validates a draft, returning one French message per invalid field ({} when valid). */
export function validateIngredientForm(draft: IngredientDraft): IngredientFormErrors {
  const errors: IngredientFormErrors = {};
  const name = draft.name.trim();
  if (name.length === 0) {
    errors.name = "Indiquez le nom de l'ingrédient.";
  } else if ([...name].length > NAME_MAX_LENGTH) {
    errors.name = `Le nom ne doit pas dépasser ${NAME_MAX_LENGTH} caractères.`;
  }
  if (draft.quantity === null || !Number.isFinite(draft.quantity) || draft.quantity <= 0) {
    errors.quantity = 'La quantité doit être un nombre supérieur à zéro.';
  }
  if (draft.unit === null) {
    errors.unit = 'Choisissez une unité.';
  }
  return errors;
}

/** Builds the write request from a draft that passed {@link validateIngredientForm}. */
export function toWriteRequest(draft: IngredientDraft): IngredientWriteRequest {
  return { name: draft.name.trim(), quantity: draft.quantity as number, unit: draft.unit! };
}
