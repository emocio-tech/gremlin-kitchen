import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { firstValueFrom } from 'rxjs';
import { API_BASE_URL } from '../../../../core/config/api-base-url';
import { GenerationError, GenerationResult } from '../../../../core/contract/recipe.models';
import {
  GENERATE_RECIPES_PATH,
  GENERATE_TIMEOUT_MS,
  RecipeGenerationApiService,
} from './recipe-generation-api.service';

const BASE = 'http://localhost:8080';

// `ng test` runs from frontend/: the contract examples live next to it.
const EXAMPLES_DIR = resolve(process.cwd(), '..', 'contract', 'examples');

function example(file: string): object {
  return JSON.parse(readFileSync(join(EXAMPLES_DIR, file), 'utf8'));
}

describe('RecipeGenerationApiService', () => {
  let service: RecipeGenerationApiService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [RecipeGenerationApiService, provideHttpClient(), provideHttpClientTesting()],
    });

    service = TestBed.inject(RecipeGenerationApiService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  async function failureOf(promise: Promise<unknown>): Promise<GenerationError> {
    try {
      await promise;
    } catch (error) {
      return error as GenerationError;
    }
    throw new Error('Expected the observable to fail');
  }

  function expectFailure(status: number, body: object | string): Promise<GenerationError> {
    const result = failureOf(firstValueFrom(service.generate()));
    httpMock
      .expectOne(`${BASE}${GENERATE_RECIPES_PATH}`)
      .flush(body, { status, statusText: 'error' });
    return result;
  }

  it('should POST an empty object to the generate endpoint', async () => {
    const result = firstValueFrom(service.generate());

    const request = httpMock.expectOne(`${BASE}${GENERATE_RECIPES_PATH}`);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({});
    request.flush(example('valid/generate-response-multiple-recipes.json'));
    await result;
  });

  it('should POST the craving in the body when one is given (T013)', async () => {
    const result = firstValueFrom(service.generate('je veux un gâteau'));

    const request = httpMock.expectOne(`${BASE}${GENERATE_RECIPES_PATH}`);
    expect(request.request.body).toEqual({ craving: 'je veux un gâteau' });
    request.flush(example('valid/generate-response-multiple-recipes.json'));
    await result;
  });

  it('should trim the craving before sending it (T013)', async () => {
    const result = firstValueFrom(service.generate('  un gâteau \n'));

    const request = httpMock.expectOne(`${BASE}${GENERATE_RECIPES_PATH}`);
    expect(request.request.body).toEqual({ craving: 'un gâteau' });
    request.flush(example('valid/generate-response-multiple-recipes.json'));
    await result;
  });

  it.each<string | undefined>([undefined, '', '   ', ' \n\t '])(
    'should POST an empty object for the absent or blank craving %j (T027)',
    async (craving) => {
      const result = firstValueFrom(service.generate(craving));

      const request = httpMock.expectOne(`${BASE}${GENERATE_RECIPES_PATH}`);
      expect(request.request.body).toEqual({});
      request.flush(example('valid/generate-response-multiple-recipes.json'));
      await result;
    },
  );

  it('should fail with INVALID_REQUEST on a 400 with that code (T040)', async () => {
    const result = failureOf(firstValueFrom(service.generate('x')));
    httpMock
      .expectOne(`${BASE}${GENERATE_RECIPES_PATH}`)
      .flush({ code: 'INVALID_REQUEST', message: 'x' }, { status: 400, statusText: 'error' });

    expect(await result).toBe('INVALID_REQUEST');
  });

  it('should fail with UNKNOWN on a 400 with another code (T040)', async () => {
    expect(await expectFailure(400, { code: 'SERVICE_UNAVAILABLE', message: 'x' })).toBe('UNKNOWN');
  });

  it('should fail with UNKNOWN on a 422 carrying the INVALID_REQUEST code (T040)', async () => {
    expect(await expectFailure(422, { code: 'INVALID_REQUEST', message: 'x' })).toBe('UNKNOWN');
  });

  it('should emit the recipes of a valid response', async () => {
    const result = firstValueFrom(service.generate());

    httpMock
      .expectOne(`${BASE}${GENERATE_RECIPES_PATH}`)
      .flush(example('valid/generate-response-multiple-recipes.json'));

    const { recipes }: GenerationResult = await result;
    expect(recipes.length).toBeGreaterThan(1);
    expect(recipes[0].title).toEqual(expect.any(String));
    expect(recipes[0].ingredients.length).toBeGreaterThan(0);
  });

  it('should default the notices to an empty list when the response has none', async () => {
    const result = firstValueFrom(service.generate());

    httpMock
      .expectOne(`${BASE}${GENERATE_RECIPES_PATH}`)
      .flush(example('valid/generate-response-multiple-recipes.json'));

    expect((await result).notices).toEqual([]);
  });

  it('should carry the notices of the contract example, text unchanged', async () => {
    const body = example('valid/generate-response-with-notice.json') as { notices: string[] };
    const result = firstValueFrom(service.generate());

    httpMock.expectOne(`${BASE}${GENERATE_RECIPES_PATH}`).flush(body);

    const outcome = await result;
    expect(outcome.recipes).toHaveLength(1);
    expect(outcome.notices).toEqual(body.notices);
    expect(outcome.notices).toHaveLength(1);
  });

  it('should keep several notices in the received order', async () => {
    const body = {
      ...example('valid/generate-response-with-notice.json'),
      notices: ['B avis.', 'A avis.', 'C avis.'],
    };
    const result = firstValueFrom(service.generate());

    httpMock.expectOne(`${BASE}${GENERATE_RECIPES_PATH}`).flush(body);

    expect((await result).notices).toEqual(['B avis.', 'A avis.', 'C avis.']);
  });

  it('should still return the recipes when the notices field is malformed', async () => {
    const body = {
      ...example('valid/generate-response-with-notice.json'),
      notices: 'not a list',
    };
    const result = firstValueFrom(service.generate());

    httpMock.expectOne(`${BASE}${GENERATE_RECIPES_PATH}`).flush(body);

    const outcome = await result;
    expect(outcome.recipes).toHaveLength(1);
    expect(outcome.notices).toEqual([]);
  });

  it('should keep only the string notices of the response', async () => {
    const result = firstValueFrom(service.generate());
    const body = example('valid/generate-response-multiple-recipes.json') as object;

    httpMock
      .expectOne(`${BASE}${GENERATE_RECIPES_PATH}`)
      .flush({ ...body, notices: [null, { a: 1 }, 42, 'ok'] });

    const { notices } = await result;
    expect(notices).toEqual(['ok']);
  });

  it('should keep at most 5 notices (openapi maxItems)', async () => {
    const result = firstValueFrom(service.generate());
    const body = example('valid/generate-response-multiple-recipes.json') as object;

    httpMock
      .expectOne(`${BASE}${GENERATE_RECIPES_PATH}`)
      .flush({ ...body, notices: ['1', '2', '3', '4', '5', '6', '7'] });

    const { notices } = await result;
    expect(notices).toEqual(['1', '2', '3', '4', '5']);
  });

  it('should fail with GENERATION_IMPOSSIBLE when a 200 response has no recipe', async () => {
    const result = failureOf(firstValueFrom(service.generate()));

    httpMock.expectOne(`${BASE}${GENERATE_RECIPES_PATH}`).flush({ recipes: [] });

    expect(await result).toBe('GENERATION_IMPOSSIBLE');
  });

  it('should fail with UNKNOWN when a 200 response misses a required field', async () => {
    const result = failureOf(firstValueFrom(service.generate()));

    httpMock
      .expectOne(`${BASE}${GENERATE_RECIPES_PATH}`)
      .flush(example('invalid/recipe-missing-required-field.json'));

    expect(await result).toBe('UNKNOWN');
  });

  it('should fail with UNKNOWN when a 200 response body is not a recipe list', async () => {
    const result = failureOf(firstValueFrom(service.generate()));

    httpMock.expectOne(`${BASE}${GENERATE_RECIPES_PATH}`).flush({ foo: 'bar' });

    expect(await result).toBe('UNKNOWN');
  });

  it('should fail with UNKNOWN when a 200 response body is not valid JSON', async () => {
    const text = readFileSync(join(EXAMPLES_DIR, 'invalid', 'not-json.txt'), 'utf8');
    const result = failureOf(firstValueFrom(service.generate()));

    httpMock.expectOne(`${BASE}${GENERATE_RECIPES_PATH}`).flush(text);

    expect(await result).toBe('UNKNOWN');
  });

  it('should fail with GENERATION_IMPOSSIBLE on a 422 with that code', async () => {
    expect(await expectFailure(422, example('valid/error-generation-impossible.json'))).toBe(
      'GENERATION_IMPOSSIBLE',
    );
  });

  it('should fail with MODEL_RESPONSE_INVALID on a 502 with that code', async () => {
    expect(await expectFailure(502, example('valid/error-model-response-invalid.json'))).toBe(
      'MODEL_RESPONSE_INVALID',
    );
  });

  it('should fail with SERVICE_UNAVAILABLE on a 503 with that code', async () => {
    expect(await expectFailure(503, example('valid/error-service-unavailable.json'))).toBe(
      'SERVICE_UNAVAILABLE',
    );
  });

  it('should fail with SERVICE_UNAVAILABLE on a 503 without a valid body', async () => {
    expect(await expectFailure(503, 'Service Unavailable')).toBe('SERVICE_UNAVAILABLE');
  });

  it('should fail with UNKNOWN on a 422 with an unknown code', async () => {
    expect(await expectFailure(422, example('invalid/error-unknown-code.json'))).toBe('UNKNOWN');
  });

  it('should fail with UNKNOWN on a 500', async () => {
    expect(await expectFailure(500, { code: 'SERVICE_UNAVAILABLE' })).toBe('UNKNOWN');
  });

  it('should fail with SERVICE_UNAVAILABLE when the server is unreachable', async () => {
    const result = failureOf(firstValueFrom(service.generate()));

    httpMock.expectOne(`${BASE}${GENERATE_RECIPES_PATH}`).error(new ProgressEvent('error'));

    expect(await result).toBe('SERVICE_UNAVAILABLE');
  });

  it('should fail with SERVICE_UNAVAILABLE when the server does not respond within the timeout', async () => {
    vi.useFakeTimers();
    try {
      const result = failureOf(firstValueFrom(service.generate()));

      httpMock.expectOne(`${BASE}${GENERATE_RECIPES_PATH}`);
      await vi.advanceTimersByTimeAsync(GENERATE_TIMEOUT_MS + 1);

      expect(await result).toBe('SERVICE_UNAVAILABLE');
    } finally {
      vi.useRealTimers();
    }
  });

  it('should never expose the backend message', async () => {
    const error = await expectFailure(422, example('valid/error-generation-impossible.json'));

    expect(typeof error).toBe('string');
    expect(error).not.toContain('garde-manger');
  });

  it('should call the overridden API base URL when API_BASE_URL is provided', async () => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        RecipeGenerationApiService,
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: 'http://example.test' },
      ],
    });
    const overriddenService = TestBed.inject(RecipeGenerationApiService);
    const overriddenMock = TestBed.inject(HttpTestingController);

    const result = firstValueFrom(overriddenService.generate());

    overriddenMock
      .expectOne(`http://example.test${GENERATE_RECIPES_PATH}`)
      .flush(example('valid/generate-response-multiple-recipes.json'));
    await result;
    overriddenMock.verify();
  });
});
