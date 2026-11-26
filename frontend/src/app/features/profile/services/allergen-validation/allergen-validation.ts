/** Limites du contrat (`Profile`) ; le serveur reste la référence. */
export const MAX_ALLERGENS = 20;
export const MAX_ALLERGEN_LENGTH = 50;

/** Same simplification as the server: lower case, accents removed, œ as oe, then [a-z0-9] only. */
function hasLatinLetterOrDigit(name: string): boolean {
  const simplified = name
    .toLowerCase()
    .normalize('NFD')
    .replace(/œ/g, 'oe')
    .replace(/[^a-z0-9]/g, '');
  return simplified.length > 0;
}

/** Message d'erreur pour un nouvel allergène, ou `null` s'il est acceptable localement. */
export function validateNewAllergen(name: string, currentCount: number): string | null {
  const trimmed = name.trim();
  if (trimmed.length === 0) {
    return "Saisissez le nom d'un allergène.";
  }
  if ([...trimmed].length > MAX_ALLERGEN_LENGTH) {
    return `Un allergène ne peut pas dépasser ${MAX_ALLERGEN_LENGTH} caractères.`;
  }
  if (!hasLatinLetterOrDigit(trimmed)) {
    return "Le nom d'un allergène doit contenir des lettres de l'alphabet latin ou des chiffres.";
  }
  if (currentCount >= MAX_ALLERGENS) {
    return `Vous ne pouvez pas déclarer plus de ${MAX_ALLERGENS} allergènes.`;
  }
  return null;
}
