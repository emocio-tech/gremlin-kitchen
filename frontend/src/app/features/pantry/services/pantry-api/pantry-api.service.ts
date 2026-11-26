import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, timeout } from 'rxjs';
import { API_BASE_URL } from '../../../../core/config/api-base-url';
import {
  IngredientSuggestions,
  IngredientWriteRequest,
  PantryIngredient,
  PantryResponse,
} from '../../models/pantry/pantry.model';

export const PANTRY_PATH = '/api/pantry';
export const PANTRY_TIMEOUT_MS = 5000;

/** Reads and writes the pantry on the backend; errors (network, status >= 400, timeout) are propagated. */
@Injectable({ providedIn: 'root' })
export class PantryApiService {
  private readonly http = inject(HttpClient);
  private readonly apiBaseUrl = inject(API_BASE_URL);

  getPantry(): Observable<PantryResponse> {
    return this.http.get<PantryResponse>(`${this.apiBaseUrl}${PANTRY_PATH}`).pipe(timeout(PANTRY_TIMEOUT_MS));
  }

  createIngredient(request: IngredientWriteRequest): Observable<PantryIngredient> {
    return this.http
      .post<PantryIngredient>(this.ingredientsUrl(), request)
      .pipe(timeout(PANTRY_TIMEOUT_MS));
  }

  updateIngredient(id: string, request: IngredientWriteRequest): Observable<PantryIngredient> {
    return this.http
      .put<PantryIngredient>(this.ingredientUrl(id), request)
      .pipe(timeout(PANTRY_TIMEOUT_MS));
  }

  deleteIngredient(id: string): Observable<void> {
    return this.http.delete<void>(this.ingredientUrl(id)).pipe(timeout(PANTRY_TIMEOUT_MS));
  }

  suggestIngredients(query: string): Observable<IngredientSuggestions> {
    return this.http
      .get<IngredientSuggestions>(`${this.ingredientsUrl()}/suggestions`, {
        params: new HttpParams().set('query', query),
      })
      .pipe(timeout(PANTRY_TIMEOUT_MS));
  }

  private ingredientsUrl(): string {
    return `${this.apiBaseUrl}${PANTRY_PATH}/ingredients`;
  }

  private ingredientUrl(id: string): string {
    return `${this.ingredientsUrl()}/${encodeURIComponent(id)}`;
  }
}
