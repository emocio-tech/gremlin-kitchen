import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { NotFoundComponent } from './not-found.component';

describe('NotFoundComponent', () => {
  it('shows the title, an explanation and a link back to the pantry', () => {
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
    const fixture = TestBed.createComponent(NotFoundComponent);
    fixture.detectChanges();
    const root: HTMLElement = fixture.nativeElement;

    expect(root.querySelector('main h1')?.textContent?.trim()).toBe('Page introuvable');
    expect(root.querySelector('main p')?.textContent?.trim()).not.toBe('');
    const link = root.querySelector('main a');
    expect(link?.getAttribute('href')).toBe('/pantry');
    expect(link?.textContent?.trim()).toBe('Retour au garde-manger');
  });
});
