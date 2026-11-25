import { TestBed } from '@angular/core/testing';
import { ProfileComponent } from './profile.component';

describe('ProfileComponent', () => {
  it('shows the title and a coming-soon message inside a main landmark', () => {
    const fixture = TestBed.createComponent(ProfileComponent);
    fixture.detectChanges();
    const root: HTMLElement = fixture.nativeElement;

    expect(root.querySelector('main h1')?.textContent?.trim()).toBe('Profil');
    expect(root.querySelector('main p')?.textContent).toContain('prochainement');
  });
});
