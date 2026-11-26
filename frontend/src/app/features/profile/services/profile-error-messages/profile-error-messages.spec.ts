import { messageFor } from '../../../../core/api/api-error-messages';
import { PROFILE_ERROR_MESSAGES } from './profile-error-messages';

describe('PROFILE_ERROR_MESSAGES', () => {
  it('should describe an invalid request in terms of allergens and the limits', () => {
    const message = messageFor(
      { kind: 'CONTRACT', code: 'INVALID_REQUEST' },
      PROFILE_ERROR_MESSAGES,
    );

    expect(message).toContain('allergènes');
    expect(message).toContain('20');
    expect(message).toContain('50');
  });

  it('should fall back to the common messages for the other causes', () => {
    expect(messageFor({ kind: 'UNREACHABLE' }, PROFILE_ERROR_MESSAGES)).toBe(
      messageFor({ kind: 'UNREACHABLE' }),
    );
  });
});
