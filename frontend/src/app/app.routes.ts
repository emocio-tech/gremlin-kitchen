import { Routes } from '@angular/router';
import { ShellComponent } from './core/layout/shell/shell.component';

export const routes: Routes = [
  {
    path: '',
    component: ShellComponent,
    children: [
      {
        path: 'pantry',
        loadComponent: () =>
          import('./features/pantry/pages/pantry/pantry.component').then(
            (module) => module.PantryComponent,
          ),
      },
      {
        path: 'profile',
        loadComponent: () =>
          import('./features/profile/pages/profile/profile.component').then(
            (module) => module.ProfileComponent,
          ),
      },
      {
        path: 'recipes',
        loadChildren: () =>
          import('./features/recipes/recipes.routes').then((module) => module.RECIPES_ROUTES),
      },
      {
        path: 'health',
        loadComponent: () =>
          import('./features/home/pages/home/home.component').then(
            (module) => module.HomeComponent,
          ),
      },
      { path: '', redirectTo: 'pantry', pathMatch: 'full' },
      {
        path: '**',
        loadComponent: () =>
          import('./features/not-found/pages/not-found/not-found.component').then(
            (module) => module.NotFoundComponent,
          ),
      },
    ],
  },
];
