import { GenerationError } from '../../../../core/contract/recipe.models';

export const RECIPE_ERROR_MESSAGES: Readonly<Record<GenerationError, string>> = {
  GENERATION_IMPOSSIBLE:
    'Impossible de créer des recettes avec ce garde-manger. Réessayez dans un instant.',
  MODEL_RESPONSE_INVALID:
    "La réponse du générateur de recettes n'était pas exploitable. Réessayez.",
  SERVICE_UNAVAILABLE:
    'Le service est indisponible pour le moment. Réessayez dans quelques instants.',
  UNKNOWN: 'Une erreur est survenue. Réessayez.',
};
