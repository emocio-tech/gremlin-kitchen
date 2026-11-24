import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { PANTRY_TIMEOUT_MS, PANTRY_URL, PantryApiService } from './pantry-api.service';
import { PantryResponse } from '../../models/pantry/pantry.model';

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
      ingredients: [{ name: 'Farine de blé', quantity: 1, unit: 'kg' }],
    };
    const result = firstValueFrom(service.getPantry());

    const request = httpMock.expectOne(PANTRY_URL);
    expect(request.request.method).toBe('GET');
    request.flush(body);

    expect(await result).toEqual(body);
  });

  it('should fail when the request fails (connection refused)', async () => {
    const result = firstValueFrom(service.getPantry());
    const assertion = expect(result).rejects.toBeDefined();

    httpMock.expectOne(PANTRY_URL).error(new ProgressEvent('error'));

    await assertion;
  });

  it('should fail when the server responds with a status of 400 or more', async () => {
    const result = firstValueFrom(service.getPantry());
    const assertion = expect(result).rejects.toBeDefined();

    httpMock.expectOne(PANTRY_URL).flush('error', { status: 500, statusText: 'Server Error' });

    await assertion;
  });

  it('should fail when the server does not respond within the timeout', async () => {
    vi.useFakeTimers();
    const result = firstValueFrom(service.getPantry());
    const assertion = expect(result).rejects.toBeDefined();

    httpMock.expectOne(PANTRY_URL);
    await vi.advanceTimersByTimeAsync(PANTRY_TIMEOUT_MS + 1);

    await assertion;
    vi.useRealTimers();
  });
});
