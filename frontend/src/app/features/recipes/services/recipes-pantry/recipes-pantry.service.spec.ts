import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { RecipesPantryService, RECIPES_PANTRY_PATH } from './recipes-pantry.service';

const URL = `http://localhost:8080${RECIPES_PANTRY_PATH}`;

describe('RecipesPantryService', () => {
  let http: HttpTestingController;

  function create(): RecipesPantryService {
    return TestBed.runInInjectionContext(() => new RecipesPantryService());
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  it('should read the pantry from GET /api/pantry as soon as it is created', () => {
    const service = create();

    const request = http.expectOne(URL);
    expect(request.request.method).toBe('GET');
    expect(service.status()).toBe('loading');
  });

  it('should expose the pantry data on success', () => {
    const service = create();

    http.expectOne(URL).flush({ ingredients: [{ name: 'Œufs' }] });

    expect(service.status()).toBe('success');
    expect(service.data()?.ingredients.length).toBe(1);
  });

  it('should expose an empty pantry', () => {
    const service = create();

    http.expectOne(URL).flush({ ingredients: [] });

    expect(service.status()).toBe('success');
    expect(service.data()?.ingredients.length).toBe(0);
  });

  it('should classify a failure through toApiError', () => {
    const service = create();

    http.expectOne(URL).flush({ code: 'X', message: 'x' }, { status: 500, statusText: 'x' });

    expect(service.status()).toBe('error');
    expect(service.error()).not.toBeNull();
  });

  it('should read the pantry again on retry()', () => {
    const service = create();
    http.expectOne(URL).flush('boom', { status: 500, statusText: 'x' });

    service.retry();

    http.expectOne(URL).flush({ ingredients: [] });
    expect(service.status()).toBe('success');
  });
});
