import { Injectable, Signal, signal } from '@angular/core';
import { HealthApiService } from './health-api.service';

export type HealthState = 'checking' | 'up' | 'down';

/** Holds the server health state, kept up to date from HealthApiService's response. */
@Injectable({ providedIn: 'root' })
export class HealthStateService {
  private readonly state = signal<HealthState>('checking');
  readonly healthState: Signal<HealthState> = this.state.asReadonly();

  constructor(private readonly healthApi: HealthApiService) {
    this.healthApi.checkHealth().subscribe((state) => this.state.set(state));
  }
}
