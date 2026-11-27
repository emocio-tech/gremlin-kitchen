import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/** Dumb list of generation notices: shown as received (text only), in the received order. */
@Component({
  selector: 'app-generation-notices',
  templateUrl: './generation-notices.component.html',
  styleUrl: './generation-notices.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class GenerationNoticesComponent {
  readonly notices = input.required<readonly string[]>();
}
