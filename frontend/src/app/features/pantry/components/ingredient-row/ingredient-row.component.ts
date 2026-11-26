import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  input,
  output,
  signal,
} from '@angular/core';
import { IngredientQuantityPipe } from '../../../../shared/ingredient-quantity/ingredient-quantity.pipe';
import type {
  IngredientDraft,
  IngredientWriteRequest,
  PantryIngredient,
  SaveStatus,
} from '../../models/pantry/pantry.model';
import { IngredientFormComponent } from '../ingredient-form/ingredient-form.component';

type RowMode = 'view' | 'edit' | 'confirmingDelete';

/**
 * Dumb pantry table row, used as `<tr app-ingredient-row>` inside a `<tbody>`.
 * The page renders three columns (name, quantity, actions); in edit mode the row spans all of them.
 *
 * Success detection: the row switches back to view mode on its own when `saveStatus` goes from
 * 'saving' to 'idle' (a failed save goes to 'error', so the row stays in edit mode with the typed
 * values and the server error). No extra input is needed.
 */
@Component({
  selector: 'tr[app-ingredient-row]',
  imports: [IngredientFormComponent, IngredientQuantityPipe],
  templateUrl: './ingredient-row.component.html',
  styleUrl: './ingredient-row.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class IngredientRowComponent {
  readonly ingredient = input.required<PantryIngredient>();
  readonly saveStatus = input.required<SaveStatus>();
  readonly errorMessage = input<string | null>(null);
  readonly suggestions = input<readonly string[]>([]);
  /** True while a write is in progress on a different form/row, to prevent a concurrent write. */
  readonly otherWriteInProgress = input(false);

  readonly update = output<{ id: string; request: IngredientWriteRequest }>();
  readonly remove = output<string>();
  readonly nameChange = output<string>();
  readonly suggestionChosen = output<string>();
  /**
   * Emitted when the user cancels the edit or the delete confirmation, so the page can drop a
   * stale write error and the suggestion list (a failed update or delete leaves an error behind).
   */
  readonly editCancelled = output<void>();

  protected readonly mode = signal<RowMode>('view');
  protected readonly draft = computed<IngredientDraft>(() => {
    const { name, quantity, unit } = this.ingredient();
    return { name, quantity, unit };
  });

  /** Disabled while this row's own write is saving, or another write is in progress elsewhere. */
  protected readonly actionsDisabled = computed(
    () => this.saveStatus() === 'saving' || this.otherWriteInProgress(),
  );

  private previousStatus: SaveStatus | null = null;

  constructor() {
    effect(() => {
      const status = this.saveStatus();
      if (this.previousStatus === 'saving' && status === 'idle') {
        this.mode.set('view');
      }
      this.previousStatus = status;
    });
  }

  protected startEditing(): void {
    this.mode.set('edit');
  }

  protected askDeleteConfirmation(): void {
    this.mode.set('confirmingDelete');
  }

  protected cancel(): void {
    this.mode.set('view');
    this.editCancelled.emit();
  }

  protected save(request: IngredientWriteRequest): void {
    this.update.emit({ id: this.ingredient().id, request });
  }

  protected confirmDelete(): void {
    this.remove.emit(this.ingredient().id);
  }
}
