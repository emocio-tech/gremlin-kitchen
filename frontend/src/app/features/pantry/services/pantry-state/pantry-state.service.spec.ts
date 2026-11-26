import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { Subject, TimeoutError, throwError } from 'rxjs';
import { PantryApiService } from '../pantry-api/pantry-api.service';
import { PantryStateService } from './pantry-state.service';
import { PantryIngredient, PantryResponse } from '../../models/pantry/pantry.model';

function ingredient(name: string): PantryIngredient {
  return { id: `id-${name}`, name, quantity: 1, unit: 'kg' };
}

describe('PantryStateService', () => {
  let response$: Subject<PantryResponse>;
  let getPantry: ReturnType<typeof vi.fn>;

  function createService(): PantryStateService {
    TestBed.configureTestingModule({
      providers: [{ provide: PantryApiService, useValue: { getPantry } }],
    });
    return TestBed.inject(PantryStateService);
  }

  beforeEach(() => {
    response$ = new Subject<PantryResponse>();
    getPantry = vi.fn(() => response$);
  });

  it('should be loading until the response arrives, then loaded', () => {
    const service = createService();
    expect(service.status()).toBe('loading');

    response$.next({ ingredients: [ingredient('Riz')] });

    expect(service.status()).toBe('loaded');
    expect(service.ingredients()).toEqual([ingredient('Riz')]);
  });

  it('should move to error on failure, then back to loading and loaded on retry()', () => {
    getPantry.mockReturnValueOnce(throwError(() => new Error('network')));
    const service = createService();
    expect(service.status()).toBe('error');

    service.retry();
    expect(service.status()).toBe('loading');

    response$.next({ ingredients: [ingredient('Riz')] });
    expect(service.status()).toBe('loaded');
  });

  it('should be empty only when loaded with no ingredient', () => {
    const service = createService();
    expect(service.isEmpty()).toBe(false);

    response$.next({ ingredients: [] });

    expect(service.isEmpty()).toBe(true);
    expect(service.count()).toBe(0);
  });

  it('should count the ingredients', () => {
    const service = createService();

    response$.next({ ingredients: [ingredient('Riz'), ingredient('Pâtes'), ingredient('Sel')] });

    expect(service.count()).toBe(3);
    expect(service.isEmpty()).toBe(false);
  });

  it('should sort the ingredients with the French collation', () => {
    const service = createService();

    response$.next({
      ingredients: [
        ingredient('Œufs'),
        ingredient('Farine de blé'),
        ingredient('Lentilles vertes'),
        ingredient('Épinards'),
      ],
    });

    expect(service.sortedIngredients().map((item) => item.name)).toEqual([
      'Épinards',
      'Farine de blé',
      'Lentilles vertes',
      'Œufs',
    ]);
  });

  it('should expose status and ingredients as read-only signals', () => {
    const service = createService();

    expect('set' in service.status).toBe(false);
    expect('update' in service.status).toBe(false);
    expect('set' in service.ingredients).toBe(false);
    expect('update' in service.ingredients).toBe(false);
  });

  it('should move to error when the server is unreachable', () => {
    getPantry.mockReturnValueOnce(
      throwError(() => new HttpErrorResponse({ status: 0, statusText: 'Unknown Error' })),
    );
    const service = createService();

    expect(service.status()).toBe('error');
  });

  it('should move to error when the request times out', () => {
    getPantry.mockReturnValueOnce(throwError(() => new TimeoutError()));
    const service = createService();

    expect(service.status()).toBe('error');
  });

  it('should move to error on an unexpected response', () => {
    getPantry.mockReturnValueOnce(
      throwError(() => new HttpErrorResponse({ status: 500, error: 'boom' })),
    );
    const service = createService();

    expect(service.status()).toBe('error');
  });

  it('should return to loading on retry() after a failure', () => {
    getPantry.mockReturnValueOnce(throwError(() => new TimeoutError()));
    const service = createService();
    expect(service.status()).toBe('error');

    service.retry();

    expect(service.status()).toBe('loading');
    expect(getPantry).toHaveBeenCalledTimes(2);
  });
});
