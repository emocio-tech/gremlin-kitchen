import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { NavigationErrorService } from './navigation-error.service';

@Component({ template: '' })
class DummyComponent {}

describe('NavigationErrorService', () => {
  let router: Router;
  let service: NavigationErrorService;
  let loadAttempts: number;
  let shouldFail: boolean;

  beforeEach(() => {
    loadAttempts = 0;
    shouldFail = true;
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'ok', component: DummyComponent },
          {
            path: 'broken',
            loadComponent: () => {
              loadAttempts++;
              return shouldFail
                ? Promise.reject(new Error('chunk load failed'))
                : Promise.resolve(DummyComponent);
            },
          },
        ]),
      ],
    });
    router = TestBed.inject(Router);
    service = TestBed.inject(NavigationErrorService);
  });

  it('starts without a failed url', () => {
    expect(service.failedUrl()).toBeNull();
  });

  it('records the url when a navigation fails', async () => {
    await expect(router.navigateByUrl('/broken')).rejects.toThrow();

    expect(service.failedUrl()).toBe('/broken');
  });

  it('records and clears the url through report and clear', () => {
    service.report('/somewhere');
    expect(service.failedUrl()).toBe('/somewhere');

    service.clear();
    expect(service.failedUrl()).toBeNull();
  });

  it('clears the url at the next navigation start', async () => {
    await expect(router.navigateByUrl('/broken')).rejects.toThrow();

    await router.navigateByUrl('/ok');

    expect(service.failedUrl()).toBeNull();
  });

  it('retry clears the error and navigates again to the failed url', async () => {
    await expect(router.navigateByUrl('/broken')).rejects.toThrow();
    shouldFail = false;

    await service.retry();

    expect(loadAttempts).toBe(2);
    expect(router.url).toBe('/broken');
    expect(service.failedUrl()).toBeNull();
  });

  it('retry records the error again when the load still fails', async () => {
    await expect(router.navigateByUrl('/broken')).rejects.toThrow();

    await service.retry();

    expect(service.failedUrl()).toBe('/broken');
  });

  it('retry does nothing without a failed url', async () => {
    const navigateSpy = vi.spyOn(router, 'navigateByUrl');

    await service.retry();

    expect(navigateSpy).not.toHaveBeenCalled();
  });
});
