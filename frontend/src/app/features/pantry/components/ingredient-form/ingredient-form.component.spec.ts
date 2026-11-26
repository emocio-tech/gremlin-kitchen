import { TestBed } from '@angular/core/testing';
import type {
  IngredientDraft,
  IngredientWriteRequest,
  SaveStatus,
} from '../../models/pantry/pantry.model';
import { IngredientFormComponent } from './ingredient-form.component';

describe('IngredientFormComponent', () => {
  async function render(inputs: Record<string, unknown> = {}) {
    const fixture = TestBed.createComponent(IngredientFormComponent);
    fixture.componentRef.setInput('saveStatus', 'idle' satisfies SaveStatus);
    for (const [key, value] of Object.entries(inputs)) {
      fixture.componentRef.setInput(key, value);
    }
    const saves: IngredientWriteRequest[] = [];
    const cancels: void[] = [];
    const names: string[] = [];
    const chosen: string[] = [];
    fixture.componentInstance.suggestionChosen.subscribe((name) => chosen.push(name));
    fixture.componentInstance.save.subscribe((request) => saves.push(request));
    fixture.componentInstance.cancel.subscribe(() => cancels.push(undefined));
    fixture.componentInstance.nameChange.subscribe((name) => names.push(name));
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;
    return { fixture, root, saves, cancels, names, chosen };
  }

  function nameInput(root: HTMLElement): HTMLInputElement {
    return root.querySelector('input[type="text"]') as HTMLInputElement;
  }
  function quantityInput(root: HTMLElement): HTMLInputElement {
    return root.querySelector('input[type="number"]') as HTMLInputElement;
  }
  function unitSelect(root: HTMLElement): HTMLSelectElement {
    return root.querySelector('select') as HTMLSelectElement;
  }
  function submitButton(root: HTMLElement): HTMLButtonElement {
    return root.querySelector('button[type="submit"]') as HTMLButtonElement;
  }

  function type(input: HTMLInputElement, value: string): void {
    input.value = value;
    input.dispatchEvent(new Event('input', { bubbles: true }));
  }
  function choose(select: HTMLSelectElement, value: string): void {
    select.value = value;
    select.dispatchEvent(new Event('change', { bubbles: true }));
  }
  async function fill(
    fixture: { whenStable(): Promise<unknown> },
    root: HTMLElement,
    draft: { name: string; quantity: string; unit: string },
  ): Promise<void> {
    type(nameInput(root), draft.name);
    type(quantityInput(root), draft.quantity);
    choose(unitSelect(root), draft.unit);
    await fixture.whenStable();
  }
  async function submit(fixture: { whenStable(): Promise<unknown> }, root: HTMLElement) {
    root.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
    await fixture.whenStable();
  }

  it('has an associated French label for each field', async () => {
    const { root } = await render();
    const labelOf = (control: HTMLElement) =>
      root.querySelector(`label[for="${control.id}"]`)?.textContent?.trim();
    expect(labelOf(nameInput(root))).toBe('Nom');
    expect(labelOf(quantityInput(root))).toBe('Quantité');
    expect(labelOf(unitSelect(root))).toBe('Unité');
  });

  it('offers the seven units with French labels', async () => {
    const { root } = await render();
    const options = Array.from(unitSelect(root).options).map((o) => [
      o.value,
      o.textContent?.trim(),
    ]);
    expect(options).toEqual([
      ['', 'Choisir…'],
      ['g', 'g'],
      ['kg', 'kg'],
      ['ml', 'ml'],
      ['l', 'l'],
      ['tsp', 'c. à café (tsp)'],
      ['tbsp', 'c. à soupe (tbsp)'],
      ['unit', 'unité (unit)'],
    ]);
  });

  it('shows no error before the first submission', async () => {
    const { root } = await render();
    expect(root.querySelectorAll('.field-error').length).toBe(0);
  });

  it('shows one error per invalid field and emits nothing when submitting an empty form', async () => {
    const { fixture, root, saves } = await render();
    await submit(fixture, root);
    const errors = Array.from(root.querySelectorAll('.field-error')).map((e) =>
      e.textContent?.trim(),
    );
    expect(errors).toEqual([
      "Indiquez le nom de l'ingrédient.",
      'La quantité doit être un nombre supérieur à zéro.',
      'Choisissez une unité.',
    ]);
    expect(saves).toEqual([]);
  });

  it('links each error to its field with aria-describedby and aria-invalid', async () => {
    const { fixture, root } = await render();
    await submit(fixture, root);
    for (const control of [nameInput(root), quantityInput(root), unitSelect(root)]) {
      expect(control.getAttribute('aria-invalid')).toBe('true');
      const error = root.querySelector(`#${control.getAttribute('aria-describedby')}`);
      expect(error?.textContent?.trim()).not.toBe('');
      expect(error?.getAttribute('role')).toBe('alert');
    }
  });

  it('does not mark valid fields as invalid', async () => {
    const { fixture, root } = await render();
    await fill(fixture, root, { name: 'Tomates', quantity: '0', unit: 'kg' });
    await submit(fixture, root);
    expect(nameInput(root).getAttribute('aria-invalid')).toBe('false');
    expect(quantityInput(root).getAttribute('aria-invalid')).toBe('true');
    expect(unitSelect(root).getAttribute('aria-invalid')).toBe('false');
  });

  it('rejects a quantity of zero or a negative quantity', async () => {
    const { fixture, root, saves } = await render();
    await fill(fixture, root, { name: 'Tomates', quantity: '-2', unit: 'kg' });
    await submit(fixture, root);
    expect(saves).toEqual([]);
    expect(root.querySelector('.field-error')?.textContent).toContain('supérieur à zéro');
  });

  it('emits a trimmed valid request and the errors disappear', async () => {
    const { fixture, root, saves } = await render();
    await submit(fixture, root);
    await fill(fixture, root, { name: '  Tomates ', quantity: '1.5', unit: 'kg' });
    await submit(fixture, root);
    expect(saves).toEqual([{ name: 'Tomates', quantity: 1.5, unit: 'kg' }]);
    expect(root.querySelectorAll('.field-error').length).toBe(0);
  });

  it('submits when pressing Enter in a field (native form submission)', async () => {
    const { fixture, root, saves } = await render();
    await fill(fixture, root, { name: 'Sel', quantity: '1', unit: 'g' });
    submitButton(root).click();
    await fixture.whenStable();
    expect(saves).toEqual([{ name: 'Sel', quantity: 1, unit: 'g' }]);
  });

  it('emits nameChange on every name keystroke', async () => {
    const { fixture, root, names } = await render();
    type(nameInput(root), 'to');
    type(nameInput(root), 'tom');
    await fixture.whenStable();
    expect(names).toEqual(['to', 'tom']);
  });

  it('labels the submit button with submitLabel, "Ajouter" by default', async () => {
    const { root } = await render();
    expect(submitButton(root).textContent?.trim()).toBe('Ajouter');
    const custom = await render({ submitLabel: 'Enregistrer' });
    expect(submitButton(custom.root).textContent?.trim()).toBe('Enregistrer');
  });

  it('disables the submit button only while saving', async () => {
    const { fixture, root } = await render();
    expect(submitButton(root).disabled).toBe(false);
    fixture.componentRef.setInput('saveStatus', 'saving');
    await fixture.whenStable();
    expect(submitButton(root).disabled).toBe(true);
    fixture.componentRef.setInput('saveStatus', 'error');
    await fixture.whenStable();
    expect(submitButton(root).disabled).toBe(false);
  });

  it('ignores a submission while saving', async () => {
    const { fixture, root, saves } = await render();
    await fill(fixture, root, { name: 'Sel', quantity: '1', unit: 'g' });
    fixture.componentRef.setInput('saveStatus', 'saving');
    await fixture.whenStable();
    await submit(fixture, root);
    expect(saves).toEqual([]);
  });

  it('disables the submit button while another write is in progress elsewhere', async () => {
    const { fixture, root } = await render();
    expect(submitButton(root).disabled).toBe(false);
    fixture.componentRef.setInput('otherWriteInProgress', true);
    await fixture.whenStable();
    expect(submitButton(root).disabled).toBe(true);
    fixture.componentRef.setInput('otherWriteInProgress', false);
    await fixture.whenStable();
    expect(submitButton(root).disabled).toBe(false);
  });

  it('ignores a submission while another write is in progress elsewhere', async () => {
    const { fixture, root, saves } = await render();
    await fill(fixture, root, { name: 'Sel', quantity: '1', unit: 'g' });
    fixture.componentRef.setInput('otherWriteInProgress', true);
    await fixture.whenStable();
    await submit(fixture, root);
    expect(saves).toEqual([]);
  });

  it('shows the server error in an alert and keeps the typed values', async () => {
    const { fixture, root } = await render();
    await fill(fixture, root, { name: 'Sel', quantity: '3', unit: 'g' });
    fixture.componentRef.setInput('saveStatus', 'error');
    fixture.componentRef.setInput('errorMessage', 'Cet ingrédient existe déjà.');
    await fixture.whenStable();
    const alert = root.querySelector('.form-error');
    expect(alert?.getAttribute('role')).toBe('alert');
    expect(alert?.textContent?.trim()).toBe('Cet ingrédient existe déjà.');
    expect(nameInput(root).value).toBe('Sel');
    expect(quantityInput(root).value).toBe('3');
    expect(unitSelect(root).value).toBe('g');
  });

  it('shows no server error paragraph when errorMessage is null', async () => {
    const { root } = await render({ errorMessage: null });
    expect(root.querySelector('.form-error')).toBeNull();
  });

  it('is empty when initialValue is null', async () => {
    const { root } = await render({ initialValue: null });
    expect(nameInput(root).value).toBe('');
    expect(quantityInput(root).value).toBe('');
    expect(unitSelect(root).value).toBe('');
  });

  it('prefills the fields from initialValue', async () => {
    const initialValue: IngredientDraft = { name: 'Farine', quantity: 500, unit: 'g' };
    const { root } = await render({ initialValue });
    expect(nameInput(root).value).toBe('Farine');
    expect(quantityInput(root).value).toBe('500');
    expect(unitSelect(root).value).toBe('g');
  });

  it('resets the form when a new initialValue reference is provided', async () => {
    const { fixture, root } = await render({ initialValue: null });
    await fill(fixture, root, { name: 'Sel', quantity: '3', unit: 'g' });
    await submit(fixture, root);
    fixture.componentRef.setInput('initialValue', null);
    fixture.componentRef.setInput('initialValue', { name: '', quantity: null, unit: null });
    await fixture.whenStable();
    expect(nameInput(root).value).toBe('');
    expect(quantityInput(root).value).toBe('');
    expect(unitSelect(root).value).toBe('');
    expect(root.querySelectorAll('.field-error').length).toBe(0);
  });

  describe('name autocomplete', () => {
    it('shows the suggestions and fills the name when one is picked', async () => {
      const { fixture, root, names } = await render({ suggestions: ['Tomate', 'Tomate cerise'] });
      nameInput(root).focus();
      type(nameInput(root), 'to');
      await fixture.whenStable();
      const options = Array.from(root.querySelectorAll('[role="option"]'));
      expect(options.map((o) => o.textContent?.trim())).toEqual(['Tomate', 'Tomate cerise']);
      (options[1] as HTMLElement).click();
      await fixture.whenStable();
      expect(nameInput(root).value).toBe('Tomate cerise');
      expect(names).toEqual(['to']);
    });

    it('emits suggestionChosen and no nameChange when a suggestion is picked', async () => {
      const { fixture, root, names, chosen } = await render({ suggestions: ['Tomate'] });
      nameInput(root).focus();
      type(nameInput(root), 'to');
      await fixture.whenStable();
      (root.querySelector('[role="option"]') as HTMLElement).click();
      await fixture.whenStable();
      expect(chosen).toEqual(['Tomate']);
      expect(names).toEqual(['to']);
    });

    it('emits nameChange again when typing after a suggestion was picked', async () => {
      const { fixture, root, names } = await render({ suggestions: ['Tomate'] });
      nameInput(root).focus();
      type(nameInput(root), 'to');
      await fixture.whenStable();
      (root.querySelector('[role="option"]') as HTMLElement).click();
      await fixture.whenStable();
      type(nameInput(root), 'Tomate');
      type(nameInput(root), 'Tomates');
      await fixture.whenStable();
      expect(names).toEqual(['to', 'Tomate', 'Tomates']);
    });

    it('accepts free text that matches no suggestion', async () => {
      const { fixture, root, saves } = await render({ suggestions: ['Tomate'] });
      await fill(fixture, root, { name: 'Pâte de curry maison', quantity: '1', unit: 'unit' });
      await submit(fixture, root);
      expect(saves).toEqual([{ name: 'Pâte de curry maison', quantity: 1, unit: 'unit' }]);
    });

    it('uses a distinct field id per form instance', async () => {
      const first = await render();
      const second = await render();
      expect(nameInput(first.root).id).not.toBe(nameInput(second.root).id);
    });
  });

  describe('stale server error', () => {
    const SERVER_ERROR = 'Cet ingrédient existe déjà.';

    async function renderWithServerError() {
      const rendered = await render({ errorMessage: SERVER_ERROR });
      expect(rendered.root.querySelector('.form-error')).not.toBeNull();
      return rendered;
    }

    it('hides the server error when the name changes, keeping the typed values', async () => {
      const { fixture, root } = await renderWithServerError();
      type(nameInput(root), 'Sel fin');
      await fixture.whenStable();
      expect(root.querySelector('.form-error')).toBeNull();
      expect(nameInput(root).value).toBe('Sel fin');
    });

    it('hides the server error when the quantity changes', async () => {
      const { fixture, root } = await renderWithServerError();
      type(quantityInput(root), '4');
      await fixture.whenStable();
      expect(root.querySelector('.form-error')).toBeNull();
    });

    it('hides the server error when the unit changes', async () => {
      const { fixture, root } = await renderWithServerError();
      choose(unitSelect(root), 'kg');
      await fixture.whenStable();
      expect(root.querySelector('.form-error')).toBeNull();
    });

    it('hides the server error when the submission fails client validation', async () => {
      const { fixture, root } = await renderWithServerError();
      await submit(fixture, root);
      expect(root.querySelector('.field-error')).not.toBeNull();
      expect(root.querySelector('.form-error')).toBeNull();
    });

    it('shows the server error again when errorMessage receives a new value', async () => {
      const { fixture, root } = await renderWithServerError();
      type(nameInput(root), 'Sel fin');
      await fixture.whenStable();
      fixture.componentRef.setInput('errorMessage', null);
      await fixture.whenStable();
      fixture.componentRef.setInput('errorMessage', SERVER_ERROR);
      await fixture.whenStable();
      expect(root.querySelector('.form-error')?.textContent?.trim()).toBe(SERVER_ERROR);
      expect(nameInput(root).value).toBe('Sel fin');
    });
  });

  it('shows the cancel button only when cancellable and emits cancel', async () => {
    const { root } = await render();
    expect(root.querySelector('button.cancel')).toBeNull();
    const cancellable = await render({ cancellable: true });
    const button = cancellable.root.querySelector('button.cancel') as HTMLButtonElement;
    expect(button.textContent?.trim()).toBe('Annuler');
    expect(button.type).toBe('button');
    button.click();
    expect(cancellable.cancels.length).toBe(1);
    expect(cancellable.saves).toEqual([]);
  });
});
