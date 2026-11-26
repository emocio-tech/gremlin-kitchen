import { ComponentFixture, TestBed } from '@angular/core/testing';
import { AllergenEditorComponent } from './allergen-editor.component';
import { SaveStatus } from '../../services/profile-state/profile-state.service';

describe('AllergenEditorComponent', () => {
  let fixture: ComponentFixture<AllergenEditorComponent>;
  let added: string[];
  let removed: string[];

  async function render(
    inputs: {
      allergens?: readonly string[];
      saveStatus?: SaveStatus;
      errorMessage?: string | null;
    } = {},
  ): Promise<HTMLElement> {
    fixture = TestBed.createComponent(AllergenEditorComponent);
    fixture.componentRef.setInput('allergens', inputs.allergens ?? []);
    fixture.componentRef.setInput('saveStatus', inputs.saveStatus ?? 'idle');
    fixture.componentRef.setInput('errorMessage', inputs.errorMessage ?? null);
    added = [];
    removed = [];
    fixture.componentInstance.add.subscribe((name) => added.push(name));
    fixture.componentInstance.remove.subscribe((name) => removed.push(name));
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  async function update(inputs: { allergens?: readonly string[]; errorMessage?: string | null }) {
    if (inputs.allergens) {
      fixture.componentRef.setInput('allergens', inputs.allergens);
    }
    if (inputs.errorMessage !== undefined) {
      fixture.componentRef.setInput('errorMessage', inputs.errorMessage);
    }
    await fixture.whenStable();
  }

  function field(root: HTMLElement): HTMLInputElement {
    return root.querySelector('input') as HTMLInputElement;
  }

  async function type(root: HTMLElement, value: string): Promise<void> {
    const input = field(root);
    input.value = value;
    input.dispatchEvent(new Event('input', { bubbles: true }));
    await fixture.whenStable();
  }

  async function submit(root: HTMLElement): Promise<void> {
    root.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
    await fixture.whenStable();
  }

  function items(root: HTMLElement): string[] {
    return Array.from(root.querySelectorAll('li')).map(
      (item) => item.querySelector('.allergen-name')?.textContent?.trim() ?? '',
    );
  }

  it('should list the allergens in the given order, without reformulation', async () => {
    const root = await render({ allergens: ['fruit a coque', 'lactose', 'arachide'] });

    expect(items(root)).toEqual(['fruit a coque', 'lactose', 'arachide']);
  });

  it('should say that no allergen is declared when the list is empty', async () => {
    const root = await render();

    expect(items(root)).toEqual([]);
    expect(root.textContent).toContain('Aucun allergène');
  });

  it('should have a labelled input', async () => {
    const root = await render();

    const input = field(root);
    expect(root.querySelector(`label[for="${input.id}"]`)).not.toBeNull();
  });

  it('should emit add with the trimmed name on submit', async () => {
    const root = await render();

    await type(root, '  kiwi ');
    await submit(root);

    expect(added).toEqual(['kiwi']);
  });

  it('should emit nothing and show an error for a blank name', async () => {
    const root = await render();

    await type(root, '   ');
    await submit(root);

    expect(added).toEqual([]);
    expect(root.querySelector('.field-error')?.textContent?.trim().length).toBeGreaterThan(0);
  });

  it('should emit nothing and show an error beyond 50 characters', async () => {
    const root = await render();

    await type(root, 'a'.repeat(51));
    await submit(root);

    expect(added).toEqual([]);
    expect(root.querySelector('.field-error')?.textContent).toContain('50');
  });

  it('should emit nothing and show an error when the list already holds 20 allergens', async () => {
    const twenty = Array.from({ length: 20 }, (_, index) => `allergene ${index}`);
    const root = await render({ allergens: twenty });

    await type(root, 'kiwi');
    await submit(root);

    expect(added).toEqual([]);
    expect(root.querySelector('.field-error')?.textContent).toContain('20');
  });

  it('should hide the local error once the input is edited', async () => {
    const root = await render();
    await submit(root);
    expect(root.querySelector('.field-error')).not.toBeNull();

    await type(root, 'k');

    expect(root.querySelector('.field-error')).toBeNull();
  });

  it('should emit remove with the exact displayed name', async () => {
    const root = await render({ allergens: ['arachide', 'lactose'] });

    const buttons = root.querySelectorAll<HTMLButtonElement>('li button');
    buttons[1].click();

    expect(removed).toEqual(['lactose']);
  });

  it('should clear the input when the list changes after a successful add', async () => {
    const root = await render({ allergens: ['arachide'] });
    await type(root, 'kiwi');

    await update({ allergens: ['arachide', 'kiwi'] });

    expect(field(root).value).toBe('');
  });

  it('should keep the typed text when the list is unchanged (failed save)', async () => {
    const root = await render({ allergens: ['arachide'] });
    await type(root, 'kiwi');

    await update({ errorMessage: 'Erreur du serveur' });

    expect(field(root).value).toBe('kiwi');
  });

  it('should show the server error message in an alert', async () => {
    const root = await render({ errorMessage: 'Erreur du serveur' });

    expect(root.querySelector('.form-error')?.textContent).toContain('Erreur du serveur');
    expect(root.querySelector('.form-error')?.getAttribute('role')).toBe('alert');
  });

  it('should disable the buttons and ignore submissions while saving', async () => {
    const root = await render({ allergens: ['arachide'], saveStatus: 'saving' });
    await type(root, 'kiwi');

    await submit(root);

    expect(added).toEqual([]);
    for (const button of Array.from(root.querySelectorAll('button'))) {
      expect(button.disabled).toBe(true);
    }
  });
});
