import { TestBed } from '@angular/core/testing';
import { ErrorMessageComponent } from './error-message.component';

describe('ErrorMessageComponent', () => {
  async function render(message: string) {
    const fixture = TestBed.createComponent(ErrorMessageComponent);
    fixture.componentRef.setInput('message', message);
    await fixture.whenStable();
    return fixture;
  }

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ErrorMessageComponent],
    }).compileComponents();
  });

  it('renders the message inside a role="alert" container', async () => {
    const fixture = await render('Impossible de charger votre garde-manger.');
    const alert = (fixture.nativeElement as HTMLElement).querySelector('[role="alert"]');

    expect(alert).not.toBeNull();
    expect(alert?.querySelector('p')?.textContent?.trim()).toBe(
      'Impossible de charger votre garde-manger.',
    );
  });

  it('renders a "Réessayer" button of type button', async () => {
    const fixture = await render('Erreur');
    const button = (fixture.nativeElement as HTMLElement).querySelector('button');

    expect(button?.textContent?.trim()).toBe('Réessayer');
    expect(button?.getAttribute('type')).toBe('button');
  });

  it('emits retry when the button is clicked', async () => {
    const fixture = await render('Erreur');
    const retried = vi.fn();
    fixture.componentInstance.retry.subscribe(retried);

    (fixture.nativeElement as HTMLElement).querySelector('button')?.click();

    expect(retried).toHaveBeenCalledTimes(1);
  });
});
