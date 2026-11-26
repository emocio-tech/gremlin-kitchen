import { ChangeDetectionStrategy, Component, computed, input, output, signal } from '@angular/core';

const MIN_QUERY_LENGTH = 2;
const NO_ACTIVE_OPTION = -1;

@Component({
  selector: 'app-ingredient-name-autocomplete',
  templateUrl: './ingredient-name-autocomplete.component.html',
  styleUrl: './ingredient-name-autocomplete.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class IngredientNameAutocompleteComponent {
  readonly value = input.required<string>();
  readonly suggestions = input.required<readonly string[]>();
  readonly label = input.required<string>();
  readonly inputId = input.required<string>();
  readonly invalid = input(false);
  readonly describedBy = input<string | null>(null);

  readonly valueChange = output<string>();
  readonly suggestionChosen = output<string>();

  private readonly focused = signal(false);
  private readonly activeIndex = signal(NO_ACTIVE_OPTION);

  protected readonly listboxId = computed(() => `${this.inputId()}-listbox`);
  protected readonly isQueryLongEnough = computed(() => this.value().length >= MIN_QUERY_LENGTH);
  protected readonly expanded = computed(
    () => this.focused() && this.isQueryLongEnough() && this.suggestions().length > 0,
  );
  protected readonly activeOptionId = computed(() => {
    const index = this.activeIndex();
    return this.expanded() && index >= 0 && index < this.suggestions().length
      ? this.optionId(index)
      : null;
  });
  protected readonly announcement = computed(() => {
    if (!this.focused() || !this.isQueryLongEnough()) {
      return '';
    }
    const count = this.suggestions().length;
    if (count === 0) {
      return 'Aucune suggestion';
    }
    return count === 1 ? '1 suggestion disponible' : `${count} suggestions disponibles`;
  });

  protected optionId(index: number): string {
    return `${this.inputId()}-option-${index}`;
  }

  protected onInput(event: Event): void {
    this.focused.set(true);
    this.activeIndex.set(NO_ACTIVE_OPTION);
    this.valueChange.emit((event.target as HTMLInputElement).value);
  }

  protected onFocus(): void {
    this.focused.set(true);
  }

  protected onBlur(): void {
    this.close();
  }

  protected onKeydown(event: KeyboardEvent): void {
    switch (event.key) {
      case 'ArrowDown':
        this.moveActive(event, 1);
        break;
      case 'ArrowUp':
        this.moveActive(event, -1);
        break;
      case 'Enter':
        this.pickActiveOption(event);
        break;
      case 'Escape':
        this.close();
        break;
    }
  }

  protected choose(suggestion: string): void {
    this.suggestionChosen.emit(suggestion);
    this.valueChange.emit(suggestion);
    this.close();
  }

  protected keepInputFocus(event: MouseEvent): void {
    event.preventDefault();
  }

  private moveActive(event: KeyboardEvent, step: 1 | -1): void {
    const count = this.suggestions().length;
    if (count === 0) {
      return;
    }
    event.preventDefault();
    this.focused.set(true);
    const current = this.activeIndex();
    const next =
      current === NO_ACTIVE_OPTION
        ? step === 1
          ? 0
          : count - 1
        : (current + step + count) % count;
    this.activeIndex.set(next);
  }

  private pickActiveOption(event: KeyboardEvent): void {
    const index = this.activeIndex();
    if (!this.expanded() || index < 0 || index >= this.suggestions().length) {
      return;
    }
    event.preventDefault();
    this.choose(this.suggestions()[index]);
  }

  private close(): void {
    this.focused.set(false);
    this.activeIndex.set(NO_ACTIVE_OPTION);
  }
}
