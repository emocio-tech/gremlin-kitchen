import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { HealthApiService, HEALTH_CHECK_TIMEOUT_MS, HEALTH_CHECK_URL } from './health-api.service';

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

    httpMock.expectOne(HEALTH_CHECK_URL).flush({ status: 'UP' });

    expect(await result).toBe('up');
  });

  it('should resolve to "down" when the server responds with status DOWN', async () => {
    const result = firstValueFrom(service.checkHealth());

    httpMock.expectOne(HEALTH_CHECK_URL).flush({ status: 'DOWN' });

    expect(await result).toBe('down');
  });

  it('should resolve to "down" when the request fails (connection refused)', async () => {
    const result = firstValueFrom(service.checkHealth());

    httpMock.expectOne(HEALTH_CHECK_URL).error(new ProgressEvent('error'));

    expect(await result).toBe('down');
  });

  it('should resolve to "down" when the server does not respond within the timeout', async () => {
    vi.useFakeTimers();
    const result = firstValueFrom(service.checkHealth());

    httpMock.expectOne(HEALTH_CHECK_URL);
    await vi.advanceTimersByTimeAsync(HEALTH_CHECK_TIMEOUT_MS + 1);

    expect(await result).toBe('down');
    vi.useRealTimers();
  });
});
