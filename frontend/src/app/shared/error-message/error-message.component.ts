import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';

@Component({
  selector: 'app-error-message',
  templateUrl: './error-message.component.html',
  styles: `
    div {
      padding: var(--space-4);
      background: var(--color-surface-alt);
      border: 1px solid var(--color-error);
      border-radius: var(--radius-lg);
    }

    button {
      padding: var(--space-2) var(--space-4);
      color: #ffffff;
      background: var(--color-green);
      border: none;
      border-radius: var(--radius-md);
      cursor: pointer;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ErrorMessageComponent {
  readonly message = input.required<string>();
  readonly retry = output<void>();
}
