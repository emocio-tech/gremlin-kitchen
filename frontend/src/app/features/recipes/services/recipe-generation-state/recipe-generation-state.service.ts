import { DestroyRef, Injectable, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  CRAVING_MAX_LENGTH,
  GenerationError,
  GenerationStatus,
  Recipe,
} from '../../../../core/contract/recipe.models';
import { RecipeGenerationApiService } from '../recipe-generation-api/recipe-generation-api.service';

/** Holds the recipe generation state; provided by the page, not root. */
@Injectable()
export class RecipeGenerationStateService {
  private readonly api = inject(RecipeGenerationApiService);
  private readonly destroyRef = inject(DestroyRef);

  private readonly statusState = signal<GenerationStatus>('idle');
  private readonly recipesState = signal<readonly Recipe[]>([]);
  private readonly noticesState = signal<readonly string[]>([]);
  private readonly errorState = signal<GenerationError | null>(null);
  private readonly cravingState = signal('');
  private readonly lastRequestHadCravingState = signal(false);

  readonly status = this.statusState.asReadonly();
  readonly recipes = this.recipesState.asReadonly();
  readonly notices = this.noticesState.asReadonly();
  readonly error = this.errorState.asReadonly();
  readonly isLoading = computed(() => this.statusState() === 'loading');
  readonly craving = this.cravingState.asReadonly();
  /** Counted in code points, like the contract's `maxLength`. */
  readonly cravingLength = computed(() => [...this.cravingState()].length);
  readonly cravingRemaining = computed(() => CRAVING_MAX_LENGTH - this.cravingLength());
  readonly isCravingTooLong = computed(() => this.cravingRemaining() < 0);
  /** Fixed when the request is sent: whether it carried a craving. */
  readonly lastRequestHadCraving = this.lastRequestHadCravingState.asReadonly();
  readonly canGenerateWithoutCraving = computed(
    () =>
      this.statusState() === 'error' &&
      this.errorState() === 'GENERATION_IMPOSSIBLE' &&
      this.lastRequestHadCravingState(),
  );

  setCraving(text: string): void {
    this.cravingState.set(text);
  }

  generate(): void {
    if (this.isLoading() || this.isCravingTooLong()) {
      return;
    }
    const craving = this.cravingState().trim();
    this.lastRequestHadCravingState.set(craving !== '');
    this.statusState.set('loading');
    this.errorState.set(null);
    // Never keep stale results on screen: they may predate a newly declared allergen.
    this.recipesState.set([]);
    this.noticesState.set([]);
    this.api
      .generate(craving === '' ? undefined : craving)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ({ recipes, notices }) => {
          this.recipesState.set(recipes);
          this.noticesState.set(notices);
          this.statusState.set('success');
        },
        error: (error: GenerationError) => {
          this.errorState.set(error);
          this.statusState.set('error');
        },
      });
  }

  generateWithoutCraving(): void {
    if (this.isLoading()) {
      return;
    }
    this.cravingState.set('');
    this.generate();
  }
}
