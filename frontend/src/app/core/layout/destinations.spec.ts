import { DESTINATIONS } from './destinations';

describe('DESTINATIONS', () => {
  it('lists pantry, profile and recipes in that order', () => {
    expect(DESTINATIONS).toEqual([
      { label: 'Garde-manger', path: 'pantry' },
      { label: 'Profil', path: 'profile' },
      { label: 'Recettes', path: 'recipes' },
    ]);
  });

  it('does not include the health screen', () => {
    expect(DESTINATIONS.map((destination) => destination.path)).not.toContain('health');
  });
});
