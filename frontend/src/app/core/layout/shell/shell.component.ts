import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { ErrorMessageComponent } from '../../../shared/error-message/error-message.component';
import { DESTINATIONS } from '../destinations';
import { NavigationErrorService } from '../navigation-error.service';

@Component({
  selector: 'app-shell',
  imports: [RouterLink, RouterLinkActive, RouterOutlet, ErrorMessageComponent],
  templateUrl: './shell.component.html',
  styleUrl: './shell.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ShellComponent {
  protected readonly navigationError = inject(NavigationErrorService);
  protected readonly destinations = DESTINATIONS;

  protected retry(): void {
    void this.navigationError.retry();
  }
}
