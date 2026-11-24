import { Route } from '@angular/router';
import { HomeComponent } from './features/home/pages/home/home.component';
import { PantryComponent } from './features/pantry/pages/pantry/pantry.component';
import { routes } from './app.routes';

function findRoute(path: string): Route {
  const route = routes.find((candidate) => candidate.path === path);
  if (!route) {
    throw new Error(`Route "${path}" not found`);
  }
  return route;
}

describe('app routes', () => {
  it('should redirect the root path to /pantry', () => {
    const route = findRoute('');

    expect(route.redirectTo).toBe('pantry');
    expect(route.pathMatch).toBe('full');
  });

  it('should lazy load PantryComponent on /pantry', async () => {
    const route = findRoute('pantry');

    expect(route.component).toBeUndefined();
    expect(route.loadComponent).toBeDefined();
    expect(await (route.loadComponent as () => Promise<unknown>)()).toBe(PantryComponent);
  });

  it('should lazy load HomeComponent on /health', async () => {
    const route = findRoute('health');

    expect(route.component).toBeUndefined();
    expect(route.loadComponent).toBeDefined();
    expect(await (route.loadComponent as () => Promise<unknown>)()).toBe(HomeComponent);
  });
});
