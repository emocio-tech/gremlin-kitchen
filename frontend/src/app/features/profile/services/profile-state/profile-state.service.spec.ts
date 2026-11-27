import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Subject, TimeoutError, of, throwError } from 'rxjs';
import { API_ERROR_MESSAGES } from '../../../../core/api/api-error-messages';
import { Profile } from '../../../../core/contract/profile.models';
import { ProfileApiService } from '../profile-api/profile-api.service';
import { PROFILE_ERROR_MESSAGES } from '../profile-error-messages/profile-error-messages';
import { ProfileStateService } from './profile-state.service';

describe('ProfileStateService', () => {
  let profile$: Subject<Profile>;
  let getProfile: ReturnType<typeof vi.fn>;
  let replaceProfile: ReturnType<typeof vi.fn>;

  function createService(): ProfileStateService {
    TestBed.configureTestingModule({
      providers: [
        ProfileStateService,
        { provide: ProfileApiService, useValue: { getProfile, replaceProfile } },
      ],
    });
    return TestBed.inject(ProfileStateService);
  }

  function loadedService(allergens: readonly string[]): ProfileStateService {
    const service = createService();
    profile$.next({ allergens });
    return service;
  }

  beforeEach(() => {
    profile$ = new Subject<Profile>();
    getProfile = vi.fn(() => profile$);
    replaceProfile = vi.fn();
  });

  it('should be loading until the profile arrives, then loaded with the server list', () => {
    const service = createService();
    expect(service.status()).toBe('loading');
    expect(service.allergens()).toEqual([]);

    profile$.next({ allergens: ['arachide', 'lactose'] });

    expect(service.status()).toBe('loaded');
    expect(service.allergens()).toEqual(['arachide', 'lactose']);
    expect(service.count()).toBe(2);
  });

  it('should move to error on failure, then loading and loaded on retry()', () => {
    getProfile.mockReturnValueOnce(throwError(() => new Error('network')));
    const service = createService();
    expect(service.status()).toBe('error');

    service.retry();
    expect(service.status()).toBe('loading');

    profile$.next({ allergens: [] });
    expect(service.status()).toBe('loaded');
  });

  it('should expose the unavailable-service message as loadError on a 503 SERVICE_UNAVAILABLE', () => {
    getProfile.mockReturnValueOnce(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 503,
            error: { code: 'SERVICE_UNAVAILABLE', message: 'x' },
          }),
      ),
    );
    const service = createService();

    expect(service.status()).toBe('error');
    expect(service.loadError()).toBe(API_ERROR_MESSAGES.SERVICE_UNAVAILABLE);
  });

  it('should expose the unreachable-service message as loadError when the server cannot be reached', () => {
    getProfile.mockReturnValueOnce(throwError(() => new HttpErrorResponse({ status: 0 })));
    const service = createService();

    expect(service.loadError()).toBe(API_ERROR_MESSAGES.UNREACHABLE);
  });

  it('should expose the timeout message as loadError when the request times out', () => {
    getProfile.mockReturnValueOnce(throwError(() => new TimeoutError()));
    const service = createService();

    expect(service.loadError()).toBe(API_ERROR_MESSAGES.TIMEOUT);
  });

  it('should keep the generic load message for an unclassified loading failure', () => {
    getProfile.mockReturnValueOnce(throwError(() => new Error('network')));
    const service = createService();

    expect(service.loadError()).toBe(API_ERROR_MESSAGES.UNEXPECTED);
  });

  it('should replace the list with the server answer after adding (normalised form)', async () => {
    replaceProfile.mockReturnValue(of({ allergens: ['arachide', 'fruit a coque'] }));
    const service = loadedService(['arachide']);

    const done = await service.addAllergen('Fruit à coque');

    expect(done).toBe(true);
    expect(replaceProfile).toHaveBeenCalledWith(['arachide', 'Fruit à coque']);
    expect(service.allergens()).toEqual(['arachide', 'fruit a coque']);
    expect(service.saveStatus()).toBe('idle');
    expect(service.saveError()).toBeNull();
  });

  it('should send the list without the removed allergen and keep the server answer', async () => {
    replaceProfile.mockReturnValue(of({ allergens: ['lactose'] }));
    const service = loadedService(['arachide', 'lactose']);

    const done = await service.removeAllergen('arachide');

    expect(done).toBe(true);
    expect(replaceProfile).toHaveBeenCalledWith(['lactose']);
    expect(service.allergens()).toEqual(['lactose']);
  });

  it('should be saving while the PUT is in flight', async () => {
    const put$ = new Subject<Profile>();
    replaceProfile.mockReturnValue(put$);
    const service = loadedService([]);

    const pending = service.addAllergen('kiwi');
    expect(service.saveStatus()).toBe('saving');

    put$.next({ allergens: ['kiwi'] });
    put$.complete();
    await pending;
    expect(service.saveStatus()).toBe('idle');
  });

  it('should ignore a write while another one is saving', async () => {
    const put$ = new Subject<Profile>();
    replaceProfile.mockReturnValue(put$);
    const service = loadedService([]);

    const first = service.addAllergen('kiwi');
    const second = await service.addAllergen('mangue');

    expect(second).toBe(false);
    expect(replaceProfile).toHaveBeenCalledTimes(1);
    put$.next({ allergens: ['kiwi'] });
    put$.complete();
    await first;
  });

  it('should keep the displayed profile unchanged and expose a readable message on a 400', async () => {
    replaceProfile.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 400,
            error: { code: 'INVALID_REQUEST', message: 'x' },
          }),
      ),
    );
    const service = loadedService(['arachide']);

    const done = await service.addAllergen('kiwi');

    expect(done).toBe(false);
    expect(service.allergens()).toEqual(['arachide']);
    expect(service.saveStatus()).toBe('error');
    expect(service.saveError()).toBe(PROFILE_ERROR_MESSAGES.INVALID_REQUEST);
  });

  it('should expose a generic message on a timeout and keep the profile', async () => {
    replaceProfile.mockReturnValue(throwError(() => new TimeoutError()));
    const service = loadedService(['arachide']);

    await service.removeAllergen('arachide');

    expect(service.allergens()).toEqual(['arachide']);
    expect(service.saveError()?.length).toBeGreaterThan(0);
  });

  it('should clear the write error on clearSaveError()', async () => {
    replaceProfile.mockReturnValue(throwError(() => new Error('boom')));
    const service = loadedService([]);
    await service.addAllergen('kiwi');

    service.clearSaveError();

    expect(service.saveStatus()).toBe('idle');
    expect(service.saveError()).toBeNull();
  });

  it('should expose read-only signals', () => {
    const service = createService();

    for (const state of [
      service.status,
      service.allergens,
      service.saveStatus,
      service.saveError,
    ]) {
      expect((state as unknown as { set?: unknown }).set).toBeUndefined();
    }
  });
});
