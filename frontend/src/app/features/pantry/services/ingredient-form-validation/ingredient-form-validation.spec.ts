import type { IngredientDraft } from '../../models/pantry/pantry.model';
import { toWriteRequest, validateIngredientForm } from './ingredient-form-validation';

const VALID: IngredientDraft = { name: 'Tomates', quantity: 2, unit: 'kg' };

describe('validateIngredientForm', () => {
  it('returns no error for a valid draft', () => {
    expect(validateIngredientForm(VALID)).toEqual({});
  });

  it.each(['', '   ', '\t\n'])('rejects the empty name %j', (name) => {
    expect(validateIngredientForm({ ...VALID, name })).toEqual({
      name: "Indiquez le nom de l'ingrédient.",
    });
  });

  it('accepts a name of exactly 100 characters', () => {
    expect(validateIngredientForm({ ...VALID, name: 'a'.repeat(100) })).toEqual({});
  });

  it('rejects a name of 101 characters', () => {
    const errors = validateIngredientForm({ ...VALID, name: 'a'.repeat(101) });
    expect(errors.name).toContain('100');
    expect(errors.quantity).toBeUndefined();
  });

  it('counts code points, not UTF-16 units', () => {
    expect(validateIngredientForm({ ...VALID, name: '🍅'.repeat(100) })).toEqual({});
    expect(validateIngredientForm({ ...VALID, name: '🍅'.repeat(101) }).name).toContain('100');
  });

  it('ignores surrounding spaces when counting the length', () => {
    expect(validateIngredientForm({ ...VALID, name: `  ${'a'.repeat(100)}  ` })).toEqual({});
  });

  it.each([null, Number.NaN, Number.POSITIVE_INFINITY, 0, -1, -0.5])(
    'rejects the quantity %s',
    (quantity) => {
      expect(validateIngredientForm({ ...VALID, quantity })).toEqual({
        quantity: 'La quantité doit être un nombre supérieur à zéro.',
      });
    },
  );

  it('accepts a small positive decimal quantity', () => {
    expect(validateIngredientForm({ ...VALID, quantity: 0.25 })).toEqual({});
  });

  it('rejects a missing unit', () => {
    expect(validateIngredientForm({ ...VALID, unit: null })).toEqual({
      unit: 'Choisissez une unité.',
    });
  });

  it('reports one message per invalid field', () => {
    const errors = validateIngredientForm({ name: ' ', quantity: null, unit: null });
    expect(Object.keys(errors).sort()).toEqual(['name', 'quantity', 'unit']);
  });
});

describe('toWriteRequest', () => {
  it('trims the name and keeps quantity and unit', () => {
    expect(toWriteRequest({ name: '  Tomates ', quantity: 2, unit: 'kg' })).toEqual({
      name: 'Tomates',
      quantity: 2,
      unit: 'kg',
    });
  });
});
