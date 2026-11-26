import { signal } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { PantryComponent } from './pantry.component';
import { PantryStateService } from '../../services/pantry-state/pantry-state.service';
import { IngredientSuggestionsService } from '../../services/ingredient-suggestions/ingredient-suggestions.service';
import {
  IngredientWriteRequest,
  PantryIngredient,
  PantryStatus,
  SaveStatus,
} from '../../models/pantry/pantry.model';

class FakePantryStateService {
  private readonly statusSignal = signal<PantryStatus>('loading');
  private readonly ingredientsSignal = signal<readonly PantryIngredient[]>([]);

  readonly status = this.statusSignal.asReadonly();
  readonly sortedIngredients = this.ingredientsSignal.asReadonly();
  readonly count = () => this.ingredientsSignal().length;
  readonly isEmpty = () =>
    this.statusSignal() === 'loaded' && this.ingredientsSignal().length === 0;
  readonly retry = vi.fn();
  readonly clearWriteError = vi.fn();

  readonly saveStatus = signal<SaveStatus>('idle');
  readonly writeError = signal<string | null>(null);
  readonly addIngredient = vi.fn<(request: IngredientWriteRequest) => Promise<boolean>>();
  readonly updateIngredient =
    vi.fn<(id: string, request: IngredientWriteRequest) => Promise<boolean>>();
  readonly removeIngredient = vi.fn<(id: string) => Promise<boolean>>();

  setState(status: PantryStatus, ingredients: readonly PantryIngredient[] = []): void {
    this.statusSignal.set(status);
    this.ingredientsSignal.set(ingredients);
  }
}

class FakeIngredientSuggestionsService {
  readonly suggestions = signal<readonly string[]>([]);
  readonly search = vi.fn();
  readonly clear = vi.fn();
}

const FLOUR: PantryIngredient = { id: 'id-1', name: 'Farine de blé', quantity: 1, unit: 'kg' };
const EGGS: PantryIngredient = { id: 'id-2', name: 'Œufs', quantity: 12, unit: 'unit' };
const DUPLICATE_MESSAGE = 'Cet ingrédient existe déjà dans votre garde-manger.';

