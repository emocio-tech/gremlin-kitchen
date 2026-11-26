import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { Observable, Subject, of, throwError } from 'rxjs';
import { PantryApiService } from '../pantry-api/pantry-api.service';
import { IngredientSuggestionsService } from './ingredient-suggestions.service';
import { IngredientSuggestions } from '../../models/pantry/pantry.model';

const DEBOUNCE_MS = 200;

describe('IngredientSuggestionsService', () => {
  let suggestIngredients: ReturnType<
    typeof vi.fn<(query: string) => Observable<IngredientSuggestions>>
  >;
  let service: IngredientSuggestionsService;

  beforeEach(() => {
    vi.useFakeTimers();
    suggestIngredients = vi.fn(() => of({ suggestions: [] }));
    TestBed.configureTestingModule({
      providers: [{ provide: PantryApiService, useValue: { suggestIngredients } }],
    });
    service = TestBed.inject(IngredientSuggestionsService);
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  async function searchAndWait(query: string): Promise<void> {
    service.search(query);
    await vi.advanceTimersByTimeAsync(DEBOUNCE_MS);
  }

  it('should start with no suggestion, exposed read-only', () => {
    expect(service.suggestions()).toEqual([]);
    expect('set' in service.suggestions).toBe(false);
  });

  it('should expose the suggestions returned by the server after the debounce', async () => {
    suggestIngredients.mockReturnValue(of({ suggestions: ['Farine de blé', 'Farine de maïs'] }));

    service.search('far');
    await vi.advanceTimersByTimeAsync(DEBOUNCE_MS - 1);
    expect(suggestIngredients).not.toHaveBeenCalled();
    await vi.advanceTimersByTimeAsync(1);

    expect(suggestIngredients).toHaveBeenCalledExactlyOnceWith('far');
    expect(service.suggestions()).toEqual(['Farine de blé', 'Farine de maïs']);
  });

  it('should expose an empty list when the server has no suggestion', async () => {
    await searchAndWait('zzz');

    expect(suggestIngredients).toHaveBeenCalledWith('zzz');
    expect(service.suggestions()).toEqual([]);
  });

  it.each(['', ' ', 'a', ' a ', '  '])(
    'should not call the server for the query "%s" (under 2 characters)',
    async (query) => {
      await searchAndWait(query);

      expect(suggestIngredients).not.toHaveBeenCalled();
    },
  );

  it('should clear the suggestions when the query falls under 2 characters', async () => {
    suggestIngredients.mockReturnValue(of({ suggestions: ['Farine'] }));
    await searchAndWait('far');
    expect(service.suggestions()).toEqual(['Farine']);

    service.search('f');

    expect(service.suggestions()).toEqual([]);
    await vi.advanceTimersByTimeAsync(DEBOUNCE_MS);
    expect(suggestIngredients).toHaveBeenCalledTimes(1);
  });

  it('should send the trimmed query', async () => {
    await searchAndWait('  far ');

    expect(suggestIngredients).toHaveBeenCalledWith('far');
  });

  it('should send only the first 60 characters of a longer query', async () => {
    await searchAndWait('x'.repeat(100));

    expect(suggestIngredients).toHaveBeenCalledWith('x'.repeat(60));
  });

  it('should truncate by code points, not by UTF-16 units', async () => {
    await searchAndWait('😀'.repeat(70));

    expect(suggestIngredients).toHaveBeenCalledWith('😀'.repeat(60));
  });

  it('should send a single request for rapid typing, with the last query', async () => {
    service.search('fa');
    await vi.advanceTimersByTimeAsync(100);
    service.search('far');
    await vi.advanceTimersByTimeAsync(100);
    service.search('fari');
    await vi.advanceTimersByTimeAsync(DEBOUNCE_MS);

    expect(suggestIngredients).toHaveBeenCalledExactlyOnceWith('fari');
  });

  it('should keep only the answer of the latest request', async () => {
    const first$ = new Subject<IngredientSuggestions>();
    const second$ = new Subject<IngredientSuggestions>();
    suggestIngredients.mockReturnValueOnce(first$).mockReturnValueOnce(second$);

    await searchAndWait('far');
    await searchAndWait('fari');
    first$.next({ suggestions: ['Stale'] });
    second$.next({ suggestions: ['Farine'] });

    expect(service.suggestions()).toEqual(['Farine']);
  });

  it('should ignore the answer of a request superseded by a too-short query', async () => {
    const first$ = new Subject<IngredientSuggestions>();
    suggestIngredients.mockReturnValueOnce(first$);
    await searchAndWait('far');

    service.search('f');
    first$.next({ suggestions: ['Stale'] });

    expect(service.suggestions()).toEqual([]);
  });

  it('should yield an empty list silently on an HTTP error, and keep working afterwards', async () => {
    suggestIngredients.mockReturnValueOnce(
      throwError(() => new HttpErrorResponse({ status: 500 })),
    );
    await searchAndWait('far');
    expect(service.suggestions()).toEqual([]);

    suggestIngredients.mockReturnValueOnce(of({ suggestions: ['Farine'] }));
    await searchAndWait('fari');

    expect(service.suggestions()).toEqual(['Farine']);
  });

  it('should empty the suggestions and cancel a pending search with clear()', async () => {
    suggestIngredients.mockReturnValue(of({ suggestions: ['Farine'] }));
    await searchAndWait('far');

    service.search('fari');
    service.clear();
    await vi.advanceTimersByTimeAsync(DEBOUNCE_MS);

    expect(service.suggestions()).toEqual([]);
    expect(suggestIngredients).toHaveBeenCalledTimes(1);
  });
});
