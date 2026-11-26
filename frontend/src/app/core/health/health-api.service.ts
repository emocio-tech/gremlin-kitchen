import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, map, of, timeout } from 'rxjs';
import { API_BASE_URL } from '../config/api-base-url';
import { HealthState } from './health-state.service';

interface HealthCheckResponse {
  status: 'UP' | 'DOWN';
}

export const HEALTH_CHECK_PATH = '/api/health';
export const HEALTH_CHECK_TIMEOUT_MS = 3000;

/** Calls the backend health endpoint and maps its response (or absence of one) to a HealthState. */
@Injectable({ providedIn: 'root' })
export class HealthApiService {
  private readonly apiBaseUrl = inject(API_BASE_URL);

  constructor(private readonly http: HttpClient) {}

  checkHealth(): Observable<HealthState> {
    return this.http.get<HealthCheckResponse>(`${this.apiBaseUrl}${HEALTH_CHECK_PATH}`).pipe(
      timeout(HEALTH_CHECK_TIMEOUT_MS),
      map((response): HealthState => (response.status === 'UP' ? 'up' : 'down')),
      catchError(() => of<HealthState>('down')),
    );
  }
}
