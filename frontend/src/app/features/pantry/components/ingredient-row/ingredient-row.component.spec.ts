import { TestBed } from '@angular/core/testing';
import type { PantryIngredient, SaveStatus } from '../../models/pantry/pantry.model';
import { IngredientRowComponent } from './ingredient-row.component';

const FLOUR: PantryIngredient = { id: '7', name: 'Farine', quantity: 1.5, unit: 'kg' };

describe('IngredientRowComponent', () => {
  async function render(saveStatus: SaveStatus = 'idle', errorMessage: string | null = null) {
    const fixture = TestBed.createComponent(IngredientRowComponent);
    fixture.componentRef.setInput('ingredient', FLOUR);
    fixture.componentRef.setInput('saveStatus', saveStatus);
    fixture.componentRef.setInput('errorMessage', errorMessage);
    const updates: { id: string; request: unknown }[] = [];
    const removals: string[] = [];
    const names: string[] = [];
    const cancellations: void[] = [];
    const chosen: string[] = [];
    fixture.componentInstance.editCancelled.subscribe(() => cancellations.push(undefined));
    fixture.componentInstance.suggestionChosen.subscribe((n) => chosen.push(n));
    fixture.componentInstance.update.subscribe((u) => updates.push(u));
    fixture.componentInstance.remove.subscribe((id) => removals.push(id));
    fixture.componentInstance.nameChange.subscribe((n) => names.push(n));
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;
    const button = (label: string) =>
      Array.from(root.querySelectorAll('button')).find(
        (b) =>
          b.textContent?.trim() === label ||
          (b.classList.contains('icon') && b.getAttribute('aria-label')?.startsWith(label + ' ')),
      ) as
        HTMLButtonElement | undefined;
    const click = async (label: string) => {
      button(label)!.click();
      await fixture.whenStable();
    };
    const setSaveStatus = async (status: SaveStatus) => {
      fixture.componentRef.setInput('saveStatus', status);
      await fixture.whenStable();
    };
    return {
      fixture,
      root,
      updates,
      removals,
      names,
      cancellations,
      chosen,
      button,
      click,
      setSaveStatus,
    };
  }

  describe('view mode', () => {
    it('shows the name and the formatted quantity', async () => {
      const { root } = await render();
      const cells = Array.from(root.querySelectorAll('td')).map((c) => c.textContent?.trim());
      expect(cells.slice(0, 2)).toEqual(['Farine', '1,5 kg']);
    });

    it('offers Modifier and Supprimer buttons whose accessible names include the ingredient', async () => {
      const { button } = await render();
      expect(button('Modifier')?.getAttribute('aria-label')).toBe('Modifier Farine');
      expect(button('Supprimer')?.getAttribute('aria-label')).toBe('Supprimer Farine');
    });

    it('disables both buttons while saving', async () => {
      const { button } = await render('saving');
      expect(button('Modifier')?.disabled).toBe(true);
      expect(button('Supprimer')?.disabled).toBe(true);
    });

    it('enables both buttons otherwise', async () => {
      const { button } = await render('error');
      expect(button('Modifier')?.disabled).toBe(false);
      expect(button('Supprimer')?.disabled).toBe(false);
    });

    it('disables both buttons when another write is in progress elsewhere', async () => {
      const { fixture, button } = await render();
      fixture.componentRef.setInput('otherWriteInProgress', true);
      await fixture.whenStable();
      expect(button('Modifier')?.disabled).toBe(true);
      expect(button('Supprimer')?.disabled).toBe(true);
    });
  });

  describe('edit mode', () => {
    it('shows the form prefilled with the ingredient and an Enregistrer button', async () => {
      const { root, click, button } = await render();
      await click('Modifier');
      expect(root.querySelector('app-ingredient-form')).not.toBeNull();
      expect((root.querySelector('input[type="text"]') as HTMLInputElement).value).toBe('Farine');
      expect((root.querySelector('input[type="number"]') as HTMLInputElement).value).toBe('1.5');
      expect((root.querySelector('select') as HTMLSelectElement).value).toBe('kg');
      expect(button('Enregistrer')).toBeDefined();
      expect(button('Modifier')).toBeUndefined();
    });

    it('emits update with the id and the trimmed request on save', async () => {
      const { root, click, fixture, updates } = await render();
      await click('Modifier');
      const name = root.querySelector('input[type="text"]') as HTMLInputElement;
      name.value = '  Farine T55 ';
      name.dispatchEvent(new Event('input', { bubbles: true }));
      root.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
      await fixture.whenStable();
      expect(updates).toEqual([
        { id: '7', request: { name: 'Farine T55', quantity: 1.5, unit: 'kg' } },
      ]);
    });

    it('does not emit update when the edited values are invalid', async () => {
      const { root, click, fixture, updates } = await render();
      await click('Modifier');
      const name = root.querySelector('input[type="text"]') as HTMLInputElement;
      name.value = '';
      name.dispatchEvent(new Event('input', { bubbles: true }));
      root.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
      await fixture.whenStable();
      expect(updates).toEqual([]);
      expect(root.querySelector('.field-error')).not.toBeNull();
    });

    it('returns to view mode on Annuler without emitting anything', async () => {
      const { root, click, button, updates, removals } = await render();
      await click('Modifier');
      await click('Annuler');
      expect(root.querySelector('app-ingredient-form')).toBeNull();
      expect(button('Modifier')).toBeDefined();
      expect(updates).toEqual([]);
      expect(removals).toEqual([]);
    });

    it('emits editCancelled when the edit is cancelled', async () => {
      const { click, cancellations } = await render();
      await click('Modifier');
      expect(cancellations).toEqual([]);
      await click('Annuler');
      expect(cancellations.length).toBe(1);
    });

    it('relays suggestionChosen from the form', async () => {
      const { root, click, fixture, chosen } = await render();
      await click('Modifier');
      const name = root.querySelector('input[type="text"]') as HTMLInputElement;
      name.focus();
      fixture.componentRef.setInput('suggestions', ['Farine de blé']);
      name.value = 'Fa';
      name.dispatchEvent(new Event('input', { bubbles: true }));
      await fixture.whenStable();
      (root.querySelector('[role="option"]') as HTMLElement).click();
      await fixture.whenStable();
      expect(chosen).toEqual(['Farine de blé']);
    });

    it('discards the edited values after Annuler', async () => {
      const { root, click, fixture } = await render();
      await click('Modifier');
      const name = root.querySelector('input[type="text"]') as HTMLInputElement;
      name.value = 'Autre';
      name.dispatchEvent(new Event('input', { bubbles: true }));
      await click('Annuler');
      await click('Modifier');
      expect((root.querySelector('input[type="text"]') as HTMLInputElement).value).toBe('Farine');
      await fixture.whenStable();
    });

    it('relays nameChange from the form', async () => {
      const { root, click, fixture, names } = await render();
      await click('Modifier');
      const name = root.querySelector('input[type="text"]') as HTMLInputElement;
      name.value = 'Fa';
      name.dispatchEvent(new Event('input', { bubbles: true }));
      await fixture.whenStable();
      expect(names).toEqual(['Fa']);
    });

    it('stays in edit mode with the typed values and the server error after a failed save', async () => {
      const { fixture, root, click, setSaveStatus } = await render();
      await click('Modifier');
      const name = root.querySelector('input[type="text"]') as HTMLInputElement;
      name.value = 'Sucre';
      name.dispatchEvent(new Event('input', { bubbles: true }));
      await setSaveStatus('saving');
      await setSaveStatus('error');
      fixture.componentRef.setInput('errorMessage', 'Cet ingrédient existe déjà.');
      await fixture.whenStable();
      expect(root.querySelector('app-ingredient-form')).not.toBeNull();
      expect(root.querySelector('.form-error')?.textContent?.trim()).toBe(
        'Cet ingrédient existe déjà.',
      );
      expect((root.querySelector('input[type="text"]') as HTMLInputElement).value).toBe('Sucre');
    });

    it('disables Enregistrer while saving', async () => {
      const { click, button, setSaveStatus } = await render();
      await click('Modifier');
      await setSaveStatus('saving');
      expect(button('Enregistrer')?.disabled).toBe(true);
    });

    it('disables Enregistrer when another write is in progress elsewhere', async () => {
      const { fixture, click, button } = await render();
      await click('Modifier');
      fixture.componentRef.setInput('otherWriteInProgress', true);
      await fixture.whenStable();
      expect(button('Enregistrer')?.disabled).toBe(true);
    });

    it('goes back to view mode when the save succeeds (saving then idle)', async () => {
      const { root, click, button, setSaveStatus } = await render();
      await click('Modifier');
      await setSaveStatus('saving');
      await setSaveStatus('idle');
      expect(root.querySelector('app-ingredient-form')).toBeNull();
      expect(button('Modifier')).toBeDefined();
    });

    it('stays in edit mode when the status is idle without a preceding save', async () => {
      const { root, click, setSaveStatus } = await render('error');
      await click('Modifier');
      await setSaveStatus('idle');
      expect(root.querySelector('app-ingredient-form')).not.toBeNull();
    });
  });

  describe('delete confirmation', () => {
    it('replaces Supprimer with Confirmer and Annuler, with accessible names', async () => {
      const { click, button } = await render();
      await click('Supprimer');
      expect(button('Supprimer')).toBeUndefined();
      expect(button('Confirmer')?.getAttribute('aria-label')).toBe(
        'Confirmer la suppression de Farine',
      );
      expect(button('Annuler')?.getAttribute('aria-label')).toBe(
        'Annuler la suppression de Farine',
      );
    });

    it('does not emit anything just by asking for deletion', async () => {
      const { click, removals } = await render();
      await click('Supprimer');
      expect(removals).toEqual([]);
    });

    it('emits remove with the id on Confirmer', async () => {
      const { click, removals } = await render();
      await click('Supprimer');
      await click('Confirmer');
      expect(removals).toEqual(['7']);
    });

    it('emits editCancelled when the deletion is cancelled', async () => {
      const { click, cancellations } = await render();
      await click('Supprimer');
      expect(cancellations).toEqual([]);
      await click('Annuler');
      expect(cancellations.length).toBe(1);
    });

    it('returns to view mode on Annuler without emitting anything', async () => {
      const { click, button, removals, updates } = await render();
      await click('Supprimer');
      await click('Annuler');
      expect(button('Supprimer')).toBeDefined();
      expect(button('Confirmer')).toBeUndefined();
      expect(removals).toEqual([]);
      expect(updates).toEqual([]);
    });

    it('disables Confirmer and Annuler while saving', async () => {
      const { click, button, setSaveStatus } = await render();
      await click('Supprimer');
      await setSaveStatus('saving');
      expect(button('Confirmer')?.disabled).toBe(true);
      expect(button('Annuler')?.disabled).toBe(true);
    });

    it('disables Confirmer and Annuler when another write is in progress elsewhere', async () => {
      const { fixture, click, button } = await render();
      await click('Supprimer');
      fixture.componentRef.setInput('otherWriteInProgress', true);
      await fixture.whenStable();
      expect(button('Confirmer')?.disabled).toBe(true);
      expect(button('Annuler')?.disabled).toBe(true);
    });

    it('shows the server error in an alert and keeps the confirmation after a failed delete', async () => {
      const { fixture, root, click, button, setSaveStatus } = await render();
      await click('Supprimer');
      await setSaveStatus('saving');
      await setSaveStatus('error');
      fixture.componentRef.setInput('errorMessage', 'Suppression impossible.');
      await fixture.whenStable();
      expect(root.querySelector('[role="alert"]')?.textContent?.trim()).toBe(
        'Suppression impossible.',
      );
      expect(button('Confirmer')?.disabled).toBe(false);
    });

    it('does not show the server error in view mode', async () => {
      const { root } = await render('error', 'Erreur');
      expect(root.querySelector('[role="alert"]')).toBeNull();
    });
  });
});
