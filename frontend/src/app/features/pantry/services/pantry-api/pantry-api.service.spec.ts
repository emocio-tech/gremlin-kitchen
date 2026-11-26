import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Observable, firstValueFrom } from 'rxjs';
import { API_BASE_URL } from '../../../../core/config/api-base-url';
import { PANTRY_TIMEOUT_MS, PANTRY_PATH, PantryApiService } from './pantry-api.service';
import { IngredientWriteRequest, PantryIngredient, PantryResponse } from '../../models/pantry/pantry.model';

const BASE = 'http://localhost:8080';

describe('PantryApiService', () => {
  let service: PantryApiService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });

    service = TestBed.inject(PantryApiService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('should send a GET request to the pantry URL and return the typed response', async () => {
    const body: PantryResponse = {
      ingredients: [{ id: 'id-1', name: 'Farine de blé', quantity: 1, unit: 'kg' }],
    };
    const result = firstValueFrom(service.getPantry());

    const request = httpMock.expectOne(`${BASE}${PANTRY_PATH}`);
    expect(request.request.method).toBe('GET');
    request.flush(body);

    expect(await result).toEqual(body);
  });

  it('should fail when the request fails (connection refused)', async () => {
    const result = firstValueFrom(service.getPantry());
    const assertion = expect(result).rejects.toBeDefined();

    httpMock.expectOne(`${BASE}${PANTRY_PATH}`).error(new ProgressEvent('error'));

    await assertion;
  });

  it('should fail when the server responds with a status of 400 or more', async () => {
    const result = firstValueFrom(service.getPantry());
    const assertion = expect(result).rejects.toBeDefined();

    httpMock.expectOne(`${BASE}${PANTRY_PATH}`).flush('error', { status: 500, statusText: 'Server Error' });

    await assertion;
  });

  it('should fail when the server does not respond within the timeout', async () => {
    vi.useFakeTimers();
    const result = firstValueFrom(service.getPantry());
    const assertion = expect(result).rejects.toBeDefined();

    httpMock.expectOne(`${BASE}${PANTRY_PATH}`);
    await vi.advanceTimersByTimeAsync(PANTRY_TIMEOUT_MS + 1);

    await assertion;
    vi.useRealTimers();
  });

  it('should call the overridden API base URL when API_BASE_URL is provided', async () => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: 'http://example.test' },
      ],
    });
    const overriddenService = TestBed.inject(PantryApiService);
    const overriddenMock = TestBed.inject(HttpTestingController);

    const result = firstValueFrom(overriddenService.getPantry());

    overriddenMock
      .expectOne(`http://example.test${PANTRY_PATH}`)
      .flush({ ingredients: [] });
    expect(await result).toEqual({ ingredients: [] });
    overriddenMock.verify();
  });

  describe('write and suggestion calls', () => {
    const request: IngredientWriteRequest = { name: 'Riz', quantity: 2, unit: 'kg' };
    const saved: PantryIngredient = { id: 'abc', ...request };
    const INGREDIENTS_URL = `${BASE}${PANTRY_PATH}/ingredients`;

    it('should POST the request body to the ingredients URL and return the created ingredient', async () => {
      const result = firstValueFrom(service.createIngredient(request));

      const call = httpMock.expectOne(INGREDIENTS_URL);
      expect(call.request.method).toBe('POST');
      expect(call.request.body).toEqual(request);
      call.flush(saved);

      expect(await result).toEqual(saved);
    });

    it('should PUT the request body to the encoded ingredient URL and return the updated ingredient', async () => {
      const result = firstValueFrom(service.updateIngredient('a/b c', request));

      const call = httpMock.expectOne(`${INGREDIENTS_URL}/a%2Fb%20c`);
      expect(call.request.method).toBe('PUT');
      expect(call.request.body).toEqual(request);
      call.flush(saved);

      expect(await result).toEqual(saved);
    });

    it('should DELETE the ingredient URL and complete on 204', async () => {
      const result = firstValueFrom(service.deleteIngredient('abc'), { defaultValue: undefined });

      const call = httpMock.expectOne(`${INGREDIENTS_URL}/abc`);
      expect(call.request.method).toBe('DELETE');
      call.flush(null, { status: 204, statusText: 'No Content' });

      expect(await result).toBeNull();
    });

    it('should GET the suggestions with the query as a URL parameter', async () => {
      const result = firstValueFrom(service.suggestIngredients('far&ine'));

      const call = httpMock.expectOne((req) => req.url === `${INGREDIENTS_URL}/suggestions`);
      expect(call.request.method).toBe('GET');
      expect(call.request.params.get('query')).toBe('far&ine');
      call.flush({ suggestions: ['Farine'] });

      expect(await result).toEqual({ suggestions: ['Farine'] });
    });

    it.each<[string, () => Observable<unknown>, string]>([
      ['create', () => service.createIngredient(request), 'POST'],
      ['update', () => service.updateIngredient('abc', request), 'PUT'],
      ['delete', () => service.deleteIngredient('abc'), 'DELETE'],
      ['suggestions', () => service.suggestIngredients('far'), 'GET'],
    ])('should fail on timeout for %s', async (_name, call, method) => {
      vi.useFakeTimers();
      const result = firstValueFrom(call());
      const assertion = expect(result).rejects.toBeDefined();

      httpMock.expectOne((req) => req.method === method);
      await vi.advanceTimersByTimeAsync(PANTRY_TIMEOUT_MS + 1);

      await assertion;
      vi.useRealTimers();
    });
  });
});
