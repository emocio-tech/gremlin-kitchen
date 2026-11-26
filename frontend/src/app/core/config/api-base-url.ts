import { InjectionToken } from '@angular/core';
import { environment } from '../../../environments/environment';

/** Base address of the backend API; override with `{ provide: API_BASE_URL, useValue }` in tests. */
export const API_BASE_URL = new InjectionToken<string>('API_BASE_URL', {
  providedIn: 'root',
  factory: () => environment.apiBaseUrl,
});
