import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { timeout } from 'rxjs';
import { createApiCall } from '../../../../core/api/api-call';
import { API_BASE_URL } from '../../../../core/config/api-base-url';

export const RECIPES_PANTRY_PATH = '/api/pantry';
export const RECIPES_PANTRY_TIMEOUT_MS = 5000;

/** Minimal view of the pantry needed to enable recipe generation. */
export interface RecipesPantry {
  readonly ingredients: readonly unknown[];
}

/** Reads the pantry once when the recipes page opens; provided by the page, not root. */
@Injectable()
export class RecipesPantryService {
  private readonly http = inject(HttpClient);
  private readonly apiBaseUrl = inject(API_BASE_URL);

  private readonly call = createApiCall<RecipesPantry>(() =>
    this.http
      .get<RecipesPantry>(`${this.apiBaseUrl}${RECIPES_PANTRY_PATH}`)
      .pipe(timeout(RECIPES_PANTRY_TIMEOUT_MS)),
  );

  readonly status = this.call.status;
  readonly data = this.call.data;
  readonly error = this.call.error;

  constructor() {
    this.call.run();
  }

  retry(): void {
    this.call.retry();
  }
}
