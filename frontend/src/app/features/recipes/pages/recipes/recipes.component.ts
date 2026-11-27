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
  readonly generationNotices = this.generationState.notices;
  readonly generationError = this.generationState.error;

  readonly craving = this.generationState.craving;
  readonly cravingRemaining = this.generationState.cravingRemaining;
  readonly isCravingTooLong = this.generationState.isCravingTooLong;
  readonly canGenerateWithoutCraving = this.generationState.canGenerateWithoutCraving;

  updateCraving(text: string): void {
    this.generationState.setCraving(text);
  }

  generateWithoutCraving(): void {
    this.generationState.generateWithoutCraving();
  }

  generateRecipes(): void {
    this.generationState.generate();
  }
}
