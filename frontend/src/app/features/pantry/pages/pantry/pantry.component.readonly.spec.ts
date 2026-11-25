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

const EDITING_CONTROLS = 'input, textarea, select, button, [contenteditable], [role="button"]';

/** The pantry itself is read-only; the recipe generation panel below it has its own button. */
function pantryControls(root: HTMLElement, selector: string): Element[] {
  return Array.from(root.querySelectorAll(selector)).filter(
    (element) => !element.closest('app-recipe-generation-panel'),
  );
}

describe('PantryComponent read-only (FR-008, SC-005)', () => {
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

  it('should expose no editing control in the list state', async () => {
    fakeState.setState('loaded', [
      { name: 'Farine de blé', quantity: 1, unit: 'kg' },
      { name: 'Œufs', quantity: 12, unit: 'unit' },
    ]);

    const compiled = await render();

    expect(compiled.querySelectorAll('tbody tr').length).toBe(2);
    expect(pantryControls(compiled, EDITING_CONTROLS).length).toBe(0);
    expect(compiled.querySelector('a[href]')).toBeNull();
  });

  it('should expose no editing control in the loading state', async () => {
    fakeState.setState('loading');

    const compiled = await render();

    expect(compiled.querySelector('[role="status"]')).not.toBeNull();
    expect(pantryControls(compiled, EDITING_CONTROLS).length).toBe(0);
  });

  it('should expose no editing control in the empty state', async () => {
    fakeState.setState('loaded', []);

    const compiled = await render();

    expect(compiled.textContent).toContain('Votre garde-manger est vide');
    expect(pantryControls(compiled, EDITING_CONTROLS).length).toBe(0);
  });

  it('should expose only the retry button, and no input, in the error state', async () => {
    fakeState.setState('error');

    const compiled = await render();

    const buttons = pantryControls(compiled, 'button');
    expect(buttons.length).toBe(1);
    expect(buttons[0].textContent?.trim()).toBe('Réessayer');
    expect(pantryControls(compiled, 'input, textarea, select, [contenteditable]').length).toBe(0);
  });
});
