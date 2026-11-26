import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { Subject, TimeoutError, of, throwError } from 'rxjs';
import { messageFor } from '../../../../core/api/api-error-messages';
import { PantryApiService } from '../pantry-api/pantry-api.service';
import { PANTRY_ERROR_MESSAGES } from '../pantry-error-messages/pantry-error-messages';
import { PantryStateService } from './pantry-state.service';
import {
  IngredientWriteRequest,
  PantryIngredient,
  PantryResponse,
} from '../../models/pantry/pantry.model';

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

  describe('writes', () => {
    const request: IngredientWriteRequest = { name: 'Beurre', quantity: 250, unit: 'g' };
    let createIngredient: ReturnType<typeof vi.fn>;
    let updateIngredient: ReturnType<typeof vi.fn>;
    let deleteIngredient: ReturnType<typeof vi.fn>;

    function loadedService(initial: PantryIngredient[]): PantryStateService {
      createIngredient = vi.fn();
      updateIngredient = vi.fn();
      deleteIngredient = vi.fn();
      TestBed.configureTestingModule({
        providers: [
          {
            provide: PantryApiService,
            useValue: { getPantry, createIngredient, updateIngredient, deleteIngredient },
          },
        ],
      });
      const service = TestBed.inject(PantryStateService);
      response$.next({ ingredients: initial });
      return service;
    }

    function contractError(status: number, code: string): HttpErrorResponse {
      return new HttpErrorResponse({ status, error: { code } });
    }

    const names = (service: PantryStateService) => service.sortedIngredients().map((i) => i.name);

    it('should start idle with no write error', () => {
      const service = loadedService([]);

      expect(service.saveStatus()).toBe('idle');
      expect(service.writeError()).toBeNull();
      expect('set' in service.saveStatus).toBe(false);
      expect('set' in service.writeError).toBe(false);
    });

    it('should add the created ingredient, sorted, without reloading', async () => {
      const service = loadedService([ingredient('Riz'), ingredient('Sel')]);
      createIngredient.mockReturnValue(of({ id: 'new', ...request }));

      const result = await service.addIngredient(request);

      expect(result).toBe(true);
      expect(createIngredient).toHaveBeenCalledWith(request);
      expect(names(service)).toEqual(['Beurre', 'Riz', 'Sel']);
      expect(service.saveStatus()).toBe('idle');
      expect(service.writeError()).toBeNull();
      expect(getPantry).toHaveBeenCalledTimes(1);
    });

    it('should replace the updated ingredient by id and keep the order sorted', async () => {
      const service = loadedService([
        { id: 'a', name: 'Riz', quantity: 1, unit: 'kg' },
        { id: 'b', name: 'Sel', quantity: 1, unit: 'kg' },
      ]);
      updateIngredient.mockReturnValue(of({ id: 'b', name: 'Ail', quantity: 3, unit: 'g' }));

      const result = await service.updateIngredient('b', { name: 'Ail', quantity: 3, unit: 'g' });

      expect(result).toBe(true);
      expect(updateIngredient).toHaveBeenCalledWith('b', { name: 'Ail', quantity: 3, unit: 'g' });
      expect(service.sortedIngredients()).toEqual([
        { id: 'b', name: 'Ail', quantity: 3, unit: 'g' },
        { id: 'a', name: 'Riz', quantity: 1, unit: 'kg' },
      ]);
      expect(service.count()).toBe(2);
    });

    it('should remove the deleted ingredient and become empty after the last one', async () => {
      const service = loadedService([{ id: 'a', name: 'Riz', quantity: 1, unit: 'kg' }]);
      deleteIngredient.mockReturnValue(of(undefined));

      const result = await service.removeIngredient('a');

      expect(result).toBe(true);
      expect(deleteIngredient).toHaveBeenCalledWith('a');
      expect(service.ingredients()).toEqual([]);
      expect(service.isEmpty()).toBe(true);
    });

    it.each([
      [
        '409 conflict',
        contractError(409, 'INGREDIENT_ALREADY_EXISTS'),
        'Cet ingrédient existe déjà dans votre garde-manger.',
      ],
      ['400 invalid', contractError(400, 'INVALID_REQUEST'), PANTRY_ERROR_MESSAGES.INVALID_REQUEST],
      ['network', new HttpErrorResponse({ status: 0 }), messageFor({ kind: 'UNREACHABLE' })],
      ['timeout', new TimeoutError(), messageFor({ kind: 'TIMEOUT' })],
    ])(
      'should keep the list and expose the message on a %s failure',
      async (_name, failure, message) => {
        const service = loadedService([ingredient('Riz')]);
        createIngredient.mockReturnValue(throwError(() => failure));

        const result = await service.addIngredient(request);

        expect(result).toBe(false);
        expect(service.saveStatus()).toBe('error');
        expect(service.writeError()).toBe(message);
        expect(names(service)).toEqual(['Riz']);
      },
    );

    it('should resolve false and keep the list when an update or a removal fails', async () => {
      const service = loadedService([{ id: 'a', name: 'Riz', quantity: 1, unit: 'kg' }]);
      updateIngredient.mockReturnValue(
        throwError(() => contractError(409, 'INGREDIENT_ALREADY_EXISTS')),
      );
      deleteIngredient.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 0 })));

      expect(await service.updateIngredient('a', request)).toBe(false);
      expect(await service.removeIngredient('a')).toBe(false);
      expect(service.saveStatus()).toBe('error');
      expect(names(service)).toEqual(['Riz']);
    });

    it.each(['update', 'remove'] as const)(
      'should reload the list and keep the not-found message on a 404 during %s',
      async (kind) => {
        const service = loadedService([{ id: 'a', name: 'Riz', quantity: 1, unit: 'kg' }]);
        const notFound = throwError(() => contractError(404, 'INGREDIENT_NOT_FOUND'));
        updateIngredient.mockReturnValue(notFound);
        deleteIngredient.mockReturnValue(notFound);

        const result =
          kind === 'update'
            ? await service.updateIngredient('a', request)
            : await service.removeIngredient('a');

        expect(result).toBe(false);
        expect(getPantry).toHaveBeenCalledTimes(2);
        response$.next({ ingredients: [] });
        expect(service.ingredients()).toEqual([]);
        expect(service.writeError()).toBe("Cet ingrédient n'existe plus.");
        expect(service.saveStatus()).toBe('error');
      },
    );

    it('should ignore a write while another one is saving', async () => {
      const service = loadedService([]);
      const pending$ = new Subject<PantryIngredient>();
      createIngredient.mockReturnValue(pending$);

      const first = service.addIngredient(request);
      expect(service.saveStatus()).toBe('saving');
      const second = await service.addIngredient(request);

      expect(second).toBe(false);
      expect(createIngredient).toHaveBeenCalledTimes(1);

      pending$.next({ id: 'x', ...request });
      pending$.complete();
      expect(await first).toBe(true);
      expect(service.saveStatus()).toBe('idle');
    });

    it('should reset the error with clearWriteError()', async () => {
      const service = loadedService([]);
      createIngredient.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 0 })));
      await service.addIngredient(request);

      service.clearWriteError();

      expect(service.saveStatus()).toBe('idle');
      expect(service.writeError()).toBeNull();
    });

    it('should clear a previous error when a new write starts', async () => {
      const service = loadedService([]);
      createIngredient.mockReturnValueOnce(throwError(() => new HttpErrorResponse({ status: 0 })));
      await service.addIngredient(request);
      createIngredient.mockReturnValueOnce(of({ id: 'x', ...request }));

      expect(await service.addIngredient(request)).toBe(true);
      expect(service.writeError()).toBeNull();
      expect(service.saveStatus()).toBe('idle');
    });
  });
});
