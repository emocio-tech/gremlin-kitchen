import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import {
  PantryAvailability,
  RecipeGenerationPanelComponent,
} from '../../components/recipe-generation-panel/recipe-generation-panel.component';
import { RecipeGenerationApiService } from '../../services/recipe-generation-api/recipe-generation-api.service';
import { RecipeGenerationStateService } from '../../services/recipe-generation-state/recipe-generation-state.service';
import { RecipesPantryService } from '../../services/recipes-pantry/recipes-pantry.service';

/** Providers live on the component so the pantry is read again each time the page opens. */
@Component({
  selector: 'app-recipes',
  imports: [RecipeGenerationPanelComponent],
  providers: [RecipeGenerationApiService, RecipeGenerationStateService, RecipesPantryService],
  templateUrl: './recipes.component.html',
  styleUrl: './recipes.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RecipesComponent {
  private readonly pantry = inject(RecipesPantryService);
  private readonly generationState = inject(RecipeGenerationStateService);

  readonly pantryAvailability = computed<PantryAvailability>(() => {
    switch (this.pantry.status()) {
      case 'idle':
      case 'loading':
        return 'loading';
      case 'error':
        return 'unavailable';
      case 'success':
        return this.pantry.data()?.ingredients.length === 0 ? 'empty' : 'ready';
    }
  });

  readonly generationStatus = this.generationState.status;
  readonly generatedRecipes = this.generationState.recipes;
  readonly generationError = this.generationState.error;

  generateRecipes(): void {
    this.generationState.generate();
  }
}
