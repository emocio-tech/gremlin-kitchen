import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { ErrorMessageComponent } from '../../../../shared/error-message/error-message.component';
import { LoadingIndicatorComponent } from '../../../../shared/loading-indicator/loading-indicator.component';
import { AllergenEditorComponent } from '../../components/allergen-editor/allergen-editor.component';
import { ProfileStateService } from '../../services/profile-state/profile-state.service';

/** The state service lives on the component so the profile is read again each time the page opens. */
@Component({
  selector: 'app-profile',
  imports: [AllergenEditorComponent, ErrorMessageComponent, LoadingIndicatorComponent],
  providers: [ProfileStateService],
  templateUrl: './profile.component.html',
  styleUrl: './profile.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProfileComponent {
  private readonly profileState = inject(ProfileStateService);

  readonly status = this.profileState.status;
  readonly loadError = this.profileState.loadError;
  readonly allergens = this.profileState.allergens;
  readonly saveStatus = this.profileState.saveStatus;
  readonly saveError = this.profileState.saveError;

  retry(): void {
    this.profileState.retry();
  }

  protected addAllergen(name: string): void {
    void this.profileState.addAllergen(name);
  }

  protected removeAllergen(name: string): void {
    void this.profileState.removeAllergen(name);
  }
}
