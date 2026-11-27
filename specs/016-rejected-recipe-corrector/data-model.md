# Data Model: Correcteur de recettes rejetées

Aucune donnée persistée. Types en mémoire, dans `model/`.

## RejectedRecipe (nouveau)

| Champ | Type | Règle |
|---|---|---|
| `recipe` | `RawRecipe` | non nul ; la recette telle que reçue du générateur |
| `reason` | `RejectionReason` | non nul |
| `offendingValue` | `String` | ingrédient (stock) ou allergène (allergène) ; vide pour une raison de structure (aucun champ fautif connu) |

## RejectionReason (existant, étendu)

Valeurs actuelles : `INVALID_STRUCTURE`, `MISSING_INGREDIENT`, `INSUFFICIENT_QUANTITY`, `INCOMPATIBLE_UNIT`. Ajout : `ALLERGEN` (D4).

## RecipeValidationResult (existant, modifié)

Un résultat `REJECTED` conserve désormais la recette (aujourd'hui `recipe = null`) et la valeur fautive, afin de produire un `RejectedRecipe`.

## RawCorrectionResult (nouveau)

Type scellé calqué sur `RawGenerationResult` : `Success(List<RawRecipe> recipes)` ou `Failure(ProviderErrorCause cause, String technicalDetail)`. Le détail technique n'est que journalisé (FR-011).

## GenerationProperties (existant, étendu)

Ajout du modèle du correcteur : `correctorModel`, défaut `claude-haiku-4-5-20251001`, surchargeable (D8, research R3).
