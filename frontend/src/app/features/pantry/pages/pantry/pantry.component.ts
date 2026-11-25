import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import {
  PantryAvailability,
  RecipeGenerationPanelComponent,
} from '../../../recipes/components/recipe-generation-panel/recipe-generation-panel.component';
import { RecipeGenerationApiService } from '../../../recipes/services/recipe-generation-api/recipe-generation-api.service';
import { RecipeGenerationStateService } from '../../../recipes/services/recipe-generation-state/recipe-generation-state.service';
import { IngredientQuantityPipe } from '../../pipes/ingredient-quantity/ingredient-quantity.pipe';
import { PantryStateService } from '../../services/pantry-state/pantry-state.service';

@Component({
  selector: 'app-pantry',
  imports: [IngredientQuantityPipe, RecipeGenerationPanelComponent],
  providers: [RecipeGenerationApiService, RecipeGenerationStateService],
  templateUrl: './pantry.component.html',
  styleUrl: './pantry.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PantryComponent {
  private readonly pantryState = inject(PantryStateService);
  private readonly generationState = inject(RecipeGenerationStateService);

  readonly status = this.pantryState.status;
  readonly ingredients = this.pantryState.sortedIngredients;
  readonly count = this.pantryState.count;
  readonly isEmpty = this.pantryState.isEmpty;

  readonly pantryAvailability = computed<PantryAvailability>(() => {
    switch (this.pantryState.status()) {
      case 'loading':
        return 'loading';
      case 'error':
        return 'unavailable';
      case 'loaded':
        return this.pantryState.isEmpty() ? 'empty' : 'ready';
    }
  });

  readonly generationStatus = this.generationState.status;
  readonly generatedRecipes = this.generationState.recipes;
  readonly generationError = this.generationState.error;

  generateRecipes(): void {
    this.generationState.generate();
  }

  retry(): void {
    this.pantryState.retry();
  }
}
