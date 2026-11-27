import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, map, throwError, timeout } from 'rxjs';
import { API_BASE_URL } from '../../../../core/config/api-base-url';
import {
  GenerateRecipesRequest,
  GenerationError,
  GenerationResult,
  Recipe,
} from '../../../../core/contract/recipe.models';

export const GENERATE_RECIPES_PATH = '/api/recipes/generate';
// The backend makes up to 3 attempts of 60 s each: the client must wait longer than 180 s.
export const GENERATE_TIMEOUT_MS = 200000;

// Error code carried by the body of each coded HTTP status (openapi.yaml).
const CODE_BY_STATUS: Readonly<Record<number, GenerationError>> = {
  400: 'INVALID_REQUEST',
  422: 'GENERATION_IMPOSSIBLE',
  502: 'MODEL_RESPONSE_INVALID',
  503: 'SERVICE_UNAVAILABLE',
};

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

// Mirrors `maxItems` of `notices` in openapi.yaml.
const MAX_NOTICES = 5;

/** Notices are optional and informative: a malformed field never prevents showing the recipes. */
function toNotices(value: unknown): readonly string[] {
  return Array.isArray(value)
    ? value.filter((notice) => typeof notice === 'string').slice(0, MAX_NOTICES)
    : [];
}

function toGenerationResult(body: unknown): GenerationResult {
  if (!isRecord(body) || !Array.isArray(body['recipes'])) {
    throw 'UNKNOWN' satisfies GenerationError;
  }
  if (body['recipes'].length === 0) {
    throw 'GENERATION_IMPOSSIBLE' satisfies GenerationError;
  }
  if (!body['recipes'].every(isRecipe)) {
    throw 'UNKNOWN' satisfies GenerationError;
  }
  return { recipes: body['recipes'], notices: toNotices(body['notices']) };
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
  if (CODE_BY_STATUS[error.status] === code) {
    return code as GenerationError;
  }
  return error.status === 503 ? 'SERVICE_UNAVAILABLE' : 'UNKNOWN';
}

/** Calls the recipe generation endpoint; failures are mapped to a GenerationError string. */
@Injectable({ providedIn: 'root' })
export class RecipeGenerationApiService {
  private readonly apiBaseUrl = inject(API_BASE_URL);

  constructor(private readonly http: HttpClient) {}

  /**
   * Sends `{}` when the craving is absent or blank, `{craving}` (trimmed) otherwise. Emits the
   * recipes together with the optional notices of the response.
   */
  generate(craving?: string): Observable<GenerationResult> {
    const trimmed = craving?.trim() ?? '';
    const body: GenerateRecipesRequest = trimmed === '' ? {} : { craving: trimmed };
    return this.http.post<unknown>(`${this.apiBaseUrl}${GENERATE_RECIPES_PATH}`, body).pipe(
      timeout(GENERATE_TIMEOUT_MS),
      map(toGenerationResult),
      catchError((error: unknown) => throwError(() => toGenerationError(error))),
    );
  }
}
