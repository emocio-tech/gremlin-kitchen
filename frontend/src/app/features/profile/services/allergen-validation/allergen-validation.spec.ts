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
    expect(validateNewAllergen('🥜'.repeat(50), 0)).toBeNull();
    expect(validateNewAllergen('🥜'.repeat(51), 0)).not.toBeNull();
  });

  it('should ignore surrounding blanks when counting the length', () => {
    expect(validateNewAllergen(`  ${'a'.repeat(50)}  `, 0)).toBeNull();
  });

  it('should reject a new allergen once the list holds 20, and accept at 19', () => {
    expect(MAX_ALLERGENS).toBe(20);
    expect(validateNewAllergen('kiwi', 19)).toBeNull();
    expect(validateNewAllergen('kiwi', 20)).not.toBeNull();
  });
});
