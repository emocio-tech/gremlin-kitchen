import { ApiError } from './api-error';
import { messageFor } from './api-error-messages';

const ALL_CAUSES: readonly ApiError[] = [
  { kind: 'CONTRACT', code: 'GENERATION_IMPOSSIBLE' },
  { kind: 'CONTRACT', code: 'MODEL_RESPONSE_INVALID' },
  { kind: 'CONTRACT', code: 'SERVICE_UNAVAILABLE' },
  { kind: 'UNREACHABLE' },
  { kind: 'TIMEOUT' },
  { kind: 'UNEXPECTED' },
];

describe('messageFor', () => {
  it('gives a non-empty message to every cause', () => {
    for (const error of ALL_CAUSES) {
      expect(messageFor(error).length).toBeGreaterThan(0);
    }
  });

  it('gives a distinct message to every cause', () => {
    const messages = ALL_CAUSES.map((error) => messageFor(error));

    expect(new Set(messages).size).toBe(ALL_CAUSES.length);
  });

  it('contains no technical detail', () => {
    for (const error of ALL_CAUSES) {
      expect(messageFor(error)).not.toMatch(
        /\d{3}|GENERATION_IMPOSSIBLE|MODEL_RESPONSE_INVALID|SERVICE_UNAVAILABLE/,
      );
    }
  });

  it('uses the override of the feature when provided for the cause', () => {
    const overrides = { UNREACHABLE: 'Message de la feature' };

    expect(messageFor({ kind: 'UNREACHABLE' }, overrides)).toBe('Message de la feature');
    expect(messageFor({ kind: 'TIMEOUT' }, overrides)).toBe(messageFor({ kind: 'TIMEOUT' }));
  });

  it('applies an override to a contract code', () => {
    const overrides = { GENERATION_IMPOSSIBLE: 'Autre texte' };

    expect(messageFor({ kind: 'CONTRACT', code: 'GENERATION_IMPOSSIBLE' }, overrides)).toBe(
      'Autre texte',
    );
  });
});
