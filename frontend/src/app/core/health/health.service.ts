import { HttpClient } from '@angular/common/http';
import { Injectable, Signal, signal } from '@angular/core';
import { catchError, map, of, timeout } from 'rxjs';

export type HealthState = 'checking' | 'up' | 'down';

interface HealthCheckResponse {
  status: 'UP' | 'DOWN';
}

const HEALTH_CHECK_URL = 'http://localhost:8080/api/health';
const HEALTH_CHECK_TIMEOUT_MS = 3000;

@Injectable({ providedIn: 'root' })
export class HealthService {
  private readonly state = signal<HealthState>('checking');
  readonly healthState: Signal<HealthState> = this.state.asReadonly();

  constructor(private readonly http: HttpClient) {
    this.checkHealth();
  }

  private checkHealth(): void {
    this.http
      .get<HealthCheckResponse>(HEALTH_CHECK_URL)
      .pipe(
        timeout(HEALTH_CHECK_TIMEOUT_MS),
        map((response): HealthState => (response.status === 'UP' ? 'up' : 'down')),
        catchError(() => of<HealthState>('down')),
      )
      .subscribe((state) => this.state.set(state));
  }
}
