import { TestBed } from '@angular/core/testing';
import { GenerationError, GenerationStatus, Recipe } from '../../../../core/contract/recipe.models';
import { RECIPE_ERROR_MESSAGES } from '../../services/recipe-error-messages/recipe-error-messages';
import {
  PantryAvailability,
  RecipeGenerationPanelComponent,
} from './recipe-generation-panel.component';

const RECIPES: readonly Recipe[] = [
  {
    title: 'Omelette',
    servings: 2,
    prepTimeMinutes: 5,
    cookTimeMinutes: 5,
    ingredients: [{ name: 'œuf', quantity: 4, unit: 'unit' }],
    steps: ['Battre les œufs.', 'Cuire.'],
  },
  {
    title: 'Gratin',
    servings: 4,
    prepTimeMinutes: 15,
    cookTimeMinutes: 30,
    ingredients: [{ name: 'pomme de terre', quantity: 800, unit: 'g' }],
    steps: ['Éplucher.', 'Enfourner.'],
  },
];

interface Inputs {
  pantryStatus: PantryAvailability;
  status: GenerationStatus;
  recipes: readonly Recipe[];
  notices: readonly string[];
  error: GenerationError | null;
  craving: string;
  cravingRemaining: number;
  isCravingTooLong: boolean;
  canGenerateWithoutCraving: boolean;
}

