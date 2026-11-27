import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { GenerationError, GenerationStatus, Recipe } from '../../../../core/contract/recipe.models';
import { RECIPE_ERROR_MESSAGES } from '../../services/recipe-error-messages/recipe-error-messages';
import { GenerationNoticesComponent } from '../generation-notices/generation-notices.component';
import { RecipeCardComponent } from '../recipe-card/recipe-card.component';

export type PantryAvailability = 'loading' | 'ready' | 'empty' | 'unavailable';

@Component({
  selector: 'app-recipe-generation-panel',
  imports: [GenerationNoticesComponent, RecipeCardComponent],
  templateUrl: './recipe-generation-panel.component.html',
  styleUrl: './recipe-generation-panel.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RecipeGenerationPanelComponent {
  readonly pantryStatus = input.required<PantryAvailability>();
  readonly status = input.required<GenerationStatus>();
  readonly recipes = input.required<readonly Recipe[]>();
  readonly notices = input<readonly string[]>([]);
  readonly error = input.required<GenerationError | null>();

  readonly craving = input.required<string>();
  readonly cravingRemaining = input.required<number>();
  readonly isCravingTooLong = input.required<boolean>();
  readonly canGenerateWithoutCraving = input.required<boolean>();

  readonly generateRequested = output<void>();
  readonly cravingChanged = output<string>();
  readonly generateWithoutCravingRequested = output<void>();

  protected readonly isLoading = computed(() => this.status() === 'loading');
  protected readonly isButtonDisabled = computed(
    () => this.pantryStatus() !== 'ready' || this.isLoading() || this.isCravingTooLong(),
  );
  protected readonly isSecondaryButtonDisabled = computed(
    () => this.pantryStatus() !== 'ready' || this.isLoading(),
  );
  protected readonly overflow = computed(() => -this.cravingRemaining());
  protected readonly errorMessage = computed(() => {
    const error = this.error();
    return error === null ? null : RECIPE_ERROR_MESSAGES[error];
  });
}
