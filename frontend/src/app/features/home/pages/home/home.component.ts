import { ChangeDetectionStrategy, Component, Signal, inject } from '@angular/core';
import { HealthState, HealthStateService } from '../../../../core/health/health-state.service';

@Component({
  selector: 'app-home',
  templateUrl: './home.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class HomeComponent {
  private readonly healthStateService = inject(HealthStateService);

  readonly healthState: Signal<HealthState> = this.healthStateService.healthState;
}
