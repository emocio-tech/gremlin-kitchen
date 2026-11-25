import { signal } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { PantryComponent } from './pantry.component';
import { PantryStateService } from '../../services/pantry-state/pantry-state.service';
import { PantryIngredient, PantryStatus } from '../../models/pantry/pantry.model';
import { GENERATE_RECIPES_URL } from '../../../recipes/services/recipe-generation-api/recipe-generation-api.service';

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
      { name: 'Farine de blé', quantity: 1, unit: 'kg' },
      { name: 'Œufs', quantity: 12, unit: 'unit' },
      { name: 'Crème fraîche', quantity: 250, unit: 'ml' },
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

  describe('recipe generation', () => {
    const PANTRY = [{ name: 'Œufs', quantity: 12, unit: 'unit' }] as const;
    const RECIPES_BODY = {
      recipes: [
        {
          title: 'Omelette',
          servings: 2,
          prepTimeMinutes: 5,
          cookTimeMinutes: 5,
          ingredients: [{ name: 'œufs', quantity: 4, unit: 'unit' }],
          steps: ['Battre les œufs', 'Cuire'],
        },
      ],
    };

    async function renderWithGenerateButton() {
      const fixture = TestBed.createComponent(PantryComponent);
      await fixture.whenStable();
      const compiled = fixture.nativeElement as HTMLElement;
      const button = () =>
        compiled.querySelector('app-recipe-generation-panel button') as HTMLButtonElement;
      return { fixture, compiled, button };
    }

    it('should display the generate button below the pantry table', async () => {
      fakeState.setState('loaded', [...PANTRY]);

      const { compiled, button } = await renderWithGenerateButton();

      expect(button().textContent).toContain('Générer des recettes');
      const table = compiled.querySelector('table') as HTMLElement;
      expect(
        table.compareDocumentPosition(button()) & Node.DOCUMENT_POSITION_FOLLOWING,
      ).toBeTruthy();
    });

    it('should call the API once and display the recipes after a click', async () => {
      fakeState.setState('loaded', [...PANTRY]);
      const http = TestBed.inject(HttpTestingController);
      const { fixture, compiled, button } = await renderWithGenerateButton();

      button().click();
      await fixture.whenStable();
      http.expectOne(GENERATE_RECIPES_URL).flush(RECIPES_BODY);
      await fixture.whenStable();

      expect(compiled.querySelector('app-recipe-card h3')?.textContent).toContain('Omelette');
    });

    it('should send a single request on a quick double click and disable the button', async () => {
      fakeState.setState('loaded', [...PANTRY]);
      const http = TestBed.inject(HttpTestingController);
      const { fixture, compiled, button } = await renderWithGenerateButton();

      button().click();
      button().click();
      await fixture.whenStable();

      http.expectOne(GENERATE_RECIPES_URL);
      expect(button().disabled).toBe(true);
      expect(compiled.textContent).toContain('Génération en cours…');
    });

    it('should disable the button when the pantry is empty', async () => {
      fakeState.setState('loaded', []);

      const { compiled, button } = await renderWithGenerateButton();

      expect(button().disabled).toBe(true);
      expect(compiled.textContent).toContain('Votre garde-manger est vide : ajoutez');
    });

    it('should disable the button when the pantry failed to load', async () => {
      fakeState.setState('error');

      const { compiled, button } = await renderWithGenerateButton();

      expect(button().disabled).toBe(true);
      expect(compiled.textContent).toContain("Le garde-manger n'a pas pu être chargé");
    });

    it('should show a service unavailable alert then recover on retry', async () => {
      fakeState.setState('loaded', [...PANTRY]);
      const http = TestBed.inject(HttpTestingController);
      const { fixture, compiled, button } = await renderWithGenerateButton();

      button().click();
      await fixture.whenStable();
      http
        .expectOne(GENERATE_RECIPES_URL)
        .flush({ code: 'SERVICE_UNAVAILABLE', message: 'x' }, { status: 503, statusText: 'x' });
      await fixture.whenStable();
      expect(compiled.querySelector('[role="alert"]')?.textContent).toContain('indisponible');
      expect(button().disabled).toBe(false);

      button().click();
      await fixture.whenStable();
      http.expectOne(GENERATE_RECIPES_URL).flush(RECIPES_BODY);
      await fixture.whenStable();

      expect(compiled.querySelector('app-recipe-generation-panel [role="alert"]')).toBeNull();
      expect(compiled.querySelector('app-recipe-card')).not.toBeNull();
    });

    it('should show the generic error without throwing on a non-conforming response', async () => {
      fakeState.setState('loaded', [...PANTRY]);
      const http = TestBed.inject(HttpTestingController);
      const { fixture, compiled, button } = await renderWithGenerateButton();

      button().click();
      await fixture.whenStable();
      http.expectOne(GENERATE_RECIPES_URL).flush({ recipes: [{ title: 1 }] });
      await fixture.whenStable();

      expect(compiled.querySelector('[role="alert"]')?.textContent).toContain(
        'Une erreur est survenue',
      );
    });
  });
});
