import { ApiErrorCode } from '../contract/recipe.models';
import { ApiError } from './api-error';

export type ApiErrorCause = ApiErrorCode | 'UNREACHABLE' | 'TIMEOUT' | 'UNEXPECTED';

export type ApiErrorMessageOverrides = Readonly<Partial<Record<ApiErrorCause, string>>>;

export const API_ERROR_MESSAGES: Readonly<Record<ApiErrorCause, string>> = {
  GENERATION_IMPOSSIBLE:
    'Impossible de créer des recettes avec ce garde-manger. Réessayez dans un instant.',
  MODEL_RESPONSE_INVALID:
    "La réponse du générateur de recettes n'était pas exploitable. Réessayez.",
  SERVICE_UNAVAILABLE:
    'Le service est indisponible pour le moment. Réessayez dans quelques instants.',
  INVALID_REQUEST: 'Les informations saisies ne sont pas valides. Vérifiez-les, puis réessayez.',
  INGREDIENT_NOT_FOUND: "Cet élément n'existe plus.",
  INGREDIENT_ALREADY_EXISTS: 'Cet élément existe déjà.',
  UNREACHABLE: 'Le service est injoignable. Vérifiez que le serveur est lancé, puis réessayez.',
  TIMEOUT: 'Le délai est dépassé. Réessayez.',
  UNEXPECTED: 'Une erreur est survenue. Réessayez.',
};

function causeOf(error: ApiError): ApiErrorCause {
  return error.kind === 'CONTRACT' && error.code ? error.code : toFallbackCause(error);
}

function toFallbackCause(error: ApiError): ApiErrorCause {
  return error.kind === 'UNREACHABLE' || error.kind === 'TIMEOUT' ? error.kind : 'UNEXPECTED';
}

/** French message for an error; a feature may replace the common message of any cause. */
export function messageFor(error: ApiError, overrides?: ApiErrorMessageOverrides): string {
  const cause = causeOf(error);
  return overrides?.[cause] ?? API_ERROR_MESSAGES[cause];
}
