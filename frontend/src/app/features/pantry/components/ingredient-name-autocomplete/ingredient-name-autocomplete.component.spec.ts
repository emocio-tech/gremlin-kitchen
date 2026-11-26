import { ComponentFixture, TestBed } from '@angular/core/testing';
import { IngredientNameAutocompleteComponent } from './ingredient-name-autocomplete.component';

describe('IngredientNameAutocompleteComponent', () => {
  let fixture: ComponentFixture<IngredientNameAutocompleteComponent>;
  let root: HTMLElement;
  let valueChanges: string[];
  let chosen: string[];

  async function render(inputs: Record<string, unknown> = {}) {
    fixture = TestBed.createComponent(IngredientNameAutocompleteComponent);
    const defaults = { value: '', suggestions: [], label: 'Nom', inputId: 'name' };
    for (const [key, val] of Object.entries({ ...defaults, ...inputs })) {
      fixture.componentRef.setInput(key, val);
    }
    valueChanges = [];
    chosen = [];
    fixture.componentInstance.valueChange.subscribe((v) => valueChanges.push(v));
    fixture.componentInstance.suggestionChosen.subscribe((v) => chosen.push(v));
    await fixture.whenStable();
    root = fixture.nativeElement as HTMLElement;
  }

  const input = () => root.querySelector('input') as HTMLInputElement;
  const listbox = () => root.querySelector('[role="listbox"]');
  const options = () => Array.from(root.querySelectorAll<HTMLElement>('[role="option"]'));
  const liveRegion = () => root.querySelector('[aria-live="polite"]') as HTMLElement;

  async function type(text: string) {
    input().focus();
    input().value = text;
    input().dispatchEvent(new Event('input'));
    fixture.componentRef.setInput('value', text);
    await fixture.whenStable();
  }

  async function press(key: string) {
    const event = new KeyboardEvent('keydown', { key, bubbles: true, cancelable: true });
    input().dispatchEvent(event);
    await fixture.whenStable();
    return event;
  }

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [IngredientNameAutocompleteComponent],
    }).compileComponents();
  });

  it('associates the label with the input', async () => {
    await render({ label: 'Nom de l’ingrédient', inputId: 'ingredient-name' });
    const label = root.querySelector('label') as HTMLLabelElement;

    expect(label.htmlFor).toBe('ingredient-name');
    expect(input().id).toBe('ingredient-name');
    expect(label.textContent?.trim()).toBe('Nom de l’ingrédient');
  });

  it('exposes the ARIA combobox attributes on the input', async () => {
    await render();

    expect(input().getAttribute('role')).toBe('combobox');
    expect(input().getAttribute('aria-autocomplete')).toBe('list');
    expect(input().getAttribute('aria-expanded')).toBe('false');
    expect(input().getAttribute('autocomplete')).toBe('off');
    expect(input().getAttribute('aria-invalid')).toBe('false');
  });

  it('forwards invalid and describedBy', async () => {
    await render({ invalid: true, describedBy: 'name-error' });

    expect(input().getAttribute('aria-invalid')).toBe('true');
    expect(input().getAttribute('aria-describedby')).toBe('name-error');
  });

  it('does not set aria-describedby when describedBy is null', async () => {
    await render({ describedBy: null });

    expect(input().hasAttribute('aria-describedby')).toBe(false);
  });

  it('hides the list under 2 characters', async () => {
    await render({ suggestions: ['Tomate'] });
    await type('t');

    expect(listbox()).toBeNull();
    expect(input().getAttribute('aria-expanded')).toBe('false');
  });

  it('hides the list without error when there are no suggestions', async () => {
    await render({ suggestions: [] });
    await type('xyz');

    expect(listbox()).toBeNull();
    expect(root.querySelector('[role="alert"]')).toBeNull();
  });

  it('shows one option per suggestion from 2 characters', async () => {
    await render({ suggestions: ['Tomate', 'Tomme', 'Tofu'] });
    await type('to');

    expect(listbox()).not.toBeNull();
    expect(options().map((o) => o.textContent?.trim())).toEqual(['Tomate', 'Tomme', 'Tofu']);
    expect(input().getAttribute('aria-expanded')).toBe('true');
    expect(input().getAttribute('aria-controls')).toBe(listbox()?.id);
  });

  it('derives unique ids from inputId', async () => {
    await render({ inputId: 'a', suggestions: ['Tomate', 'Tofu'] });
    await type('to');

    const ids = options().map((o) => o.id);
    expect(new Set(ids).size).toBe(2);
    expect(listbox()?.id).toContain('a');
    ids.forEach((id) => expect(id).toContain('a'));
  });

  it('emits valueChange on every keystroke', async () => {
    await render();
    await type('t');
    await type('to');

    expect(valueChanges).toEqual(['t', 'to']);
  });

  it('moves the active option with ArrowDown and updates aria-activedescendant', async () => {
    await render({ suggestions: ['Tomate', 'Tofu'] });
    await type('to');
    expect(input().hasAttribute('aria-activedescendant')).toBe(false);

    await press('ArrowDown');
    expect(input().getAttribute('aria-activedescendant')).toBe(options()[0].id);
    expect(options()[0].getAttribute('aria-selected')).toBe('true');
    expect(options()[1].getAttribute('aria-selected')).toBe('false');

    await press('ArrowDown');
    expect(input().getAttribute('aria-activedescendant')).toBe(options()[1].id);
  });

  it('wraps around with ArrowDown and ArrowUp', async () => {
    await render({ suggestions: ['Tomate', 'Tofu'] });
    await type('to');

    await press('ArrowDown');
    await press('ArrowDown');
    await press('ArrowDown');
    expect(input().getAttribute('aria-activedescendant')).toBe(options()[0].id);

    await press('ArrowUp');
    expect(input().getAttribute('aria-activedescendant')).toBe(options()[1].id);
  });

  it('picks the active option on Enter and prevents form submission', async () => {
    await render({ suggestions: ['Tomate', 'Tofu'] });
    await type('to');
    await press('ArrowDown');

    const event = await press('Enter');

    expect(event.defaultPrevented).toBe(true);
    expect(chosen).toEqual(['Tomate']);
    expect(valueChanges.at(-1)).toBe('Tomate');
    expect(listbox()).toBeNull();
  });

  it('does not swallow Enter when no option is active', async () => {
    await render({ suggestions: ['Tomate'] });
    await type('to');

    const event = await press('Enter');

    expect(event.defaultPrevented).toBe(false);
    expect(chosen).toEqual([]);
  });

  it('does not swallow Enter when the list is closed', async () => {
    await render();
    await type('t');

    const event = await press('Enter');

    expect(event.defaultPrevented).toBe(false);
  });

  it('closes the list on Escape', async () => {
    await render({ suggestions: ['Tomate'] });
    await type('to');

    await press('Escape');

    expect(listbox()).toBeNull();
    expect(input().getAttribute('aria-expanded')).toBe('false');
  });

  it('picks an option on click and closes the list', async () => {
    await render({ suggestions: ['Tomate', 'Tofu'] });
    await type('to');

    options()[1].click();
    await fixture.whenStable();

    expect(chosen).toEqual(['Tofu']);
    expect(valueChanges.at(-1)).toBe('Tofu');
    expect(listbox()).toBeNull();
  });

  it('keeps focus on the input when pressing an option (mousedown prevented)', async () => {
    await render({ suggestions: ['Tomate'] });
    await type('to');

    const event = new MouseEvent('mousedown', { bubbles: true, cancelable: true });
    options()[0].dispatchEvent(event);

    expect(event.defaultPrevented).toBe(true);
  });

  it('closes the list on blur', async () => {
    await render({ suggestions: ['Tomate'] });
    await type('to');

    input().dispatchEvent(new Event('blur'));
    await fixture.whenStable();

    expect(listbox()).toBeNull();
  });

  it('announces the suggestion count in the live region', async () => {
    await render({ suggestions: ['Tomate', 'Tomme', 'Tofu'] });
    await type('to');

    expect(liveRegion().textContent?.trim()).toBe('3 suggestions disponibles');
  });

  it('announces a singular count', async () => {
    await render({ suggestions: ['Tomate'] });
    await type('to');

    expect(liveRegion().textContent?.trim()).toBe('1 suggestion disponible');
  });

  it('announces "Aucune suggestion" when empty from 2 characters', async () => {
    await render({ suggestions: [] });
    await type('zz');

    expect(liveRegion().textContent?.trim()).toBe('Aucune suggestion');
  });

  it('announces nothing under 2 characters', async () => {
    await render({ suggestions: ['Tomate'] });
    await type('t');

    expect(liveRegion().textContent?.trim()).toBe('');
  });

  it('never alters free text typed by the user', async () => {
    await render({ suggestions: ['Tomate'] });
    await type('Tomatte maison');

    expect(input().value).toBe('Tomatte maison');
    expect(valueChanges).toEqual(['Tomatte maison']);
    expect(chosen).toEqual([]);
  });
});
