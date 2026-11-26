/** A main navigation entry: French label shown to the user, URL path used by the router. */
export interface Destination {
  readonly label: string;
  readonly path: string;
}

/** Single source of truth for the main navigation (the health screen is deliberately absent). */
export const DESTINATIONS: readonly Destination[] = [
  { label: 'Garde-manger', path: 'pantry' },
  { label: 'Profil', path: 'profile' },
  { label: 'Recettes', path: 'recipes' },
];