describe('PantryComponent', () => {
  let fakeState: FakePantryStateService;
  let fakeSuggestions: FakeIngredientSuggestionsService;
  let fixture: ComponentFixture<PantryComponent>;

  async function render(): Promise<HTMLElement> {
    fixture = TestBed.createComponent(PantryComponent);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  function type(input: HTMLInputElement, value: string): void {
    input.value = value;
    input.dispatchEvent(new Event('input', { bubbles: true }));
  }

  function submit(form: Element): void {
    form.dispatchEvent(new Event('submit', { cancelable: true }));
  }

  function addForm(root: HTMLElement): HTMLElement {
    return root.querySelector('app-ingredient-form') as HTMLElement;
  }

  function addNameInput(root: HTMLElement): HTMLInputElement {
    return addForm(root).querySelector('input[type="text"]') as HTMLInputElement;
  }

  async function fillAndSubmitAddForm(
    root: HTMLElement,
    draft = { name: 'Sel', quantity: '2', unit: 'g' },
  ): Promise<void> {
    const form = addForm(root);
    type(addNameInput(root), draft.name);
    type(form.querySelector('input[type="number"]') as HTMLInputElement, draft.quantity);
    const select = form.querySelector('select') as HTMLSelectElement;
    select.value = draft.unit;
    select.dispatchEvent(new Event('change', { bubbles: true }));
    await fixture.whenStable();
    submit(form.querySelector('form')!);
    await fixture.whenStable();
  }

  function rowButton(root: HTMLElement, label: string): HTMLButtonElement {
    return root.querySelector(`button[aria-label="${label}"]`) as HTMLButtonElement;
  }

  async function click(button: HTMLButtonElement): Promise<void> {
    button.click();
    await fixture.whenStable();
  }

  beforeEach(async () => {
    fakeState = new FakePantryStateService();
    fakeSuggestions = new FakeIngredientSuggestionsService();
    fakeState.addIngredient.mockResolvedValue(true);
    fakeState.updateIngredient.mockResolvedValue(true);
    fakeState.removeIngredient.mockResolvedValue(true);

    await TestBed.configureTestingModule({
      imports: [PantryComponent],
      providers: [
        { provide: PantryStateService, useValue: fakeState },
        { provide: IngredientSuggestionsService, useValue: fakeSuggestions },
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
    expect(compiled.querySelector('app-ingredient-form')).toBeNull();
  });

  it('should display one row per ingredient with its name and quantity, and the count', async () => {
    fakeState.setState('loaded', [
      { id: 'id-1', name: 'Farine de blé', quantity: 1, unit: 'kg' },
      { id: 'id-2', name: 'Œufs', quantity: 12, unit: 'unit' },
      { id: 'id-3', name: 'Crème fraîche', quantity: 250, unit: 'ml' },
    ]);

    const compiled = await render();

    const rows = compiled.querySelectorAll('tbody tr[app-ingredient-row]');
    expect(rows.length).toBe(3);
    expect(rows[0].textContent).toContain('Farine de blé');
    expect(rows[0].textContent).toContain('1 kg');
    expect(compiled.textContent).toContain('Œufs');
    expect(compiled.textContent).toContain('Crème fraîche');
    expect(compiled.textContent).toContain('3 ingrédients');
    expect(compiled.querySelectorAll('thead th').length).toBe(3);
  });

  it('should display the empty message and the add form when the pantry is empty', async () => {
    fakeState.setState('loaded', []);

    const compiled = await render();

    expect(compiled.textContent).toContain('Votre garde-manger est vide');
    expect(compiled.querySelector('table')).toBeNull();
    expect(compiled.querySelector('app-ingredient-form')).not.toBeNull();
  });

  it('should display an alert with a retry button that calls retry() on error', async () => {
    fakeState.setState('error');

    const compiled = await render();

    expect(compiled.querySelector('[role="alert"]')).not.toBeNull();
    const button = compiled.querySelector('button') as HTMLButtonElement;
    expect(button.textContent).toContain('Réessayer');
    button.click();
    expect(fakeState.retry).toHaveBeenCalledTimes(1);
    expect(compiled.querySelector('app-ingredient-form')).toBeNull();
  });

  it('should no longer display the recipe generation panel nor its button (FR-020)', async () => {
    fakeState.setState('loaded', [{ id: 'id-2', name: 'Œufs', quantity: 12, unit: 'unit' }]);

    const compiled = await render();

    expect(compiled.querySelector('app-recipe-generation-panel')).toBeNull();
    expect(compiled.textContent).not.toContain('Générer des recettes');
  });

  describe('add form', () => {
    it('adds an ingredient from the empty state, then resets the form and clears the suggestions', async () => {
      fakeState.setState('loaded', []);
      const root = await render();

      await fillAndSubmitAddForm(root);

      expect(fakeState.addIngredient).toHaveBeenCalledWith({ name: 'Sel', quantity: 2, unit: 'g' });
      expect(fakeSuggestions.clear).toHaveBeenCalled();
      expect(addNameInput(root).value).toBe('');
      expect((addForm(root).querySelector('input[type="number"]') as HTMLInputElement).value).toBe(
        '',
      );
    });

    it('keeps the typed values and shows the French error when the add fails', async () => {
      fakeState.setState('loaded', []);
      fakeState.addIngredient.mockImplementation(async () => {
        fakeState.saveStatus.set('error');
        fakeState.writeError.set(DUPLICATE_MESSAGE);
        return false;
      });
      const root = await render();

      await fillAndSubmitAddForm(root);

      const error = addForm(root).querySelector('.form-error');
      expect(error?.getAttribute('role')).toBe('alert');
      expect(error?.textContent).toContain('existe déjà');
      expect(addNameInput(root).value).toBe('Sel');
      expect((addForm(root).querySelector('input[type="number"]') as HTMLInputElement).value).toBe(
        '2',
      );
      expect(fakeSuggestions.clear).not.toHaveBeenCalled();
    });

    it('disables the add button and every other row while the add is saving', async () => {
      fakeState.setState('loaded', [FLOUR]);
      fakeState.addIngredient.mockImplementation(() => {
        fakeState.saveStatus.set('saving');
        return new Promise<boolean>(() => undefined);
      });
      const root = await render();

      await fillAndSubmitAddForm(root);

      expect((root.querySelector('button[type="submit"]') as HTMLButtonElement).disabled).toBe(
        true,
      );
      expect(rowButton(root, 'Modifier Farine de blé').disabled).toBe(true);
      expect(rowButton(root, 'Supprimer Farine de blé').disabled).toBe(true);
    });

    it('does not submit an invalid form and shows the field errors', async () => {
      fakeState.setState('loaded', [FLOUR]);
      const root = await render();

      submit(addForm(root).querySelector('form')!);
      await fixture.whenStable();

      expect(fakeState.addIngredient).not.toHaveBeenCalled();
      expect(addForm(root).querySelector('.field-error')).not.toBeNull();
    });
  });

  describe('rows', () => {
    it('updates a row with its id and request, disabling the other rows and the add form while saving', async () => {
      fakeState.setState('loaded', [FLOUR, EGGS]);
      fakeState.updateIngredient.mockImplementation(() => {
        fakeState.saveStatus.set('saving');
        return new Promise<boolean>(() => undefined);
      });
      const root = await render();

      await click(rowButton(root, 'Modifier Farine de blé'));
      const row = root.querySelector('tbody tr') as HTMLElement;
      type(row.querySelector('input[type="number"]') as HTMLInputElement, '3');
      submit(row.querySelector('form')!);
      await fixture.whenStable();

      expect(fakeState.updateIngredient).toHaveBeenCalledWith('id-1', {
        name: 'Farine de blé',
        quantity: 3,
        unit: 'kg',
      });
      expect((row.querySelector('button[type="submit"]') as HTMLButtonElement).disabled).toBe(true);
      expect(rowButton(root, 'Modifier Œufs').disabled).toBe(true);
      expect(
        (addForm(root).querySelector('button[type="submit"]') as HTMLButtonElement).disabled,
      ).toBe(true);
    });

    it('does not call the state when an edit is cancelled', async () => {
      fakeState.setState('loaded', [FLOUR]);
      const root = await render();

      await click(rowButton(root, 'Modifier Farine de blé'));
      await click(root.querySelector('tbody button.cancel') as HTMLButtonElement);

      expect(fakeState.updateIngredient).not.toHaveBeenCalled();
      expect(root.querySelector('tbody td')?.textContent).toContain('Farine de blé');
    });

    it('clears the write error and the suggestions when an edit is cancelled', async () => {
      fakeState.setState('loaded', [FLOUR]);
      const root = await render();

      await click(rowButton(root, 'Modifier Farine de blé'));
      await click(root.querySelector('tbody button.cancel') as HTMLButtonElement);

      expect(fakeState.clearWriteError).toHaveBeenCalledTimes(1);
      expect(fakeSuggestions.clear).toHaveBeenCalled();
    });

    it('clears the write error when a deletion is cancelled', async () => {
      fakeState.setState('loaded', [FLOUR]);
      const root = await render();

      await click(rowButton(root, 'Supprimer Farine de blé'));
      await click(rowButton(root, 'Annuler la suppression de Farine de blé'));

      expect(fakeState.clearWriteError).toHaveBeenCalledTimes(1);
    });

    it('removes an ingredient once the deletion is confirmed', async () => {
      fakeState.setState('loaded', [FLOUR, EGGS]);
      const root = await render();

      await click(rowButton(root, 'Supprimer Œufs'));
      expect(fakeState.removeIngredient).not.toHaveBeenCalled();
      await click(rowButton(root, 'Confirmer la suppression de Œufs'));

      expect(fakeState.removeIngredient).toHaveBeenCalledExactlyOnceWith('id-2');
    });

    it('does not remove anything when the deletion is cancelled', async () => {
      fakeState.setState('loaded', [FLOUR]);
      const root = await render();

      await click(rowButton(root, 'Supprimer Farine de blé'));
      await click(rowButton(root, 'Annuler la suppression de Farine de blé'));

      expect(fakeState.removeIngredient).not.toHaveBeenCalled();
      expect(rowButton(root, 'Supprimer Farine de blé')).not.toBeNull();
    });

    it('shows the empty state with the add form after the last ingredient is deleted', async () => {
      fakeState.setState('loaded', [FLOUR]);
      fakeState.removeIngredient.mockImplementation(async () => {
        fakeState.setState('loaded', []);
        return true;
      });
      const root = await render();

      await click(rowButton(root, 'Supprimer Farine de blé'));
      await click(rowButton(root, 'Confirmer la suppression de Farine de blé'));

      expect(root.textContent).toContain('Votre garde-manger est vide');
      expect(root.querySelector('table')).toBeNull();
      expect(root.querySelector('app-ingredient-form')).not.toBeNull();
    });

    it('shows a failed delete error only in the concerned row', async () => {
      fakeState.setState('loaded', [FLOUR, EGGS]);
      fakeState.removeIngredient.mockImplementation(async () => {
        fakeState.saveStatus.set('error');
        fakeState.writeError.set('Impossible de supprimer.');
        return false;
      });
      const root = await render();

      await click(rowButton(root, 'Supprimer Œufs'));
      await click(rowButton(root, 'Confirmer la suppression de Œufs'));

      const alerts = Array.from(root.querySelectorAll('tbody [role="alert"]'));
      expect(alerts.length).toBe(1);
      expect(alerts[0].closest('tr')?.textContent).toContain('Œufs');
      expect(addForm(root).querySelector('.form-error')).toBeNull();
    });
  });

  describe('suggestions', () => {
    async function typeInAddForm(root: HTMLElement, text: string, suggestions: string[]) {
      addNameInput(root).focus();
      type(addNameInput(root), text);
      fakeSuggestions.suggestions.set(suggestions);
      await fixture.whenStable();
    }

    it('searches while typing in the add form and shows the suggestions in it', async () => {
      fakeState.setState('loaded', []);
      const root = await render();

      await typeInAddForm(root, 'to', ['Tomate', 'Tomate cerise']);

      expect(fakeSuggestions.search).toHaveBeenCalledWith('to');
      const options = Array.from(root.querySelectorAll('[role="option"]')).map((o) =>
        o.textContent?.trim(),
      );
      expect(options).toEqual(['Tomate', 'Tomate cerise']);
    });

    it('fills the name field when a suggestion is picked', async () => {
      fakeState.setState('loaded', []);
      const root = await render();

      await typeInAddForm(root, 'to', ['Tomate']);
      await click(root.querySelector('[role="option"]') as unknown as HTMLButtonElement);

      expect(addNameInput(root).value).toBe('Tomate');
    });

    it('does not search again but clears the suggestions when a suggestion is picked', async () => {
      fakeState.setState('loaded', []);
      const root = await render();

      await typeInAddForm(root, 'to', ['Tomate']);
      fakeSuggestions.search.mockClear();
      fakeSuggestions.clear.mockClear();
      await click(root.querySelector('[role="option"]') as unknown as HTMLButtonElement);

      expect(fakeSuggestions.search).not.toHaveBeenCalled();
      expect(fakeSuggestions.clear).toHaveBeenCalledTimes(1);
    });

    it('lets an already present ingredient be picked, then the add is refused', async () => {
      fakeState.setState('loaded', [FLOUR]);
      fakeState.addIngredient.mockImplementation(async () => {
        fakeState.saveStatus.set('error');
        fakeState.writeError.set(DUPLICATE_MESSAGE);
        return false;
      });
      const root = await render();

      await typeInAddForm(root, 'Fa', ['Farine de blé']);
      await click(root.querySelector('[role="option"]') as unknown as HTMLButtonElement);
      expect(addNameInput(root).value).toBe('Farine de blé');
      await fillAndSubmitAddForm(root, { name: 'Farine de blé', quantity: '1', unit: 'kg' });

      expect(fakeState.addIngredient).toHaveBeenCalled();
      expect(addForm(root).querySelector('.form-error')?.textContent).toContain('existe déjà');
    });

    it('searches from an edited row and shows the suggestions only in that row', async () => {
      fakeState.setState('loaded', [FLOUR]);
      const root = await render();

      await click(rowButton(root, 'Modifier Farine de blé'));
      const rowName = root.querySelector('tbody input[type="text"]') as HTMLInputElement;
      rowName.focus();
      type(rowName, 'fa');
      fakeSuggestions.suggestions.set(['Farine']);
      await fixture.whenStable();

      expect(fakeSuggestions.search).toHaveBeenCalledWith('fa');
      expect(root.querySelectorAll('[role="option"]').length).toBe(1);
      expect(root.querySelector('tbody [role="option"]')).not.toBeNull();
    });
  });
});
