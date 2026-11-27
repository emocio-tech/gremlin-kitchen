import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { firstValueFrom } from 'rxjs';
import { API_BASE_URL } from '../../../../core/config/api-base-url';
import { Profile } from '../../../../core/contract/profile.models';
import { PROFILE_PATH, PROFILE_TIMEOUT_MS, ProfileApiService } from './profile-api.service';

const BASE = 'http://localhost:8080';

// `ng test` runs from frontend/: the contract examples live next to it.
const EXAMPLES_DIR = resolve(process.cwd(), '..', 'contract', 'examples');

function example(file: string): Profile {
  return JSON.parse(readFileSync(join(EXAMPLES_DIR, file), 'utf8'));
}

describe('ProfileApiService', () => {
  let service: ProfileApiService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ProfileApiService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('should GET the profile URL and return the typed profile', async () => {
    const body = example('valid/profile-read-response.json');
    const result = firstValueFrom(service.getProfile());

    const request = httpMock.expectOne(`${BASE}${PROFILE_PATH}`);
    expect(request.request.method).toBe('GET');
    request.flush(body);

    expect(await result).toEqual(body);
  });

  it('should PUT the allergens as a Profile body and return the stored profile', async () => {
    const stored = example('valid/profile-valid-with-allergens.json');
    const result = firstValueFrom(service.replaceProfile(['Arachide', ' gluten ', 'lactose']));

    const request = httpMock.expectOne(`${BASE}${PROFILE_PATH}`);
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual({ allergens: ['Arachide', ' gluten ', 'lactose'] });
    request.flush(stored);

    expect(await result).toEqual(stored);
  });

  it('should send an empty list to clear the profile', async () => {
    const result = firstValueFrom(service.replaceProfile([]));

    const request = httpMock.expectOne(`${BASE}${PROFILE_PATH}`);
    expect(request.request.body).toEqual({ allergens: [] });
    request.flush(example('valid/profile-empty.json'));

    expect(await result).toEqual({ allergens: [] });
  });

  it('should propagate a 400 error', async () => {
    const result = firstValueFrom(service.replaceProfile(['x']));
    const assertion = expect(result).rejects.toBeDefined();

    httpMock
      .expectOne(`${BASE}${PROFILE_PATH}`)
      .flush({ code: 'INVALID_REQUEST', message: 'x' }, { status: 400, statusText: 'Bad Request' });

    await assertion;
  });

  it('should propagate a network failure', async () => {
    const result = firstValueFrom(service.getProfile());
    const assertion = expect(result).rejects.toBeDefined();

    httpMock.expectOne(`${BASE}${PROFILE_PATH}`).error(new ProgressEvent('error'));

    await assertion;
  });

  it('should fail with a timeout when the server does not respond in time', async () => {
    vi.useFakeTimers();
    try {
      const result = firstValueFrom(service.getProfile());
      const assertion = expect(result).rejects.toMatchObject({ name: 'TimeoutError' });

      httpMock.expectOne(`${BASE}${PROFILE_PATH}`);
      await vi.advanceTimersByTimeAsync(PROFILE_TIMEOUT_MS + 1);

      await assertion;
    } finally {
      vi.useRealTimers();
    }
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
    const overridden = TestBed.inject(ProfileApiService);
    const overriddenMock = TestBed.inject(HttpTestingController);

    const result = firstValueFrom(overridden.getProfile());

    overriddenMock.expectOne(`http://example.test${PROFILE_PATH}`).flush({ allergens: [] });
    await result;
    overriddenMock.verify();
  });
});
