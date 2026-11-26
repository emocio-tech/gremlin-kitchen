import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { DESTINATIONS } from '../destinations';
import { ShellComponent } from './shell.component';

@Component({ template: '<p>page</p>' })
class DummyComponent {}

describe('ShellComponent', () => {
  let shouldFail: boolean;
  let element: HTMLElement;

  async function renderShell(): Promise<void> {
    const fixture = TestBed.createComponent(ShellComponent);
    element = fixture.nativeElement;
    fixture.autoDetectChanges();
    await fixture.whenStable();
  }

  const links = (): HTMLAnchorElement[] => Array.from(element.querySelectorAll('nav a'));

  beforeEach(async () => {
    shouldFail = true;
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'pantry', component: DummyComponent },
          { path: 'profile', component: DummyComponent },
          { path: 'recipes', component: DummyComponent },
          {
            path: 'broken',
            loadComponent: () =>
              shouldFail ? Promise.reject(new Error('chunk load failed')) : Promise.resolve(DummyComponent),
          },
        ]),
      ],
    });
    await renderShell();
  });

  it('shows the application name in the header', () => {
    expect(element.querySelector('header')?.textContent).toContain('Gremlin Kitchen');
  });

  it('renders one link per destination, in order, with the right href', () => {
    expect(links().map((link) => link.textContent?.trim())).toEqual(DESTINATIONS.map((d) => d.label));
    expect(links().map((link) => link.getAttribute('href'))).toEqual(DESTINATIONS.map((d) => `/${d.path}`));
    expect(element.querySelector('nav')?.getAttribute('aria-label')).toBe('Navigation principale');
  });

  it('marks only the current destination with aria-current', async () => {
    await TestBed.inject(Router).navigateByUrl('/profile');
    TestBed.tick();
    const current = links().filter((link) => link.getAttribute('aria-current') === 'page');
    expect(current.map((link) => link.getAttribute('href'))).toEqual(['/profile']);
  });

  it('navigates without reloading the page when a link is clicked', async () => {
    const router = TestBed.inject(Router);
    links()[2].click();
    await new Promise((resolve) => setTimeout(resolve));
    expect(router.url).toBe('/recipes');
  });

  it('shows the error block instead of the content, keeping header and nav, when loading fails', async () => {
    await expect(TestBed.inject(Router).navigateByUrl('/broken')).rejects.toThrow();
    TestBed.tick();
    expect(element.querySelector('app-error-message')).not.toBeNull();
    expect(element.querySelector('router-outlet')).toBeNull();
    expect(element.querySelector('header')).not.toBeNull();
    expect(links().length).toBe(DESTINATIONS.length);
  });

  it('retries the failed navigation and clears the error when "Réessayer" is clicked', async () => {
    const router = TestBed.inject(Router);
    await expect(router.navigateByUrl('/broken')).rejects.toThrow();
    TestBed.tick();
    shouldFail = false;
    const retryButton = Array.from(element.querySelectorAll('button')).find((b) =>
      b.textContent?.includes('Réessayer'),
    );
    retryButton?.click();
    await new Promise((resolve) => setTimeout(resolve, 10));
    TestBed.tick();
    expect(router.url).toBe('/broken');
    expect(element.querySelector('app-error-message')).toBeNull();
    expect(element.querySelector('router-outlet')).not.toBeNull();
  });
});
