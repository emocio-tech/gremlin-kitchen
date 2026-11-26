import { GenerationError } from '../../../../core/contract/recipe.models';

export const RECIPE_ERROR_MESSAGES: Readonly<Record<GenerationError, string>> = {
  GENERATION_IMPOSSIBLE: "Aucune recette n'a pu être proposée.",
  INVALID_REQUEST: 'Votre envie est trop longue ou invalide : raccourcissez-la puis réessayez.',
  MODEL_RESPONSE_INVALID:
    "La réponse du générateur de recettes n'était pas exploitable. Réessayez.",
  SERVICE_UNAVAILABLE:
    'Le service est indisponible pour le moment. Réessayez dans quelques instants.',
  UNKNOWN: 'Une erreur est survenue. Réessayez.',
};
