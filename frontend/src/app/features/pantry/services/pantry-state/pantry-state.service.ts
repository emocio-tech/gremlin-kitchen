import { Injectable, Signal, computed, inject } from '@angular/core';
import { createApiCall } from '../../../../core/api/api-call';
import { PantryApiService } from '../pantry-api/pantry-api.service';
import { PantryIngredient, PantryStatus } from '../../models/pantry/pantry.model';

const FRENCH_COLLATOR = new Intl.Collator('fr');

/** Holds the pantry state; loads it at creation and again on retry(). */
@Injectable({ providedIn: 'root' })
export class PantryStateService {
  private readonly pantryApi = inject(PantryApiService);

  private readonly pantryCall = createApiCall(() => this.pantryApi.getPantry());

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
  readonly ingredients: Signal<readonly PantryIngredient[]> = computed(
    () => this.pantryCall.data()?.ingredients ?? [],
  );

  readonly sortedIngredients = computed<readonly PantryIngredient[]>(() =>
    [...this.ingredients()].sort((a, b) => FRENCH_COLLATOR.compare(a.name, b.name)),
  );
  readonly count = computed(() => this.ingredients().length);
  readonly isEmpty = computed(
    () => this.status() === 'loaded' && this.ingredients().length === 0,
  );

  constructor() {
    this.pantryCall.run();
  }

  retry(): void {
    this.pantryCall.retry();
  }
}
