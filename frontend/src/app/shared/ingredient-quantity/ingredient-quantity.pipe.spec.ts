import { IngredientQuantityPipe } from './ingredient-quantity.pipe';

describe('IngredientQuantityPipe', () => {
  const pipe = new IngredientQuantityPipe();

  it('should format grams', () => {
    expect(pipe.transform({ name: 'Pâtes', quantity: 500, unit: 'g' })).toBe('500 g');
  });

  it('should format kilograms with a French decimal separator', () => {
    expect(pipe.transform({ name: 'Riz', quantity: 1.5, unit: 'kg' })).toBe('1,5 kg');
  });

  it('should format milliliters', () => {
    expect(pipe.transform({ name: 'Lait', quantity: 250, unit: 'ml' })).toBe('250 ml');
  });

  it('should format liters with an uppercase L', () => {
    expect(pipe.transform({ name: 'Lait', quantity: 1, unit: 'l' })).toBe('1 L');
  });

  it('should display only the number for the "unit" unit', () => {
    expect(pipe.transform({ name: 'Œufs', quantity: 12, unit: 'unit' })).toBe('12');
  });

  it('should label teaspoons "c. à café"', () => {
    expect(pipe.transform({ name: 'Sel', quantity: 2, unit: 'tsp' })).toBe('2 c. à café');
  });

  it('should label tablespoons "c. à soupe"', () => {
    expect(pipe.transform({ name: 'Huile', quantity: 10, unit: 'tbsp' })).toBe('10 c. à soupe');
  });
});
