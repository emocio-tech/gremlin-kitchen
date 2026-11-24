import { Injectable, Signal, computed, inject, signal } from '@angular/core';
import { PantryApiService } from '../pantry-api/pantry-api.service';
import { PantryIngredient, PantryStatus } from '../../models/pantry/pantry.model';

const FRENCH_COLLATOR = new Intl.Collator('fr');

/** Holds the pantry state; loads it at creation and again on retry(). */
@Injectable({ providedIn: 'root' })
export class PantryStateService {
  private readonly pantryApi = inject(PantryApiService);

  private readonly statusSignal = signal<PantryStatus>('loading');
  private readonly ingredientsSignal = signal<readonly PantryIngredient[]>([]);

  readonly status: Signal<PantryStatus> = this.statusSignal.asReadonly();
  readonly ingredients: Signal<readonly PantryIngredient[]> = this.ingredientsSignal.asReadonly();

  readonly sortedIngredients = computed<readonly PantryIngredient[]>(() =>
    [...this.ingredientsSignal()].sort((a, b) => FRENCH_COLLATOR.compare(a.name, b.name)),
  );
  readonly count = computed(() => this.ingredientsSignal().length);
  readonly isEmpty = computed(
    () => this.statusSignal() === 'loaded' && this.ingredientsSignal().length === 0,
  );

  constructor() {
    this.load();
  }

  retry(): void {
    this.load();
  }

  private load(): void {
    this.statusSignal.set('loading');
    this.pantryApi.getPantry().subscribe({
      next: (response) => {
        this.ingredientsSignal.set(response.ingredients);
        this.statusSignal.set('loaded');
      },
      error: () => this.statusSignal.set('error'),
    });
  }
}
