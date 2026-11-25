import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { Recipe } from '../../../../core/contract/recipe.models';
import { IngredientQuantityPipe } from '../../../pantry/pipes/ingredient-quantity/ingredient-quantity.pipe';

@Component({
  selector: 'app-recipe-card',
  imports: [IngredientQuantityPipe],
  templateUrl: './recipe-card.component.html',
  styleUrl: './recipe-card.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RecipeCardComponent {
  readonly recipe = input.required<Recipe>();
}
