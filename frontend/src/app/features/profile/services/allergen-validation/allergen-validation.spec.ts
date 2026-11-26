import { MAX_ALLERGENS, MAX_ALLERGEN_LENGTH, validateNewAllergen } from './allergen-validation';

describe('validateNewAllergen', () => {
  it('should accept a regular name', () => {
    expect(validateNewAllergen('arachide', 0)).toBeNull();
  });

  it('should reject an empty or blank name', () => {
    expect(validateNewAllergen('', 0)).not.toBeNull();
    expect(validateNewAllergen('   ', 0)).not.toBeNull();
  });

  it('should accept exactly 50 characters and reject 51, counted in Unicode code points', () => {
    expect(MAX_ALLERGEN_LENGTH).toBe(50);
    expect(validateNewAllergen('a'.repeat(50), 0)).toBeNull();
    expect(validateNewAllergen('a'.repeat(51), 0)).not.toBeNull();
    expect(validateNewAllergen('🥜a'.repeat(25), 0)).toBeNull();
    expect(validateNewAllergen(`${'🥜a'.repeat(25)}a`, 0)).not.toBeNull();
  });

  it('should ignore surrounding blanks when counting the length', () => {
    expect(validateNewAllergen(`  ${'a'.repeat(50)}  `, 0)).toBeNull();
  });

  it('should reject a new allergen once the list holds 20, and accept at 19', () => {
    expect(MAX_ALLERGENS).toBe(20);
    expect(validateNewAllergen('kiwi', 19)).toBeNull();
    expect(validateNewAllergen('kiwi', 20)).not.toBeNull();
  });

  it('should reject a name without any Latin letter or digit once normalised like the server', () => {
    for (const name of ['!!', '花生', '🥜', 'ø', '  ??  ']) {
      const message = validateNewAllergen(name, 0);
      expect(message, name).not.toBeNull();
      expect(message).toContain('alphabet latin');
    }
  });

  it('should accept names that keep at least one Latin letter or digit after normalisation', () => {
    for (const name of ['Fruits à coque', 'Œuf', 'arachide', 'Ça', '7up', '🥜 noix']) {
      expect(validateNewAllergen(name, 0), name).toBeNull();
    }
  });

  it('should keep the blank message for a blank name', () => {
    expect(validateNewAllergen('  ', 0)).toBe("Saisissez le nom d'un allergène.");
  });
});
