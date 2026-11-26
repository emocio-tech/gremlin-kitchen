import { Route } from '@angular/router';
import { HomeComponent } from './features/home/pages/home/home.component';
import { NotFoundComponent } from './features/not-found/pages/not-found/not-found.component';
import { PantryComponent } from './features/pantry/pages/pantry/pantry.component';
import { ProfileComponent } from './features/profile/pages/profile/profile.component';
import { RECIPES_ROUTES } from './features/recipes/recipes.routes';
import { ShellComponent } from './core/layout/shell/shell.component';
import { routes } from './app.routes';

const shellRoute: Route = routes.find((candidate) => candidate.path === '') as Route;
const shellChildren: Route[] = shellRoute?.children ?? [];

function findChild(path: string): Route {
  const route = shellChildren.find((candidate) => candidate.path === path);
  if (!route) {
    throw new Error(`Route "${path}" not found`);
  }
  return route;
}

async function expectLazyComponent(route: Route, expected: unknown): Promise<void> {
  expect(route.component).toBeUndefined();
  expect(route.loadComponent).toBeDefined();
  expect(await (route.loadComponent as () => Promise<unknown>)()).toBe(expected);
}

describe('app routes', () => {
  it('should render every destination inside the ShellComponent', () => {
    expect(shellRoute.component).toBe(ShellComponent);
    expect(shellChildren.length).toBeGreaterThan(0);
  });

  it('should redirect the root path to /pantry', () => {
    const route = findChild('');

    expect(route.redirectTo).toBe('pantry');
    expect(route.pathMatch).toBe('full');
  });

  it('should lazy load PantryComponent on /pantry', async () => {
    await expectLazyComponent(findChild('pantry'), PantryComponent);
  });

  it('should lazy load HomeComponent on /health', async () => {
    await expectLazyComponent(findChild('health'), HomeComponent);
  });

  it('should lazy load ProfileComponent on /profile', async () => {
    await expectLazyComponent(findChild('profile'), ProfileComponent);
  });

  it('should lazy load the recipes feature routes on /recipes', async () => {
    const route = findChild('recipes');

    expect(route.component).toBeUndefined();
    expect(route.loadComponent).toBeUndefined();
    expect(route.loadChildren).toBeDefined();
    const children = (await (route.loadChildren as () => Promise<Route[]>)()) as Route[];
    expect(children).toBe(RECIPES_ROUTES);
  });

  it('should lazy load NotFoundComponent on unknown addresses', async () => {
    await expectLazyComponent(findChild('**'), NotFoundComponent);
  });

  it('should not eagerly import any feature page in the root routes', () => {
    const lazyOrRedirect = shellChildren.every(
      (route) =>
        route.component === undefined &&
        (route.loadComponent || route.loadChildren || route.redirectTo),
    );

    expect(lazyOrRedirect).toBe(true);
  });
});
