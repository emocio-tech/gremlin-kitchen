/** Limites du contrat (`Profile`) ; le serveur reste la référence. */
export const MAX_ALLERGENS = 20;
export const MAX_ALLERGEN_LENGTH = 50;

/** Message d'erreur pour un nouvel allergène, ou `null` s'il est acceptable localement. */
export function validateNewAllergen(name: string, currentCount: number): string | null {
  const trimmed = name.trim();
  if (trimmed.length === 0) {
    return "Saisissez le nom d'un allergène.";
  }
  if ([...trimmed].length > MAX_ALLERGEN_LENGTH) {
    return `Un allergène ne peut pas dépasser ${MAX_ALLERGEN_LENGTH} caractères.`;
  }
  if (currentCount >= MAX_ALLERGENS) {
    return `Vous ne pouvez pas déclarer plus de ${MAX_ALLERGENS} allergènes.`;
  }
  return null;
}
