import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { API_BASE_URL } from '../config/api-base-url';
import { HealthApiService, HEALTH_CHECK_TIMEOUT_MS, HEALTH_CHECK_PATH } from './health-api.service';

const BASE = 'http://localhost:8080';

describe('HealthApiService', () => {
  let service: HealthApiService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });

    service = TestBed.inject(HealthApiService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('should resolve to "up" when the server responds with status UP', async () => {
    const result = firstValueFrom(service.checkHealth());

    httpMock.expectOne(`${BASE}${HEALTH_CHECK_PATH}`).flush({ status: 'UP' });

    expect(await result).toBe('up');
  });

  it('should resolve to "down" when the server responds with status DOWN', async () => {
    const result = firstValueFrom(service.checkHealth());

    httpMock.expectOne(`${BASE}${HEALTH_CHECK_PATH}`).flush({ status: 'DOWN' });

    expect(await result).toBe('down');
  });

  it('should resolve to "down" when the request fails (connection refused)', async () => {
    const result = firstValueFrom(service.checkHealth());

    httpMock.expectOne(`${BASE}${HEALTH_CHECK_PATH}`).error(new ProgressEvent('error'));

    expect(await result).toBe('down');
  });

  it('should resolve to "down" when the server does not respond within the timeout', async () => {
    vi.useFakeTimers();
    const result = firstValueFrom(service.checkHealth());

    httpMock.expectOne(`${BASE}${HEALTH_CHECK_PATH}`);
    await vi.advanceTimersByTimeAsync(HEALTH_CHECK_TIMEOUT_MS + 1);

    expect(await result).toBe('down');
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
    const overriddenService = TestBed.inject(HealthApiService);
    const overriddenMock = TestBed.inject(HttpTestingController);

    const result = firstValueFrom(overriddenService.checkHealth());

    overriddenMock.expectOne(`http://example.test${HEALTH_CHECK_PATH}`).flush({ status: 'UP' });
    expect(await result).toBe('up');
    overriddenMock.verify();
  });
});
