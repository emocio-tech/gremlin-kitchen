import { Routes } from '@angular/router';

export const routes: Routes = [
  {
    path: 'pantry',
    loadComponent: () =>
      import('./features/pantry/pages/pantry/pantry.component').then((module) => module.PantryComponent),
  },
  {
    path: 'health',
    loadComponent: () =>
      import('./features/home/pages/home/home.component').then((module) => module.HomeComponent),
  },
  { path: '', redirectTo: 'pantry', pathMatch: 'full' },
];
