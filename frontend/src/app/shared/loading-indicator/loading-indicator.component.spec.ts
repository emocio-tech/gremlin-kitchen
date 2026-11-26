import { TestBed } from '@angular/core/testing';
import { LoadingIndicatorComponent } from './loading-indicator.component';

describe('LoadingIndicatorComponent', () => {
  async function render(label: string): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(LoadingIndicatorComponent);
    fixture.componentRef.setInput('label', label);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [LoadingIndicatorComponent],
    }).compileComponents();
  });

  it('renders the given label', async () => {
    const element = await render('Chargement de votre garde-manger…');

    expect(element.textContent?.trim()).toBe('Chargement de votre garde-manger…');
  });

  it('exposes the label with role="status"', async () => {
    const element = await render('Chargement…');
    const status = element.querySelector('[role="status"]');

    expect(status).not.toBeNull();
    expect(status?.textContent?.trim()).toBe('Chargement…');
  });
});
