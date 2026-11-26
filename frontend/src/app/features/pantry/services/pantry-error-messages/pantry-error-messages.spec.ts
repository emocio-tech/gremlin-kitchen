import { describe, expect, it } from 'vitest';
import { messageFor } from '../../../../core/api/api-error-messages';
import { PANTRY_ERROR_MESSAGES } from './pantry-error-messages';

describe('PANTRY_ERROR_MESSAGES', () => {
  it.each([
    ['INGREDIENT_ALREADY_EXISTS', 'Cet ingrédient existe déjà dans votre garde-manger.'],
    ['INGREDIENT_NOT_FOUND', "Cet ingrédient n'existe plus."],
  ] as const)('overrides the common message of %s', (code, expected) => {
    expect(messageFor({ kind: 'CONTRACT', code }, PANTRY_ERROR_MESSAGES)).toBe(expected);
  });

  it('overrides INVALID_REQUEST with a pantry-specific message', () => {
    const message = messageFor({ kind: 'CONTRACT', code: 'INVALID_REQUEST' }, PANTRY_ERROR_MESSAGES);
    expect(message).toBe(PANTRY_ERROR_MESSAGES.INVALID_REQUEST);
    expect(message).not.toBe(messageFor({ kind: 'CONTRACT', code: 'INVALID_REQUEST' }));
  });

  it('falls back to the common message for other causes', () => {
    expect(messageFor({ kind: 'TIMEOUT' }, PANTRY_ERROR_MESSAGES)).toBe(
      messageFor({ kind: 'TIMEOUT' }),
    );
  });
});
