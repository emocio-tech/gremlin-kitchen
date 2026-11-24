import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { IngredientQuantityPipe } from '../../pipes/ingredient-quantity/ingredient-quantity.pipe';
import { PantryStateService } from '../../services/pantry-state/pantry-state.service';

@Component({
  selector: 'app-pantry',
  imports: [IngredientQuantityPipe],
  templateUrl: './pantry.component.html',
  styleUrl: './pantry.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PantryComponent {
  private readonly pantryState = inject(PantryStateService);

  readonly status = this.pantryState.status;
  readonly ingredients = this.pantryState.sortedIngredients;
  readonly count = this.pantryState.count;
  readonly isEmpty = this.pantryState.isEmpty;

  retry(): void {
    this.pantryState.retry();
  }
}
