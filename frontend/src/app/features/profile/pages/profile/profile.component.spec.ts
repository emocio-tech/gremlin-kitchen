import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import {
  ProfileStateService,
  ProfileStatus,
  SaveStatus,
} from '../../services/profile-state/profile-state.service';
import { ProfileComponent } from './profile.component';

class FakeProfileStateService {
  readonly status = signal<ProfileStatus>('loading');
  readonly allergens = signal<readonly string[]>([]);
  readonly loadError = signal('Impossible de charger votre profil.');
  readonly saveStatus = signal<SaveStatus>('idle');
  readonly saveError = signal<string | null>(null);
  readonly retry = vi.fn();
  readonly clearSaveError = vi.fn();
  readonly addAllergen = vi.fn<(name: string) => Promise<boolean>>(() => Promise.resolve(true));
  readonly removeAllergen = vi.fn<(name: string) => Promise<boolean>>(() => Promise.resolve(true));
}

describe('ProfileComponent', () => {
  let fakeState: FakeProfileStateService;
  let fixture: ComponentFixture<ProfileComponent>;

  async function render(): Promise<HTMLElement> {
    fakeState = new FakeProfileStateService();
    TestBed.overrideComponent(ProfileComponent, {
      set: { providers: [{ provide: ProfileStateService, useValue: fakeState }] },
    });
    fixture = TestBed.createComponent(ProfileComponent);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  async function load(allergens: readonly string[]): Promise<void> {
    fakeState.status.set('loaded');
    fakeState.allergens.set(allergens);
    await fixture.whenStable();
  }

  it('should show the title inside a main landmark', async () => {
    const root = await render();

    expect(root.querySelector('main h1')?.textContent?.trim()).toBe('Profil');
  });

  it('should show a loading indicator while the profile loads', async () => {
    const root = await render();

    expect(root.querySelector('app-loading-indicator')).not.toBeNull();
    expect(root.querySelector('app-allergen-editor')).toBeNull();
  });

  it('should show a readable error with a retry button when loading fails', async () => {
    const root = await render();
    fakeState.status.set('error');
    await fixture.whenStable();

    expect(root.querySelector('app-error-message')?.textContent).toContain('profil');
    root.querySelector<HTMLButtonElement>('app-error-message button')!.click();
    expect(fakeState.retry).toHaveBeenCalledTimes(1);
  });

  it('should show the load error message provided by the state', async () => {
    const root = await render();
    fakeState.loadError.set('Le service est indisponible pour le moment.');
    fakeState.status.set('error');
    await fixture.whenStable();

    expect(root.querySelector('app-error-message')?.textContent).toContain('indisponible');
  });

  it('should list the allergens exactly as returned by the server', async () => {
    const root = await render();
    await load(['fruit a coque', 'lactose']);

    const names = Array.from(root.querySelectorAll('.allergen-name')).map((n) =>
      n.textContent?.trim(),
    );
    expect(names).toEqual(['fruit a coque', 'lactose']);
  });

  it('should tell that names are saved in a simplified form', async () => {
    const root = await render();
    await load([]);

    expect(root.textContent).toContain('forme simplifiée');
  });

  it('should forward an add from the editor to the state', async () => {
    const root = await render();
    await load([]);

    const input = root.querySelector('input') as HTMLInputElement;
    input.value = 'kiwi';
    input.dispatchEvent(new Event('input', { bubbles: true }));
    root.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
    await fixture.whenStable();

    expect(fakeState.addAllergen).toHaveBeenCalledWith('kiwi');
  });

  it('should forward a removal from the editor to the state', async () => {
    const root = await render();
    await load(['arachide']);

    root.querySelector<HTMLButtonElement>('li button')!.click();

    expect(fakeState.removeAllergen).toHaveBeenCalledWith('arachide');
  });

  it('should keep showing the unchanged profile and a readable message after a refusal', async () => {
    const root = await render();
    await load(['arachide']);

    fakeState.saveStatus.set('error');
    fakeState.saveError.set('Les allergènes saisis ne sont pas valides.');
    await fixture.whenStable();

    expect(root.querySelector('.form-error')?.textContent).toContain('ne sont pas valides');
    expect(
      Array.from(root.querySelectorAll('.allergen-name')).map((n) => n.textContent?.trim()),
    ).toEqual(['arachide']);
  });
});
