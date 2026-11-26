import { Injectable, Signal, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Observable, Subject, catchError, debounce, map, of, switchMap, timer } from 'rxjs';
import { PantryApiService } from '../pantry-api/pantry-api.service';

const MIN_QUERY_LENGTH = 2;
/** Contract limit of the `query` parameter (research §12). */
const MAX_QUERY_LENGTH = 60;
const DEBOUNCE_MS = 200;

/** Keeps the trimmed query, cut to 60 code points; empty when under 2 characters. */
function toSearchedQuery(rawQuery: string): string {
  const characters = Array.from(rawQuery.trim());
  return characters.length < MIN_QUERY_LENGTH ? '' : characters.slice(0, MAX_QUERY_LENGTH).join('');
}

/**
 * Ingredient name suggestions for the autocomplete. Root-provided like the other pantry
 * services: it holds no feature-specific state, only the latest list of suggestions.
 */
@Injectable({ providedIn: 'root' })
export class IngredientSuggestionsService {
  private readonly pantryApi = inject(PantryApiService);

  private readonly queries = new Subject<string>();
  private readonly writableSuggestions = signal<readonly string[]>([]);

  readonly suggestions: Signal<readonly string[]> = this.writableSuggestions.asReadonly();

  constructor() {
    this.queries
      .pipe(
        map(toSearchedQuery),
        // An empty query bypasses the debounce so that it clears at once and cancels the pending one.
        debounce((query) => (query === '' ? of(0) : timer(DEBOUNCE_MS))),
        switchMap((query) => this.fetchSuggestions(query)),
        takeUntilDestroyed(),
      )
      .subscribe((suggestions) => this.writableSuggestions.set(suggestions));
  }

  search(query: string): void {
    this.queries.next(query);
  }

  clear(): void {
    this.queries.next('');
  }

  private fetchSuggestions(query: string): Observable<readonly string[]> {
    if (query === '') {
      return of([]);
    }
    return this.pantryApi.suggestIngredients(query).pipe(
      map((response) => response.suggestions),
      catchError(() => of([])),
    );
  }
}
