import { Injectable, Signal, computed, inject, linkedSignal, signal } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';
import { createApiCall } from '../../../../core/api/api-call';
import { toApiError } from '../../../../core/api/api-error';
import { messageFor } from '../../../../core/api/api-error-messages';
import { PantryApiService } from '../pantry-api/pantry-api.service';
import { PANTRY_ERROR_MESSAGES } from '../pantry-error-messages/pantry-error-messages';
import {
  IngredientWriteRequest,
  PantryIngredient,
  PantryStatus,
  SaveStatus,
} from '../../models/pantry/pantry.model';

const FRENCH_COLLATOR = new Intl.Collator('fr');

/** Holds the pantry state; loads it at creation and again on retry(), and applies writes locally. */
@Injectable({ providedIn: 'root' })
export class PantryStateService {
  private readonly pantryApi = inject(PantryApiService);

  private readonly pantryCall = createApiCall(() => this.pantryApi.getPantry());

  private readonly writableSaveStatus = signal<SaveStatus>('idle');
  private readonly writableWriteError = signal<string | null>(null);

  readonly status: Signal<PantryStatus> = computed<PantryStatus>(() => {
    switch (this.pantryCall.status()) {
      case 'success':
        return 'loaded';
      case 'error':
        return 'error';
      default:
        return 'loading';
    }
  });

  /** Follows the loaded list; successful writes then adjust it locally until the next load. */
  private readonly localIngredients = linkedSignal<readonly PantryIngredient[]>(
    () => this.pantryCall.data()?.ingredients ?? [],
  );
  readonly ingredients: Signal<readonly PantryIngredient[]> = this.localIngredients.asReadonly();

  readonly sortedIngredients = computed<readonly PantryIngredient[]>(() =>
    [...this.ingredients()].sort((a, b) => FRENCH_COLLATOR.compare(a.name, b.name)),
  );
  readonly count = computed(() => this.ingredients().length);
  readonly isEmpty = computed(() => this.status() === 'loaded' && this.ingredients().length === 0);

  readonly saveStatus: Signal<SaveStatus> = this.writableSaveStatus.asReadonly();
  readonly writeError: Signal<string | null> = this.writableWriteError.asReadonly();

  constructor() {
    this.pantryCall.run();
  }

  retry(): void {
    this.pantryCall.retry();
  }

  addIngredient(request: IngredientWriteRequest): Promise<boolean> {
    return this.write(
      () => this.pantryApi.createIngredient(request),
      (created) => this.localIngredients.update((list) => [...list, created]),
    );
  }

  updateIngredient(id: string, request: IngredientWriteRequest): Promise<boolean> {
    return this.write(
      () => this.pantryApi.updateIngredient(id, request),
      (updated) =>
        this.localIngredients.update((list) =>
          list.map((item) => (item.id === id ? updated : item)),
        ),
    );
  }

  removeIngredient(id: string): Promise<boolean> {
    return this.write(
      () => this.pantryApi.deleteIngredient(id),
      () => this.localIngredients.update((list) => list.filter((item) => item.id !== id)),
    );
  }

  clearWriteError(): void {
    this.writableSaveStatus.set('idle');
    this.writableWriteError.set(null);
  }

  /** Runs one write; never rejects. Ignored (false) while another write is saving. */
  private async write<T>(
    source: () => Observable<T>,
    applyResult: (result: T) => void,
  ): Promise<boolean> {
    if (this.writableSaveStatus() === 'saving') {
      return false;
    }
    this.writableSaveStatus.set('saving');
    this.writableWriteError.set(null);
    try {
      applyResult(await firstValueFrom(source()));
      this.writableSaveStatus.set('idle');
      return true;
    } catch (failure) {
      this.handleFailure(failure);
      return false;
    }
  }

  private handleFailure(failure: unknown): void {
    const error = toApiError(failure);
    this.writableWriteError.set(messageFor(error, PANTRY_ERROR_MESSAGES));
    this.writableSaveStatus.set('error');
    if (error.kind === 'CONTRACT' && error.code === 'INGREDIENT_NOT_FOUND') {
      this.pantryCall.retry();
    }
  }
}