describe('RecipeGenerationPanelComponent', () => {
  async function render(overrides: Partial<Inputs> = {}) {
    const inputs: Inputs = {
      pantryStatus: 'ready',
      status: 'idle',
      recipes: [],
      notices: [],
      error: null,
      craving: '',
      cravingRemaining: 200,
      isCravingTooLong: false,
      canGenerateWithoutCraving: false,
      ...overrides,
    };
    const fixture = TestBed.createComponent(RecipeGenerationPanelComponent);
    for (const [name, value] of Object.entries(inputs)) {
      fixture.componentRef.setInput(name, value);
    }
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;
    return {
      fixture,
      element,
      button: element.querySelector('button') as HTMLButtonElement,
      text: element.textContent ?? '',
    };
  }

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [RecipeGenerationPanelComponent],
    }).compileComponents();
  });

  it('renders an enabled "Générer des recettes" button when pantry is ready and idle', async () => {
    const { button } = await render();

    expect(button.type).toBe('button');
    expect(button.textContent?.trim()).toBe('Générer des recettes');
    expect(button.disabled).toBe(false);
    expect(button.hasAttribute('aria-busy')).toBe(false);
  });

  it('emits generateRequested on click', async () => {
    const { fixture, button } = await render();
    let emissions = 0;
    fixture.componentInstance.generateRequested.subscribe(() => emissions++);

    button.click();

    expect(emissions).toBe(1);
  });

  it('shows the loading text in a polite live region, disables the button and sets aria-busy', async () => {
    const { element, button } = await render({ status: 'loading' });
    const live = element.querySelector('[aria-live="polite"]');

    expect(live?.textContent).toContain('Génération en cours…');
    expect(button.disabled).toBe(true);
    expect(button.getAttribute('aria-busy')).toBe('true');
  });

  it('keeps an empty live region when not loading', async () => {
    const { element } = await render();
    const live = element.querySelector('[aria-live="polite"]');

    expect(live).not.toBeNull();
    expect(live?.textContent).not.toContain('Génération en cours…');
    expect(element.textContent).not.toContain('Génération en cours…');
  });

  it('shows the empty pantry message and disables the button', async () => {
    const { button, text } = await render({ pantryStatus: 'empty' });

    expect(text).toContain(
      'Votre garde-manger est vide : ajoutez des ingrédients pour générer des recettes.',
    );
    expect(button.disabled).toBe(true);
  });

  it('shows the unavailable pantry message and disables the button', async () => {
    const { button, text } = await render({ pantryStatus: 'unavailable' });

    expect(text).toContain(
      "Le garde-manger n'a pas pu être chargé : impossible de générer des recettes.",
    );
    expect(button.disabled).toBe(true);
  });

  it('disables the button without extra message while the pantry is loading', async () => {
    const { button, text } = await render({ pantryStatus: 'loading' });

    expect(button.disabled).toBe(true);
    expect(text).not.toContain('garde-manger est vide');
    expect(text).not.toContain("n'a pas pu être chargé");
  });

  it('renders one recipe card per recipe on success', async () => {
    const { element } = await render({ status: 'success', recipes: RECIPES });
    const cards = element.querySelectorAll('app-recipe-card');

    expect(cards.length).toBe(2);
    expect(Array.from(element.querySelectorAll('h3')).map((h) => h.textContent?.trim())).toEqual([
      'Omelette',
      'Gratin',
    ]);
  });

  it('shows a notice next to the recipes, before them', async () => {
    const { element } = await render({
      status: 'success',
      recipes: RECIPES,
      notices: ['Un ingrédient a été ignoré.'],
    });
    const notices = element.querySelector('app-generation-notices') as Element;
    const firstCard = element.querySelector('app-recipe-card') as Element;

    expect(notices.textContent).toContain('Un ingrédient a été ignoré.');
    expect(element.querySelectorAll('app-recipe-card').length).toBe(2);
    expect(
      notices.compareDocumentPosition(firstCard) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy();
  });

  it('shows several notices in the received order', async () => {
    const { element } = await render({
      status: 'success',
      recipes: RECIPES,
      notices: ['Deuxième.', 'Première.'],
    });

    expect(
      Array.from(element.querySelectorAll('app-generation-notices li')).map((li) =>
        li.textContent?.trim(),
      ),
    ).toEqual(['Deuxième.', 'Première.']);
  });

  it('shows no notice area at all without notice, and still shows the recipes', async () => {
    const { element } = await render({ status: 'success', recipes: RECIPES, notices: [] });

    expect(element.querySelector('app-generation-notices')).toBeNull();
    expect(element.querySelectorAll('app-recipe-card').length).toBe(2);
  });

  it('renders no card without recipes', async () => {
    const { element } = await render();

    expect(element.querySelectorAll('app-recipe-card').length).toBe(0);
  });

  it('renders each notice as received, in order, alongside the recipes (T013)', async () => {
    const { element } = await render({
      status: 'success',
      recipes: RECIPES,
      notices: [
        "L'ingrédient « lait de coco » n'a pas été utilisé.",
        "L'ingrédient « persil » n'a pas été utilisé.",
      ],
    });

    const noticeTexts = Array.from(element.querySelectorAll('.generation-notice')).map((notice) =>
      notice.textContent?.trim(),
    );
    expect(noticeTexts).toEqual([
      "L'ingrédient « lait de coco » n'a pas été utilisé.",
      "L'ingrédient « persil » n'a pas été utilisé.",
    ]);
    expect(element.querySelectorAll('app-recipe-card').length).toBe(2);
  });

  it('renders no notice when notices is empty (T013)', async () => {
    const { element } = await render({ notices: [] });

    expect(element.querySelectorAll('.generation-notice').length).toBe(0);
  });

  const errors: GenerationError[] = [
    'GENERATION_IMPOSSIBLE',
    'MODEL_RESPONSE_INVALID',
    'SERVICE_UNAVAILABLE',
    'UNKNOWN',
  ];

  for (const error of errors) {
    it(`shows the dedicated alert message for ${error}`, async () => {
      const { element } = await render({ status: 'error', error });
      const alert = element.querySelector('[role="alert"]');

      expect(alert?.textContent?.trim()).toBe(RECIPE_ERROR_MESSAGES[error]);
    });
  }

  it('uses a distinct alert text for each error', async () => {
    const texts = new Set<string>();
    for (const error of errors) {
      const { element } = await render({ status: 'error', error });
      texts.add(element.querySelector('[role="alert"]')?.textContent?.trim() ?? '');
    }

    expect(texts.size).toBe(4);
  });

  it('keeps previous recipes below the alert when in error', async () => {
    const { element } = await render({
      status: 'error',
      error: 'UNKNOWN',
      recipes: RECIPES,
    });
    const alert = element.querySelector('[role="alert"]') as Element;
    const firstCard = element.querySelector('app-recipe-card') as Element;

    expect(element.querySelectorAll('app-recipe-card').length).toBe(2);
    expect(
      alert.compareDocumentPosition(firstCard) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy();
  });

  it('shows no alert without error', async () => {
    const { element } = await render({ status: 'success', recipes: RECIPES });

    expect(element.querySelector('[role="alert"]')).toBeNull();
  });

  it('exposes a status modifier class', async () => {
    for (const status of ['idle', 'loading', 'success', 'error'] as const) {
      const { element } = await render({ status });

      expect(element.querySelector(`section.generation--${status}`)).not.toBeNull();
    }
  });

  it('contains only French user-facing texts', async () => {
    const { text } = await render({ status: 'error', error: 'SERVICE_UNAVAILABLE' });

    expect(text).not.toMatch(/\b(Generate|Loading|Error|Retry|empty)\b/);
  });

  describe('craving field', () => {
    function textarea(element: HTMLElement): HTMLTextAreaElement {
      return element.querySelector('textarea') as HTMLTextAreaElement;
    }

    it('renders a labelled 2-row textarea without maxlength (T015, T050)', async () => {
      const { element } = await render();
      const field = textarea(element);
      const label = element.querySelector(`label[for="${field.id}"]`);

      expect(field.id).not.toBe('');
      expect(label?.textContent?.trim()).toBe('Votre envie du moment (facultatif)');
      expect(field.rows).toBe(2);
      expect(field.hasAttribute('maxlength')).toBe(false);
    });

    it('displays the craving input (T015)', async () => {
      const { element } = await render({ craving: 'un gâteau' });

      expect(textarea(element).value).toBe('un gâteau');
    });

    it('emits cravingChanged with the typed text (T015)', async () => {
      const { fixture, element } = await render();
      const emitted: string[] = [];
      fixture.componentInstance.cravingChanged.subscribe((text) => emitted.push(text));
      const field = textarea(element);

      field.value = 'une soupe';
      field.dispatchEvent(new Event('input'));

      expect(emitted).toEqual(['une soupe']);
    });

    it('shows the remaining counter linked by aria-describedby (T050)', async () => {
      const { element } = await render({ cravingRemaining: 191 });
      const field = textarea(element);
      const counter = element.querySelector(`#${field.getAttribute('aria-describedby')}`);

      expect(counter?.textContent?.trim()).toBe('191 caractères restants');
    });

    it('never shows a negative remaining counter over the limit (T050)', async () => {
      const { element } = await render({ cravingRemaining: -7, isCravingTooLong: true });
      const field = textarea(element);
      const counter = element.querySelector(`#${field.getAttribute('aria-describedby')}`);

      expect(counter?.textContent?.trim()).toBe('Limite dépassée');
      expect(counter?.textContent).not.toContain('-');
    });

    it('shows no overflow alert and keeps the button enabled within the limit (T050)', async () => {
      const { element, button } = await render({ cravingRemaining: 0 });

      expect(element.querySelector('[role="alert"]')).toBeNull();
      expect(button.disabled).toBe(false);
    });

    it('shows the overflow alert and disables the main button over the limit (T050)', async () => {
      const { element, button } = await render({ cravingRemaining: -3, isCravingTooLong: true });

      expect(element.querySelector('[role="alert"]')?.textContent?.trim()).toBe(
        "L'envie dépasse de 3 caractères",
      );
      expect(button.disabled).toBe(true);
      expect(textarea(element).hasAttribute('maxlength')).toBe(false);
    });

    it('uses the singular for a single character over the limit (T050)', async () => {
      const { element } = await render({ cravingRemaining: -1, isCravingTooLong: true });

      expect(element.querySelector('[role="alert"]')?.textContent?.trim()).toBe(
        "L'envie dépasse de 1 caractère",
      );
    });

    it('shows the INVALID_REQUEST message (T037)', async () => {
      const { element } = await render({ status: 'error', error: 'INVALID_REQUEST' });

      expect(element.querySelector('[role="alert"]')?.textContent?.trim()).toBe(
        RECIPE_ERROR_MESSAGES.INVALID_REQUEST,
      );
    });
  });

  describe('generate without craving', () => {
    function withoutCravingButton(element: HTMLElement): HTMLButtonElement | undefined {
      return Array.from(element.querySelectorAll('button')).find(
        (candidate) => candidate.textContent?.trim() === 'Générer sans envie',
      );
    }

    it('is hidden by default (T039)', async () => {
      const { element } = await render({ status: 'error', error: 'GENERATION_IMPOSSIBLE' });

      expect(withoutCravingButton(element)).toBeUndefined();
    });

    it('is shown when canGenerateWithoutCraving is true and emits on click (T039)', async () => {
      const { fixture, element } = await render({
        status: 'error',
        error: 'GENERATION_IMPOSSIBLE',
        canGenerateWithoutCraving: true,
      });
      let emissions = 0;
      fixture.componentInstance.generateWithoutCravingRequested.subscribe(() => emissions++);

      const button = withoutCravingButton(element);
      button?.click();

      expect(button?.type).toBe('button');
      expect(emissions).toBe(1);
    });

    it('does not render a "close recipes" button (T039)', async () => {
      const { element } = await render({
        status: 'error',
        error: 'GENERATION_IMPOSSIBLE',
        canGenerateWithoutCraving: true,
      });
      const labels = Array.from(element.querySelectorAll('button')).map((b) =>
        b.textContent?.trim(),
      );

      expect(labels).toEqual(['Générer des recettes', 'Générer sans envie']);
    });

    for (const pantryStatus of ['empty', 'unavailable'] as const) {
      it(`is disabled when pantryStatus is ${pantryStatus} even if not loading`, async () => {
        const { element } = await render({
          status: 'error',
          error: 'GENERATION_IMPOSSIBLE',
          canGenerateWithoutCraving: true,
          pantryStatus,
        });

        expect(withoutCravingButton(element)?.disabled).toBe(true);
      });
    }

    it('stays enabled when the pantry is ready and not loading', async () => {
      const { element } = await render({
        status: 'error',
        error: 'GENERATION_IMPOSSIBLE',
        canGenerateWithoutCraving: true,
        pantryStatus: 'ready',
      });

      expect(withoutCravingButton(element)?.disabled).toBe(false);
    });
  });
});
