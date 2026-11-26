import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { ErrorMessageComponent } from '../../../../shared/error-message/error-message.component';
import { LoadingIndicatorComponent } from '../../../../shared/loading-indicator/loading-indicator.component';
import { IngredientFormComponent } from '../../components/ingredient-form/ingredient-form.component';
import { IngredientRowComponent } from '../../components/ingredient-row/ingredient-row.component';
import type {
  IngredientDraft,
  IngredientWriteRequest,
  SaveStatus,
} from '../../models/pantry/pantry.model';
import { IngredientSuggestionsService } from '../../services/ingredient-suggestions/ingredient-suggestions.service';
import { PantryStateService } from '../../services/pantry-state/pantry-state.service';

/** Which form the suggestions currently belong to, or which write is in progress. */
const ADD_FORM = 'add';
type FormTarget = typeof ADD_FORM | string;

function emptyDraft(): IngredientDraft {
  return { name: '', quantity: null, unit: null };
}

@Component({
  selector: 'app-pantry',
  imports: [
    ErrorMessageComponent,
    IngredientFormComponent,
    IngredientRowComponent,
    LoadingIndicatorComponent,
  ],
  templateUrl: './pantry.component.html',
  styleUrl: './pantry.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PantryComponent {
  private readonly pantryState = inject(PantryStateService);
  private readonly ingredientSuggestions = inject(IngredientSuggestionsService);

  readonly status = this.pantryState.status;
  readonly ingredients = this.pantryState.sortedIngredients;
  readonly count = this.pantryState.count;
  readonly isEmpty = this.pantryState.isEmpty;

  /** A fresh reference resets the add form; it is left untouched after a failed save. */
  protected readonly addDraft = signal<IngredientDraft>(emptyDraft());

  private readonly writeTarget = signal<FormTarget | null>(null);
  private readonly suggestionsOwner = signal<FormTarget | null>(null);

  protected readonly addSaveStatus = computed(() => this.saveStatusFor(ADD_FORM));
  protected readonly addErrorMessage = computed(() => this.errorMessageFor(ADD_FORM));
  protected readonly addSuggestions = computed(() => this.suggestionsFor(ADD_FORM));
  protected readonly addOtherWriteInProgress = computed(() => this.otherWriteInProgressFor(ADD_FORM));

  retry(): void {
    this.pantryState.retry();
  }

  protected rowSaveStatus(id: string): SaveStatus {
    return this.saveStatusFor(id);
  }

  protected rowErrorMessage(id: string): string | null {
    return this.errorMessageFor(id);
  }

  protected rowSuggestions(id: string): readonly string[] {
    return this.suggestionsFor(id);
  }

  protected rowOtherWriteInProgress(id: string): boolean {
    return this.otherWriteInProgressFor(id);
  }

  protected async addIngredient(request: IngredientWriteRequest): Promise<void> {
    this.writeTarget.set(ADD_FORM);
    if (await this.pantryState.addIngredient(request)) {
      this.addDraft.set(emptyDraft());
      this.finishWrite();
    }
  }

  protected async updateIngredient(update: {
    id: string;
    request: IngredientWriteRequest;
  }): Promise<void> {
    this.writeTarget.set(update.id);
    if (await this.pantryState.updateIngredient(update.id, update.request)) {
      this.finishWrite();
    }
  }

  protected async removeIngredient(id: string): Promise<void> {
    this.writeTarget.set(id);
    if (await this.pantryState.removeIngredient(id)) {
      this.finishWrite();
    }
  }

  protected searchSuggestions(owner: FormTarget, name: string): void {
    this.suggestionsOwner.set(owner);
    this.ingredientSuggestions.search(name);
  }

  /** A picked suggestion needs no new search: just close the list. */
  protected closeSuggestions(): void {
    this.suggestionsOwner.set(null);
    this.ingredientSuggestions.clear();
  }

  /** Cancelling an edit or a delete confirmation drops the stale error and the suggestions. */
  protected cancelRowEdit(): void {
    this.pantryState.clearWriteError();
    this.writeTarget.set(null);
    this.closeSuggestions();
  }

  private finishWrite(): void {
    this.writeTarget.set(null);
    this.suggestionsOwner.set(null);
    this.ingredientSuggestions.clear();
  }

  private saveStatusFor(target: FormTarget): SaveStatus {
    return this.writeTarget() === target ? this.pantryState.saveStatus() : 'idle';
  }

  private errorMessageFor(target: FormTarget): string | null {
    return this.writeTarget() === target ? this.pantryState.writeError() : null;
  }

  private suggestionsFor(target: FormTarget): readonly string[] {
    return this.suggestionsOwner() === target ? this.ingredientSuggestions.suggestions() : [];
  }

  /**
   * True when a write is in progress on a different target, so this one must stay disabled too:
   * a single write is handled at a time (see `PantryStateService.write`), and letting any other
   * button stay clickable would let the user trigger a second write that would be silently ignored.
   */
  private otherWriteInProgressFor(target: FormTarget): boolean {
    return this.pantryState.saveStatus() === 'saving' && this.writeTarget() !== target;
  }
}
