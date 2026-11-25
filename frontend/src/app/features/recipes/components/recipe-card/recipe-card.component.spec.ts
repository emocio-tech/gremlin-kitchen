import { readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { TestBed } from '@angular/core/testing';
import { GenerateRecipesResponse, Recipe } from '../../../../core/contract/recipe.models';
import { RecipeCardComponent } from './recipe-card.component';

// `ng test` runs from frontend/: the contract examples live next to it.
const EXAMPLE_FILE = join(
  resolve(process.cwd(), '..', 'contract'),
  'examples',
  'valid',
  'generate-response-multiple-recipes.json',
);
const exampleRecipes: readonly Recipe[] = (
  JSON.parse(readFileSync(EXAMPLE_FILE, 'utf8')) as GenerateRecipesResponse
).recipes;

describe('RecipeCardComponent', () => {
  async function render(recipe: Recipe): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(RecipeCardComponent);
    fixture.componentRef.setInput('recipe', recipe);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  function texts(elements: NodeListOf<Element>): string[] {
    return Array.from(elements).map(
      (element) => element.textContent?.replace(/\s+/g, ' ').trim() ?? '',
    );
  }

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [RecipeCardComponent] }).compileComponents();
  });

  it('renders the title in an h3 inside an article', async () => {
    const element = await render(exampleRecipes[0]);

    expect(element.querySelector('article')).not.toBeNull();
    expect(element.querySelector('h3')?.textContent?.trim()).toBe(exampleRecipes[0].title);
  });

  it('renders servings, preparation and cooking times', async () => {
    const element = await render(exampleRecipes[0]);
    const text = element.textContent ?? '';

    expect(text).toContain('2 couverts');
    expect(text).toContain('Préparation : 10 min');
    expect(text).toContain('Cuisson : 8 min');
  });

  it('uses the singular for a single serving', async () => {
    const element = await render({ ...exampleRecipes[0], servings: 1 });
    const text = element.textContent ?? '';

    expect(text).toContain('1 couvert');
    expect(text).not.toContain('1 couverts');
  });

  it('renders ingredients as "quantity unit name" in a list', async () => {
    const element = await render(exampleRecipes[0]);

    expect(texts(element.querySelectorAll('ul li'))).toEqual([
      '4 œuf',
      '150 g champignon de Paris',
      '50 g gruyère râpé',
      '1 c. à soupe beurre',
    ]);
  });

  it('formats decimal quantities with a French comma', async () => {
    const element = await render({
      ...exampleRecipes[0],
      ingredients: [{ name: 'farine', quantity: 1.5, unit: 'kg' }],
    });

    expect(texts(element.querySelectorAll('ul li'))).toEqual(['1,5 kg farine']);
  });

  it('renders steps in order in an ordered list', async () => {
    const element = await render(exampleRecipes[0]);

    expect(texts(element.querySelectorAll('ol li'))).toEqual([...exampleRecipes[0].steps]);
  });

  it('renders a very long title and many steps without losing content', async () => {
    const longTitle = 'Gratin '.repeat(60).trim();
    const steps = Array.from({ length: 30 }, (_, index) => `Étape numéro ${index + 1}.`);
    const element = await render({ ...exampleRecipes[0], title: longTitle, steps });

    expect(element.querySelector('h3')?.textContent?.trim()).toBe(longTitle);
    expect(texts(element.querySelectorAll('ol li'))).toEqual(steps);
  });
});
