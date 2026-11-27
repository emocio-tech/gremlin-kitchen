import {
  ChangeDetectionStrategy,
  Component,
  computed,
  input,
  linkedSignal,
  output,
} from '@angular/core';
import { validateNewAllergen } from '../../services/allergen-validation/allergen-validation';
import type { SaveStatus } from '../../services/profile-state/profile-state.service';

let nextInstanceId = 0;

/**
 * Dumb allergen editor: lists the allergens as given and lets the user add or remove one.
 * Local validation errors (blank, > 50 characters, list full) are shown after a submission and
 * hidden when the input is edited. The typed text is cleared whenever the `allergens` input
 * receives a new list (successful save) and kept otherwise (failed save).
 */
@Component({
  selector: 'app-allergen-editor',
  templateUrl: './allergen-editor.component.html',
  styleUrl: './allergen-editor.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AllergenEditorComponent {
  readonly allergens = input.required<readonly string[]>();
  readonly saveStatus = input.required<SaveStatus>();
  readonly errorMessage = input<string | null>(null);

  readonly add = output<string>();
  readonly remove = output<string>();

  protected readonly inputId = `allergen-editor-${nextInstanceId++}-name`;
  protected readonly isSaving = computed(() => this.saveStatus() === 'saving');

  protected readonly draft = linkedSignal<readonly string[], string>({
    source: this.allergens,
    computation: () => '',
  });
  protected readonly localError = linkedSignal<readonly string[], string | null>({
    source: this.allergens,
    computation: () => null,
  });
  /** Reset to false each time `errorMessage` changes. */
  private readonly serverErrorDismissed = linkedSignal<string | null, boolean>({
    source: this.errorMessage,
    computation: () => false,
  });
  protected readonly visibleServerError = computed(() =>
    this.serverErrorDismissed() ? null : this.errorMessage(),
  );

  protected onInput(event: Event): void {
    this.draft.set((event.target as HTMLInputElement).value);
    this.localError.set(null);
    this.serverErrorDismissed.set(true);
  }

  protected onSubmit(event: Event): void {
    event.preventDefault();
    if (this.isSaving()) {
      return;
    }
    const error = validateNewAllergen(this.draft(), this.allergens().length);
    this.localError.set(error);
    if (error === null) {
      this.add.emit(this.draft().trim());
    } else {
      this.serverErrorDismissed.set(true);
    }
  }
}
