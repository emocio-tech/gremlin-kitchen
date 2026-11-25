import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, timeout } from 'rxjs';
import { API_BASE_URL } from '../../../../core/config/api-base-url';
import { PantryResponse } from '../../models/pantry/pantry.model';

export const PANTRY_PATH = '/api/pantry';
export const PANTRY_TIMEOUT_MS = 5000;

/** Reads the pantry from the backend; errors (network, status >= 400, timeout) are propagated. */
@Injectable({ providedIn: 'root' })
export class PantryApiService {
  private readonly http = inject(HttpClient);
  private readonly apiBaseUrl = inject(API_BASE_URL);

  getPantry(): Observable<PantryResponse> {
    return this.http.get<PantryResponse>(`${this.apiBaseUrl}${PANTRY_PATH}`).pipe(timeout(PANTRY_TIMEOUT_MS));
  }
}
