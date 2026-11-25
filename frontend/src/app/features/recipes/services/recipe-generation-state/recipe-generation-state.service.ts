import { DestroyRef, Injectable, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { GenerationError, GenerationStatus, Recipe } from '../../../../core/contract/recipe.models';
import { RecipeGenerationApiService } from '../recipe-generation-api/recipe-generation-api.service';

/** Holds the recipe generation state; provided by the page, not root. */
@Injectable()
export class RecipeGenerationStateService {
  private readonly api = inject(RecipeGenerationApiService);
  private readonly destroyRef = inject(DestroyRef);

  private readonly statusState = signal<GenerationStatus>('idle');
  private readonly recipesState = signal<readonly Recipe[]>([]);
  private readonly errorState = signal<GenerationError | null>(null);

  readonly status = this.statusState.asReadonly();
  readonly recipes = this.recipesState.asReadonly();
  readonly error = this.errorState.asReadonly();
  readonly isLoading = computed(() => this.statusState() === 'loading');

  generate(): void {
    if (this.isLoading()) {
      return;
    }
    this.statusState.set('loading');
    this.errorState.set(null);
    this.api
      .generate()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (recipes) => {
          this.recipesState.set(recipes);
          this.statusState.set('success');
        },
        error: (error: GenerationError) => {
          this.errorState.set(error);
          this.statusState.set('error');
        },
      });
  }
}
