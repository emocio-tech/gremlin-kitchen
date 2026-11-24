import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, timeout } from 'rxjs';
import { PantryResponse } from '../../models/pantry/pantry.model';

export const PANTRY_URL = 'http://localhost:8080/api/pantry';
export const PANTRY_TIMEOUT_MS = 5000;

/** Reads the pantry from the backend; errors (network, status >= 400, timeout) are propagated. */
@Injectable({ providedIn: 'root' })
export class PantryApiService {
  private readonly http = inject(HttpClient);

  getPantry(): Observable<PantryResponse> {
    return this.http.get<PantryResponse>(PANTRY_URL).pipe(timeout(PANTRY_TIMEOUT_MS));
  }
}
