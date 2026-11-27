import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { RecipesComponent } from './recipes.component';
import { GENERATE_RECIPES_PATH } from '../../services/recipe-generation-api/recipe-generation-api.service';

const BASE = 'http://localhost:8080';
const PANTRY_URL = `${BASE}/api/pantry`;

describe('RecipesComponent', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [RecipesComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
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

    /** Mounts the page and answers the pantry request: 'error' fails it, otherwise it returns the ingredients. */
    async function renderWithGenerateButton(pantry: readonly unknown[] | 'error') {
      const fixture = TestBed.createComponent(RecipesComponent);
      const request = http.expectOne(PANTRY_URL);
      if (pantry === 'error') {
        request.flush({ code: 'X', message: 'x' }, { status: 500, statusText: 'x' });
      } else {
        request.flush({ ingredients: pantry });
      }
      await fixture.whenStable();
      const compiled = fixture.nativeElement as HTMLElement;
      const button = () =>
        compiled.querySelector('app-recipe-generation-panel button') as HTMLButtonElement;
      return { fixture, compiled, button };
    }

    it('should display the generate button', async () => {
      const { compiled, button } = await renderWithGenerateButton([...PANTRY]);

      expect(compiled.querySelector('h1')?.textContent).toContain('Recettes');
      expect(button().textContent).toContain('Générer des recettes');
    });

    it('should call the API once and display the recipes after a click', async () => {
      const { fixture, compiled, button } = await renderWithGenerateButton([...PANTRY]);

      button().click();
      await fixture.whenStable();
      http.expectOne(`${BASE}${GENERATE_RECIPES_PATH}`).flush(RECIPES_BODY);
      await fixture.whenStable();

      expect(compiled.querySelector('app-recipe-card h3')?.textContent).toContain('Omelette');
    });

    it('should display the notices of the response next to the recipes, in order', async () => {
      const { fixture, compiled, button } = await renderWithGenerateButton([...PANTRY]);

      button().click();
      await fixture.whenStable();
      http
        .expectOne(`${BASE}${GENERATE_RECIPES_PATH}`)
        .flush({ ...RECIPES_BODY, notices: ['Premier avis.', 'Second avis.'] });
      await fixture.whenStable();

      expect(compiled.querySelector('app-recipe-card h3')?.textContent).toContain('Omelette');
      expect(
        Array.from(compiled.querySelectorAll('app-generation-notices li')).map((li) =>
          li.textContent?.trim(),
        ),
      ).toEqual(['Premier avis.', 'Second avis.']);
    });

    it('should display no notice area when the response has no notice', async () => {
      const { fixture, compiled, button } = await renderWithGenerateButton([...PANTRY]);

      button().click();
      await fixture.whenStable();
      http.expectOne(`${BASE}${GENERATE_RECIPES_PATH}`).flush(RECIPES_BODY);
      await fixture.whenStable();

      expect(compiled.querySelector('app-recipe-card')).not.toBeNull();
      expect(compiled.querySelector('app-generation-notices')).toBeNull();
    });

    it('should send a single request on a quick double click and disable the button', async () => {
      const { fixture, compiled, button } = await renderWithGenerateButton([...PANTRY]);

      button().click();
      button().click();
      await fixture.whenStable();

      http.expectOne(`${BASE}${GENERATE_RECIPES_PATH}`);
      expect(button().disabled).toBe(true);
      expect(compiled.textContent).toContain('Génération en cours…');
    });

    function typeCraving(compiled: HTMLElement, text: string): HTMLTextAreaElement {
      const field = compiled.querySelector('textarea') as HTMLTextAreaElement;
      field.value = text;
      field.dispatchEvent(new Event('input'));
      return field;
    }

    it('should send {} when generating without typing a craving (T027)', async () => {
      const { fixture, button } = await renderWithGenerateButton([...PANTRY]);

      button().click();
      await fixture.whenStable();

      expect(http.expectOne(`${BASE}${GENERATE_RECIPES_PATH}`).request.body).toEqual({});
    });

    it('should send the typed craving (T023)', async () => {
      const { fixture, compiled, button } = await renderWithGenerateButton([...PANTRY]);

      typeCraving(compiled, 'je veux un gâteau');
      button().click();
      await fixture.whenStable();

      expect(http.expectOne(`${BASE}${GENERATE_RECIPES_PATH}`).request.body).toEqual({
        craving: 'je veux un gâteau',
      });
    });

    it('should keep the craving and offer to generate without it after GENERATION_IMPOSSIBLE (T045)', async () => {
      const { fixture, compiled, button } = await renderWithGenerateButton([...PANTRY]);
      const field = typeCraving(compiled, 'je veux un gâteau');
      button().click();
      await fixture.whenStable();
      http
        .expectOne(`${BASE}${GENERATE_RECIPES_PATH}`)
        .flush({ code: 'GENERATION_IMPOSSIBLE', message: 'x' }, { status: 422, statusText: 'x' });
      await fixture.whenStable();

      expect(field.value).toBe('je veux un gâteau');
      const without = Array.from(compiled.querySelectorAll('button')).find(
        (b) => b.textContent?.trim() === 'Générer sans envie',
      ) as HTMLButtonElement;
      without.click();
      await fixture.whenStable();

      expect(http.expectOne(`${BASE}${GENERATE_RECIPES_PATH}`).request.body).toEqual({});
      expect(field.value).toBe('');
    });

    it('should disable the button and not send when the craving is too long (T054)', async () => {
      const { fixture, compiled, button } = await renderWithGenerateButton([...PANTRY]);

      typeCraving(compiled, 'a'.repeat(201));
      await fixture.whenStable();
      button().click();

      expect(button().disabled).toBe(true);
      expect(compiled.querySelector('[role="alert"]')?.textContent).toContain(
        "L'envie dépasse de 1 caractère",
      );
      http.expectNone(`${BASE}${GENERATE_RECIPES_PATH}`);
    });

    it('should disable the button when the pantry is empty', async () => {
      const { compiled, button } = await renderWithGenerateButton([]);

      expect(button().disabled).toBe(true);
      expect(compiled.textContent).toContain('Votre garde-manger est vide : ajoutez');
    });

    it('should disable the button when the pantry failed to load', async () => {
      const { compiled, button } = await renderWithGenerateButton('error');

      expect(button().disabled).toBe(true);
      expect(compiled.textContent).toContain("Le garde-manger n'a pas pu être chargé");
    });

    it('should show a service unavailable alert then recover on retry', async () => {
      const { fixture, compiled, button } = await renderWithGenerateButton([...PANTRY]);

      button().click();
      await fixture.whenStable();
      http
        .expectOne(`${BASE}${GENERATE_RECIPES_PATH}`)
        .flush({ code: 'SERVICE_UNAVAILABLE', message: 'x' }, { status: 503, statusText: 'x' });
      await fixture.whenStable();
      expect(compiled.querySelector('[role="alert"]')?.textContent).toContain('indisponible');
      expect(button().disabled).toBe(false);

      button().click();
      await fixture.whenStable();
      http.expectOne(`${BASE}${GENERATE_RECIPES_PATH}`).flush(RECIPES_BODY);
      await fixture.whenStable();

      expect(compiled.querySelector('app-recipe-generation-panel [role="alert"]')).toBeNull();
      expect(compiled.querySelector('app-recipe-card')).not.toBeNull();
    });

    it('should show the generic error without throwing on a non-conforming response', async () => {
      const { fixture, compiled, button } = await renderWithGenerateButton([...PANTRY]);

      button().click();
      await fixture.whenStable();
      http.expectOne(`${BASE}${GENERATE_RECIPES_PATH}`).flush({ recipes: [{ title: 1 }] });
      await fixture.whenStable();

      expect(compiled.querySelector('[role="alert"]')?.textContent).toContain(
        'Une erreur est survenue',
      );
    });
  });

  describe('pantry freshness (FR-026)', () => {
    it('should read the pantry again each time the page is created', async () => {
      const first = TestBed.createComponent(RecipesComponent);
      http.expectOne(PANTRY_URL).flush({ ingredients: [] });
      await first.whenStable();
      first.destroy();

      const second = TestBed.createComponent(RecipesComponent);
      http.expectOne(PANTRY_URL).flush({ ingredients: [{ name: 'Œufs' }] });
      await second.whenStable();

      const button = (second.nativeElement as HTMLElement).querySelector(
        'app-recipe-generation-panel button',
      ) as HTMLButtonElement;
      expect(button.disabled).toBe(false);
    });

    it('should not poll the pantry while the page stays displayed', async () => {
      const fixture = TestBed.createComponent(RecipesComponent);
      http.expectOne(PANTRY_URL).flush({ ingredients: [] });
      await fixture.whenStable();

      fixture.detectChanges();
      await fixture.whenStable();

      http.expectNone(PANTRY_URL);
      const button = (fixture.nativeElement as HTMLElement).querySelector(
        'app-recipe-generation-panel button',
      ) as HTMLButtonElement;
      expect(button.disabled).toBe(true);
    });
  });
});
