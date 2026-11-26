import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { API_BASE_URL } from '../../../../core/config/api-base-url';
import { PANTRY_TIMEOUT_MS, PANTRY_PATH, PantryApiService } from './pantry-api.service';
import { PantryResponse } from '../../models/pantry/pantry.model';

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
});
