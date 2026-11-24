import { ChangeDetectionStrategy, Component, Signal, inject } from '@angular/core';
import { HealthService, HealthState } from '../../core/health/health.service';

@Component({
  selector: 'app-home',
  templateUrl: './home.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class HomeComponent {
  private readonly healthService = inject(HealthService);

  readonly healthState: Signal<HealthState> = this.healthService.healthState;
}
