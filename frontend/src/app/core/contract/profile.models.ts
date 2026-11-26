/** Profil mémorisé côté serveur (contrat `Profile`) : allergènes sous forme normalisée. */
export interface Profile {
  readonly allergens: readonly string[];
}
