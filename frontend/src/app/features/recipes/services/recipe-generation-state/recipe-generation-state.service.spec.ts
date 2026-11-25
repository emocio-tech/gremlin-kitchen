import { TestBed } from '@angular/core/testing';
import { Subject } from 'rxjs';
import { GenerationError, Recipe } from '../../../../core/contract/recipe.models';
import { RecipeGenerationApiService } from '../recipe-generation-api/recipe-generation-api.service';
import { RecipeGenerationStateService } from './recipe-generation-state.service';

function recipe(title: string): Recipe {
  return {
    title,
    servings: 2,
    prepTimeMinutes: 5,
    cookTimeMinutes: 10,
    ingredients: [{ name: 'Riz', quantity: 1, unit: 'kg' }],
    steps: ['Cuire'],
  };
}

describe('RecipeGenerationStateService', () => {
  let response$: Subject<readonly Recipe[]>;
  let generate: ReturnType<typeof vi.fn>;

  function createService(): RecipeGenerationStateService {
    TestBed.configureTestingModule({
      providers: [
        RecipeGenerationStateService,
        { provide: RecipeGenerationApiService, useValue: { generate } },
      ],
    });
    return TestBed.inject(RecipeGenerationStateService);
  }

  beforeEach(() => {
    response$ = new Subject<readonly Recipe[]>();
    generate = vi.fn(() => response$);
  });

  it('should start idle with no recipes and no error', () => {
    const service = createService();

    expect(service.status()).toBe('idle');
    expect(service.recipes()).toEqual([]);
    expect(service.error()).toBeNull();
    expect(service.isLoading()).toBe(false);
    expect(generate).not.toHaveBeenCalled();
  });

  it('should be loading until the response arrives, then success with the recipes', () => {
    const service = createService();

    service.generate();
    expect(service.status()).toBe('loading');
    expect(service.isLoading()).toBe(true);

    response$.next([recipe('A')]);

    expect(service.status()).toBe('success');
    expect(service.isLoading()).toBe(false);
    expect(service.recipes()).toEqual([recipe('A')]);
    expect(service.error()).toBeNull();
  });

  it('should replace the recipes on a second successful generation', () => {
    const service = createService();
    service.generate();
    response$.next([recipe('A')]);
    response$ = new Subject<readonly Recipe[]>();

    service.generate();
    expect(service.recipes()).toEqual([recipe('A')]);
    response$.next([recipe('B'), recipe('C')]);

    expect(service.recipes()).toEqual([recipe('B'), recipe('C')]);
    expect(service.status()).toBe('success');
  });

  it('should ignore generate() while loading (single HTTP call)', () => {
    const service = createService();

    service.generate();
    service.generate();

    expect(generate).toHaveBeenCalledTimes(1);
  });

  it.each<GenerationError>([
    'GENERATION_IMPOSSIBLE',
    'MODEL_RESPONSE_INVALID',
    'SERVICE_UNAVAILABLE',
    'UNKNOWN',
  ])('should store the %s error', (code) => {
    const service = createService();
    service.generate();

    response$.error(code);

    expect(service.status()).toBe('error');
    expect(service.error()).toBe(code);
    expect(service.isLoading()).toBe(false);
  });

  it('should keep the previous recipes after a failure', () => {
    const service = createService();
    service.generate();
    response$.next([recipe('A')]);
    response$ = new Subject<readonly Recipe[]>();

    service.generate();
    response$.error('SERVICE_UNAVAILABLE');

    expect(service.status()).toBe('error');
    expect(service.recipes()).toEqual([recipe('A')]);
  });

  it('should clear the error when generation restarts and allow a new call after failure', () => {
    const service = createService();
    service.generate();
    response$.error('UNKNOWN');
    response$ = new Subject<readonly Recipe[]>();

    service.generate();

    expect(generate).toHaveBeenCalledTimes(2);
    expect(service.status()).toBe('loading');
    expect(service.error()).toBeNull();
  });

  it('should cancel the in-flight request on destroy without setting an error', () => {
    const service = createService();
    service.generate();
    expect(response$.observed).toBe(true);

    TestBed.resetTestingModule();

    expect(response$.observed).toBe(false);
    expect(service.status()).toBe('loading');
    expect(service.error()).toBeNull();
  });
});
