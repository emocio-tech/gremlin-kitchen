import { TestBed } from '@angular/core/testing';
import { Subject } from 'rxjs';
import {
  CRAVING_MAX_LENGTH,
  GenerationError,
  GenerationResult,
  Recipe,
} from '../../../../core/contract/recipe.models';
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

function result(recipes: readonly Recipe[], notices: readonly string[] = []): GenerationResult {
  return { recipes, notices };
}

describe('RecipeGenerationStateService', () => {
  let response$: Subject<GenerationResult>;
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
    response$ = new Subject<GenerationResult>();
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

    response$.next(result([recipe('A')]));

    expect(service.status()).toBe('success');
    expect(service.isLoading()).toBe(false);
    expect(service.recipes()).toEqual([recipe('A')]);
    expect(service.error()).toBeNull();
  });

  it('should replace the recipes on a second successful generation', () => {
    const service = createService();
    service.generate();
    response$.next(result([recipe('A')]));
    response$ = new Subject<GenerationResult>();

    service.generate();
    expect(service.recipes()).toEqual([]);
    response$.next(result([recipe('B'), recipe('C')]));

    expect(service.recipes()).toEqual([recipe('B'), recipe('C')]);
    expect(service.status()).toBe('success');
  });

  it('should start with no notice', () => {
    const service = createService();

    expect(service.notices()).toEqual([]);
  });

  it('should expose the notices of the response, in the received order, with the recipes', () => {
    const service = createService();
    service.generate();

    response$.next(result([recipe('A')], ['Premier avis.', 'Second avis.']));

    expect(service.recipes()).toEqual([recipe('A')]);
    expect(service.notices()).toEqual(['Premier avis.', 'Second avis.']);
  });

  it('should replace the notices on a new successful generation', () => {
    const service = createService();
    service.generate();
    response$.next(result([recipe('A')], ['Avis.']));
    response$ = new Subject<GenerationResult>();

    service.generate();
    response$.next(result([recipe('B')]));

    expect(service.notices()).toEqual([]);
  });

  it('should clear the previous recipes and notices when a failure follows a success', () => {
    const service = createService();
    service.generate();
    response$.next(result([recipe('A')], ['Avis.']));
    response$ = new Subject<GenerationResult>();

    service.generate();
    response$.error('SERVICE_UNAVAILABLE');

    expect(service.recipes()).toEqual([]);
    expect(service.notices()).toEqual([]);
    expect(service.status()).toBe('error');
    expect(service.error()).toBe('SERVICE_UNAVAILABLE');
  });

  it('should clear the previous recipes and notices as soon as a new generation starts', () => {
    const service = createService();
    service.generate();
    response$.next(result([recipe('A')], ['Avis.']));
    response$ = new Subject<GenerationResult>();

    service.generate();

    expect(service.status()).toBe('loading');
    expect(service.recipes()).toEqual([]);
    expect(service.notices()).toEqual([]);
  });

  it('should expose the notices as a read-only signal', () => {
    const service = createService();

    expect((service.notices as unknown as { set?: unknown }).set).toBeUndefined();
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

  it('should clear the error when generation restarts and allow a new call after failure', () => {
    const service = createService();
    service.generate();
    response$.error('UNKNOWN');
    response$ = new Subject<GenerationResult>();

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

  describe('craving', () => {
    const FAMILY = '\u{1F468}\u200D\u{1F469}\u200D\u{1F467}\u200D\u{1F466}'; // 7 code points

    it('should start with an empty craving', () => {
      const service = createService();

      expect(service.craving()).toBe('');
      expect(service.lastRequestHadCraving()).toBe(false);
      expect(service.canGenerateWithoutCraving()).toBe(false);
    });

    it('setCraving updates the craving signal (T014)', () => {
      const service = createService();

      service.setCraving('un gâteau');

      expect(service.craving()).toBe('un gâteau');
    });

    it('generate() sends the trimmed current craving (T014)', () => {
      const service = createService();
      service.setCraving('  un gâteau \n');

      service.generate();

      expect(generate).toHaveBeenCalledWith('un gâteau');
    });

    it.each(['', '   ', ' \n '])('generate() sends no craving for %j (T027)', (text) => {
      const service = createService();
      service.setCraving(text);

      service.generate();

      expect(generate).toHaveBeenCalledTimes(1);
      expect(generate.mock.calls[0][0]).toBeUndefined();
    });

    it('keeps the craving in the field after an error (FR-013)', () => {
      const service = createService();
      service.setCraving('un gâteau');
      service.generate();

      response$.error('GENERATION_IMPOSSIBLE');

      expect(service.craving()).toBe('un gâteau');
    });

    it('lastRequestHadCraving is fixed at send time (T038)', () => {
      const service = createService();
      service.setCraving('un gâteau');
      service.generate();
      expect(service.lastRequestHadCraving()).toBe(true);

      service.setCraving('');
      expect(service.lastRequestHadCraving()).toBe(true);

      response$.error('SERVICE_UNAVAILABLE');
      response$ = new Subject<GenerationResult>();
      service.generate();
      expect(service.lastRequestHadCraving()).toBe(false);
    });

    it('canGenerateWithoutCraving is true only after a GENERATION_IMPOSSIBLE following a craving (T038)', () => {
      const service = createService();
      service.setCraving('un gâteau');
      service.generate();
      expect(service.canGenerateWithoutCraving()).toBe(false);

      response$.error('GENERATION_IMPOSSIBLE');

      expect(service.canGenerateWithoutCraving()).toBe(true);
    });

    it('canGenerateWithoutCraving is false without a craving or for another error (T038)', () => {
      const withoutCraving = createService();
      withoutCraving.generate();
      response$.error('GENERATION_IMPOSSIBLE');
      expect(withoutCraving.canGenerateWithoutCraving()).toBe(false);

      TestBed.resetTestingModule();
      response$ = new Subject<GenerationResult>();
      const otherError = createService();
      otherError.setCraving('un gâteau');
      otherError.generate();
      response$.error('SERVICE_UNAVAILABLE');
      expect(otherError.canGenerateWithoutCraving()).toBe(false);
    });

    it('generateWithoutCraving() clears the field then sends no craving (T038)', () => {
      const service = createService();
      service.setCraving('un gâteau');
      service.generate();
      response$.error('GENERATION_IMPOSSIBLE');
      response$ = new Subject<GenerationResult>();

      service.generateWithoutCraving();

      expect(service.craving()).toBe('');
      expect(generate).toHaveBeenCalledTimes(2);
      expect(generate.mock.calls[1][0]).toBeUndefined();
      expect(service.status()).toBe('loading');
      expect(service.canGenerateWithoutCraving()).toBe(false);
    });

    it('editing the craving after the error allows a new generation (T038)', () => {
      const service = createService();
      service.setCraving('un gâteau');
      service.generate();
      response$.error('GENERATION_IMPOSSIBLE');
      response$ = new Subject<GenerationResult>();

      service.setCraving('une soupe');
      service.generate();

      expect(generate).toHaveBeenLastCalledWith('une soupe');
    });

    it('counts the craving length in code points (T049)', () => {
      const service = createService();

      service.setCraving('é' + FAMILY + 'a');

      expect(service.cravingLength()).toBe(9);
      expect(service.cravingRemaining()).toBe(CRAVING_MAX_LENGTH - 9);
    });

    it('flags a craving over the limit only from 201 code points (T049)', () => {
      const service = createService();

      service.setCraving('a'.repeat(CRAVING_MAX_LENGTH));
      expect(service.cravingRemaining()).toBe(0);
      expect(service.isCravingTooLong()).toBe(false);

      service.setCraving('a'.repeat(CRAVING_MAX_LENGTH + 1));
      expect(service.cravingRemaining()).toBe(-1);
      expect(service.isCravingTooLong()).toBe(true);
    });

    it('accepts exactly 200 code points ending with a composite emoji (T049)', () => {
      const service = createService();

      service.setCraving('a'.repeat(CRAVING_MAX_LENGTH - 7) + FAMILY);

      expect(service.isCravingTooLong()).toBe(false);
    });

    it('generate() sends nothing when the craving is too long (T049)', () => {
      const service = createService();
      service.setCraving('a'.repeat(CRAVING_MAX_LENGTH + 1));

      service.generate();

      expect(generate).not.toHaveBeenCalled();
      expect(service.status()).toBe('idle');
    });
  });
});
