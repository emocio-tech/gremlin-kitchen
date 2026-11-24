import { Routes } from '@angular/router';

export const routes: Routes = [
  {
    path: 'pantry',
    loadComponent: () =>
      import('./features/pantry/pantry.component').then((module) => module.PantryComponent),
  },
  {
    path: 'health',
    loadComponent: () =>
      import('./features/home/home.component').then((module) => module.HomeComponent),
  },
  { path: '', redirectTo: 'pantry', pathMatch: 'full' },
];
