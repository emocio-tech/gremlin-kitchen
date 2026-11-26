import { describe, expect, it } from 'vitest';
import { GenerationError } from '../../../../core/contract/recipe.models';
import { RECIPE_ERROR_MESSAGES } from './recipe-error-messages';

const ALL_ERRORS: GenerationError[] = [
  'GENERATION_IMPOSSIBLE',
  'MODEL_RESPONSE_INVALID',
  'SERVICE_UNAVAILABLE',
  'INVALID_REQUEST',
  'UNKNOWN',
];

describe('RECIPE_ERROR_MESSAGES', () => {
  it('has exactly the five expected keys', () => {
    expect(Object.keys(RECIPE_ERROR_MESSAGES).sort()).toEqual([...ALL_ERRORS].sort());
  });

  it('has a non-empty message for every error', () => {
    for (const error of ALL_ERRORS) {
      expect(RECIPE_ERROR_MESSAGES[error].trim().length).toBeGreaterThan(0);
    }
  });

  it('has pairwise distinct messages', () => {
    const messages = ALL_ERRORS.map((error) => RECIPE_ERROR_MESSAGES[error]);
    expect(new Set(messages).size).toBe(ALL_ERRORS.length);
  });

  it('uses the exact French texts', () => {
    expect(RECIPE_ERROR_MESSAGES.GENERATION_IMPOSSIBLE).toBe("Aucune recette n'a pu être proposée.");
    expect(RECIPE_ERROR_MESSAGES.INVALID_REQUEST).toBe(
      'Votre envie est trop longue ou invalide : raccourcissez-la puis réessayez.',
    );
    expect(RECIPE_ERROR_MESSAGES.MODEL_RESPONSE_INVALID).toBe(
      "La réponse du générateur de recettes n'était pas exploitable. Réessayez.",
    );
    expect(RECIPE_ERROR_MESSAGES.SERVICE_UNAVAILABLE).toBe(
      'Le service est indisponible pour le moment. Réessayez dans quelques instants.',
    );
    expect(RECIPE_ERROR_MESSAGES.UNKNOWN).toBe('Une erreur est survenue. Réessayez.');
  });
});
