import { Injectable, Signal, computed, inject, linkedSignal, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { createApiCall } from '../../../../core/api/api-call';
import { toApiError } from '../../../../core/api/api-error';
import { messageFor } from '../../../../core/api/api-error-messages';
import { ProfileApiService } from '../profile-api/profile-api.service';
import { PROFILE_ERROR_MESSAGES } from '../profile-error-messages/profile-error-messages';

export type ProfileStatus = 'loading' | 'loaded' | 'error';
export type SaveStatus = 'idle' | 'saving' | 'error';

/**
 * Holds the profile state; loads it at creation and again on retry().
 * The list shown is always the one returned by the server (normalised form); a refused
 * write leaves it unchanged. Provided by the page, not root.
 */
@Injectable()
export class ProfileStateService {
  private readonly profileApi = inject(ProfileApiService);

  private readonly profileCall = createApiCall(() => this.profileApi.getProfile());

  private readonly writableSaveStatus = signal<SaveStatus>('idle');
  private readonly writableSaveError = signal<string | null>(null);

  readonly status: Signal<ProfileStatus> = computed<ProfileStatus>(() => {
    switch (this.profileCall.status()) {
      case 'success':
        return 'loaded';
      case 'error':
        return 'error';
      default:
        return 'loading';
    }
  });

  /** Message for a failed load: a distinct one when the service is unavailable. */
  readonly loadError: Signal<string> = computed(() => {
    const error = this.profileCall.error();
    return error?.kind === 'CONTRACT' && error.code === 'SERVICE_UNAVAILABLE'
      ? messageFor(error)
      : 'Impossible de charger votre profil.';
  });

  /** Follows the loaded profile; a successful write then replaces it with the server answer. */
  private readonly localAllergens = linkedSignal<readonly string[]>(
    () => this.profileCall.data()?.allergens ?? [],
  );
  readonly allergens: Signal<readonly string[]> = this.localAllergens.asReadonly();
  readonly count = computed(() => this.allergens().length);

  readonly saveStatus: Signal<SaveStatus> = this.writableSaveStatus.asReadonly();
  readonly saveError: Signal<string | null> = this.writableSaveError.asReadonly();

  constructor() {
    this.profileCall.run();
  }

  retry(): void {
    this.profileCall.retry();
  }

  addAllergen(name: string): Promise<boolean> {
    return this.replace([...this.allergens(), name]);
  }

  removeAllergen(name: string): Promise<boolean> {
    return this.replace(this.allergens().filter((allergen) => allergen !== name));
  }

  clearSaveError(): void {
    this.writableSaveStatus.set('idle');
    this.writableSaveError.set(null);
  }

  /** Runs one write; never rejects. Ignored (false) while another write is saving. */
  private async replace(allergens: readonly string[]): Promise<boolean> {
    if (this.writableSaveStatus() === 'saving') {
      return false;
    }
    this.writableSaveStatus.set('saving');
    this.writableSaveError.set(null);
    try {
      const stored = await firstValueFrom(this.profileApi.replaceProfile(allergens));
      this.localAllergens.set(stored.allergens);
      this.writableSaveStatus.set('idle');
      return true;
    } catch (failure) {
      this.writableSaveError.set(messageFor(toApiError(failure), PROFILE_ERROR_MESSAGES));
      this.writableSaveStatus.set('error');
      return false;
    }
  }
}
