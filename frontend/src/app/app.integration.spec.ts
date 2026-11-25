import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from './app.routes';
import { HEALTH_CHECK_PATH } from './core/health/health-api.service';
import { PANTRY_PATH } from './features/pantry/services/pantry-api/pantry-api.service';

const BASE = 'http://localhost:8080';

describe('app integration: destinations inside the shell', () => {
  let harness: RouterTestingHarness;
  let http: HttpTestingController;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    harness = await RouterTestingHarness.create();
  });

  afterEach(() => http.verify());

  function text(): string {
    harness.detectChanges();
    return (harness.routeNativeElement as HTMLElement).textContent ?? '';
  }

  it('should open the pantry by default at the root, inside the shell', async () => {
    await harness.navigateByUrl('/');
    http.expectOne(`${BASE}${PANTRY_PATH}`).flush({
      ingredients: [{ name: 'Oeuf', quantity: 6, unit: 'unit' }],
    });

    expect(TestBed.inject(Router).url).toBe('/pantry');
    expect(text()).toContain('Gremlin Kitchen');
    expect(text()).toContain('Mon garde-manger');
    expect(text()).toContain('Oeuf');
  });

  it('should show the empty pantry state inside the shell', async () => {
    await harness.navigateByUrl('/pantry');
    http.expectOne(`${BASE}${PANTRY_PATH}`).flush({ ingredients: [] });

    expect(text()).toContain('Votre garde-manger est vide');
    expect(text()).toContain('Profil');
  });

  it('should show the pantry error state and reload on retry', async () => {
    await harness.navigateByUrl('/pantry');
    http
      .expectOne(`${BASE}${PANTRY_PATH}`)
      .flush('error', { status: 500, statusText: 'Server Error' });

    expect(text()).toContain('Impossible de charger votre garde-manger.');

    const retryButton = (harness.routeNativeElement as HTMLElement).querySelector(
      '[role="alert"] button',
    ) as HTMLButtonElement;
    retryButton.click();
    harness.detectChanges();
    http
      .expectOne(`${BASE}${PANTRY_PATH}`)
      .flush({ ingredients: [{ name: 'Sel', quantity: 1, unit: 'kg' }] });

    expect(text()).toContain('Sel');
    expect(text()).not.toContain('Impossible de charger votre garde-manger.');
  });

  it('should show the server health on /health inside the shell', async () => {
    await harness.navigateByUrl('/health');
    http.expectOne(`${BASE}${HEALTH_CHECK_PATH}`).flush({ status: 'UP' });

    expect(text()).toContain('Serveur disponible');
    expect(text()).toContain('Garde-manger');
  });

  it('should show the not found page inside the shell for an unknown address', async () => {
    await harness.navigateByUrl('/nimportequoi');

    expect(text()).toContain('Page introuvable');
    expect(text()).toContain('Gremlin Kitchen');
  });
});
