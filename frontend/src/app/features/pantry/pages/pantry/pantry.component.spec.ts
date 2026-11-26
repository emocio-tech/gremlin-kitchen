import { signal } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { PantryComponent } from './pantry.component';
import { PantryStateService } from '../../services/pantry-state/pantry-state.service';
import { PantryIngredient, PantryStatus } from '../../models/pantry/pantry.model';

class FakePantryStateService {
  private readonly statusSignal = signal<PantryStatus>('loading');
  private readonly ingredientsSignal = signal<readonly PantryIngredient[]>([]);

  readonly status = this.statusSignal.asReadonly();
  readonly sortedIngredients = this.ingredientsSignal.asReadonly();
  readonly count = () => this.ingredientsSignal().length;
  readonly isEmpty = () =>
    this.statusSignal() === 'loaded' && this.ingredientsSignal().length === 0;
  readonly retry = vi.fn();

  setState(status: PantryStatus, ingredients: readonly PantryIngredient[] = []): void {
    this.statusSignal.set(status);
    this.ingredientsSignal.set(ingredients);
  }
}

describe('PantryComponent', () => {
  let fakeState: FakePantryStateService;

  async function render(): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(PantryComponent);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  beforeEach(async () => {
    fakeState = new FakePantryStateService();

    await TestBed.configureTestingModule({
      imports: [PantryComponent],
      providers: [
        { provide: PantryStateService, useValue: fakeState },
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    }).compileComponents();
  });

  it('should display a loading indicator while loading', async () => {
    fakeState.setState('loading');

    const compiled = await render();

    expect(compiled.querySelector('[role="status"]')).not.toBeNull();
    expect(compiled.querySelector('table')).toBeNull();
  });

  it('should display one row per ingredient with its name and quantity, and the count', async () => {
    fakeState.setState('loaded', [
      { id: 'id-1', name: 'Farine de blé', quantity: 1, unit: 'kg' },
      { id: 'id-2', name: 'Œufs', quantity: 12, unit: 'unit' },
      { id: 'id-3', name: 'Crème fraîche', quantity: 250, unit: 'ml' },
    ]);

    const compiled = await render();

    const rows = compiled.querySelectorAll('tbody tr');
    expect(rows.length).toBe(3);
    expect(rows[0].textContent).toContain('Farine de blé');
    expect(rows[0].textContent).toContain('1 kg');
    expect(compiled.textContent).toContain('Œufs');
    expect(compiled.textContent).toContain('Crème fraîche');
    expect(compiled.textContent).toContain('3 ingrédients');
  });

  it('should display the empty message when the pantry is empty', async () => {
    fakeState.setState('loaded', []);

    const compiled = await render();

    expect(compiled.textContent).toContain('Votre garde-manger est vide');
    expect(compiled.querySelector('table')).toBeNull();
  });

  it('should display an alert with a retry button that calls retry() on error', async () => {
    fakeState.setState('error');

    const compiled = await render();

    expect(compiled.querySelector('[role="alert"]')).not.toBeNull();
    const button = compiled.querySelector('button') as HTMLButtonElement;
    expect(button.textContent).toContain('Réessayer');
    button.click();
    expect(fakeState.retry).toHaveBeenCalledTimes(1);
  });

  it('should no longer display the recipe generation panel nor its button (FR-020)', async () => {
    fakeState.setState('loaded', [{ id: 'id-2', name: 'Œufs', quantity: 12, unit: 'unit' }]);

    const compiled = await render();

    expect(compiled.querySelector('app-recipe-generation-panel')).toBeNull();
    expect(compiled.textContent).not.toContain('Générer des recettes');
  });
});
