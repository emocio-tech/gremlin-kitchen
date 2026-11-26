import { ApiErrorMessageOverrides } from '../../../../core/api/api-error-messages';

export const PANTRY_ERROR_MESSAGES: ApiErrorMessageOverrides = {
  INGREDIENT_ALREADY_EXISTS: 'Cet ingrédient existe déjà dans votre garde-manger.',
  INGREDIENT_NOT_FOUND: "Cet ingrédient n'existe plus.",
  INVALID_REQUEST: "Les informations de l'ingrédient ne sont pas valides. Vérifiez-les, puis réessayez.",
};
