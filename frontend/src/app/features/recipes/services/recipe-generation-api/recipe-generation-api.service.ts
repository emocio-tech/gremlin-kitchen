import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, map, throwError, timeout } from 'rxjs';
import { API_BASE_URL } from '../../../../core/config/api-base-url';
import { GenerationError, Recipe, RecipeApiErrorCode } from '../../../../core/contract/recipe.models';

export const GENERATE_RECIPES_PATH = '/api/recipes/generate';
// The backend makes up to 3 attempts of 60 s each: the client must wait longer than 180 s.
export const GENERATE_TIMEOUT_MS = 200000;

const API_ERROR_CODES: readonly RecipeApiErrorCode[] = [
  'GENERATION_IMPOSSIBLE',
  'MODEL_RESPONSE_INVALID',
  'SERVICE_UNAVAILABLE',
];
const CODED_ERROR_STATUSES: readonly number[] = [422, 502, 503];

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}

function isIngredient(value: unknown): boolean {
  return (
    isRecord(value) &&
    typeof value['name'] === 'string' &&
    typeof value['quantity'] === 'number' &&
    typeof value['unit'] === 'string'
  );
}

function isRecipe(value: unknown): value is Recipe {
  return (
    isRecord(value) &&
    typeof value['title'] === 'string' &&
    typeof value['servings'] === 'number' &&
    typeof value['prepTimeMinutes'] === 'number' &&
    typeof value['cookTimeMinutes'] === 'number' &&
    Array.isArray(value['ingredients']) &&
    value['ingredients'].every(isIngredient) &&
    Array.isArray(value['steps']) &&
    value['steps'].every((step) => typeof step === 'string')
  );
}

function toRecipes(body: unknown): readonly Recipe[] {
  if (!isRecord(body) || !Array.isArray(body['recipes'])) {
    throw 'UNKNOWN' satisfies GenerationError;
  }
  if (body['recipes'].length === 0) {
    throw 'GENERATION_IMPOSSIBLE' satisfies GenerationError;
  }
  if (!body['recipes'].every(isRecipe)) {
    throw 'UNKNOWN' satisfies GenerationError;
  }
  return body['recipes'];
}

function toGenerationError(error: unknown): GenerationError {
  if (typeof error === 'string') {
    return error as GenerationError;
  }
  if (!(error instanceof HttpErrorResponse)) {
    // Includes rxjs TimeoutError.
    return 'SERVICE_UNAVAILABLE';
  }
  if (error.status === 0) {
    return 'SERVICE_UNAVAILABLE';
  }
  const code = isRecord(error.error) ? error.error['code'] : undefined;
  const knownCode = API_ERROR_CODES.find((candidate) => candidate === code);
  if (CODED_ERROR_STATUSES.includes(error.status) && knownCode) {
    return knownCode;
  }
  return error.status === 503 ? 'SERVICE_UNAVAILABLE' : 'UNKNOWN';
}

/** Calls the recipe generation endpoint; failures are mapped to a GenerationError string. */
@Injectable({providedIn: 'root'})
export class RecipeGenerationApiService {
  private readonly apiBaseUrl = inject(API_BASE_URL);

  constructor(private readonly http: HttpClient) {}

  generate(): Observable<readonly Recipe[]> {
    return this.http.post<unknown>(`${this.apiBaseUrl}${GENERATE_RECIPES_PATH}`, {}).pipe(
      timeout(GENERATE_TIMEOUT_MS),
      map(toRecipes),
      catchError((error: unknown) => throwError(() => toGenerationError(error))),
    );
  }
}
