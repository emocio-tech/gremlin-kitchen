import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  input,
  linkedSignal,
  output,
  signal,
  untracked,
} from '@angular/core';
import type { Unit } from '../../../../core/contract/recipe.models';
import type {
  IngredientDraft,
  IngredientWriteRequest,
  SaveStatus,
} from '../../models/pantry/pantry.model';
import { IngredientNameAutocompleteComponent } from '../ingredient-name-autocomplete/ingredient-name-autocomplete.component';
import {
  toWriteRequest,
  validateIngredientForm,
} from '../../services/ingredient-form-validation/ingredient-form-validation';

interface UnitOption {
  readonly value: Unit;
  readonly label: string;
}

const UNIT_OPTIONS: readonly UnitOption[] = [
  { value: 'g', label: 'g' },
  { value: 'kg', label: 'kg' },
  { value: 'ml', label: 'ml' },
  { value: 'l', label: 'l' },
  { value: 'tsp', label: 'c. à café (tsp)' },
  { value: 'tbsp', label: 'c. à soupe (tbsp)' },
  { value: 'unit', label: 'unité (unit)' },
];

let nextInstanceId = 0;

/**
 * Dumb ingredient form (add or edit). Validation errors are shown per field after the first
 * submission attempt; nothing is emitted while the draft is invalid.
 *
 * Reset: the form never clears itself. Whenever the `initialValue` input receives a new
 * reference (including a fresh empty draft), the fields are re-initialised and the errors hidden.
 * After a failed save the page simply leaves `initialValue` untouched, so the typed values stay.
 *
 * Server error: `errorMessage` is hidden as soon as the user edits a field or submits an invalid
 * draft, and shown again only when the input receives a new value (a new failed save).
 *
 * Suggestion picked: the form emits `suggestionChosen` and does not emit `nameChange` for the
 * picked value, so the page does not run a new search for it.
 */
@Component({
  selector: 'app-ingredient-form',
  imports: [IngredientNameAutocompleteComponent],
  templateUrl: './ingredient-form.component.html',
  styleUrl: './ingredient-form.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class IngredientFormComponent {
  readonly saveStatus = input.required<SaveStatus>();
  readonly errorMessage = input<string | null>(null);
  readonly initialValue = input<IngredientDraft | null>(null);
  readonly submitLabel = input('Ajouter');
  readonly cancellable = input(false);
  readonly suggestions = input<readonly string[]>([]);
  /** True while a write is in progress on a different form/row, to prevent a concurrent write. */
  readonly otherWriteInProgress = input(false);

  readonly save = output<IngredientWriteRequest>();
  readonly cancel = output<void>();
  readonly nameChange = output<string>();
  readonly suggestionChosen = output<string>();

  protected readonly unitOptions = UNIT_OPTIONS;
  protected readonly ids = {
    name: `ingredient-form-${nextInstanceId}-name`,
    quantity: `ingredient-form-${nextInstanceId}-quantity`,
    unit: `ingredient-form-${nextInstanceId++}-unit`,
  };

  protected readonly name = signal('');
  protected readonly quantity = signal<number | null>(null);
  protected readonly unit = signal<Unit | null>(null);
  private readonly submitted = signal(false);
  /** Reset to false each time `errorMessage` changes. */
  private readonly serverErrorDismissed = linkedSignal<string | null, boolean>({
    source: this.errorMessage,
    computation: () => false,
  });
  protected readonly visibleErrorMessage = computed(() =>
    this.serverErrorDismissed() ? null : this.errorMessage(),
  );
  private chosenName: string | null = null;

  /** Disabled while this form's own write is saving, or another write is in progress elsewhere. */
  protected readonly submitDisabled = computed(
    () => this.saveStatus() === 'saving' || this.otherWriteInProgress(),
  );

  protected readonly errors = computed(() =>
    this.submitted()
      ? validateIngredientForm({ name: this.name(), quantity: this.quantity(), unit: this.unit() })
      : {},
  );

  constructor() {
    effect(() => {
      const value = this.initialValue();
      untracked(() => {
        this.name.set(value?.name ?? '');
        this.quantity.set(value?.quantity ?? null);
        this.unit.set(value?.unit ?? null);
        this.submitted.set(false);
      });
    });
  }

  protected onSuggestionChosen(value: string): void {
    this.chosenName = value;
    this.suggestionChosen.emit(value);
  }

  protected onNameChange(value: string): void {
    this.serverErrorDismissed.set(true);
    this.name.set(value);
    if (this.chosenName === value) {
      this.chosenName = null;
      return;
    }
    this.chosenName = null;
    this.nameChange.emit(value);
  }

  protected onQuantityInput(event: Event): void {
    this.serverErrorDismissed.set(true);
    const input = event.target as HTMLInputElement;
    this.quantity.set(input.value === '' ? null : input.valueAsNumber);
  }

  protected onUnitChange(event: Event): void {
    this.serverErrorDismissed.set(true);
    const value = (event.target as HTMLSelectElement).value;
    this.unit.set(value === '' ? null : (value as Unit));
  }

  protected onSubmit(event: Event): void {
    event.preventDefault();
    if (this.submitDisabled()) {
      return;
    }
    this.submitted.set(true);
    const draft: IngredientDraft = {
      name: this.name(),
      quantity: this.quantity(),
      unit: this.unit(),
    };
    if (Object.keys(validateIngredientForm(draft)).length === 0) {
      this.save.emit(toWriteRequest(draft));
    } else {
      this.serverErrorDismissed.set(true);
    }
  }
}
