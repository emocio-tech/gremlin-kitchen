# Data Model: Écran de génération de recettes

Aucune donnée persistée. Les types du contrat sont reflétés en TypeScript dans `frontend/src/app/core/contract/recipe.models.ts` ; la source de vérité reste [contract/openapi.yaml](../../contract/openapi.yaml).

## Types du contrat (miroir)

| Type | Champs |
|---|---|
| `Unit` | `'g' \| 'kg' \| 'ml' \| 'l' \| 'tsp' \| 'tbsp' \| 'unit'` |
| `Ingredient` | `name: string`, `quantity: number`, `unit: Unit` |
| `Recipe` | `title: string`, `servings: number`, `prepTimeMinutes: number`, `cookTimeMinutes: number`, `ingredients: Ingredient[]`, `steps: string[]` |
| `GenerateRecipesResponse` | `recipes: Recipe[]` |
| `ApiErrorCode` | `'GENERATION_IMPOSSIBLE' \| 'MODEL_RESPONSE_INVALID' \| 'SERVICE_UNAVAILABLE'` |

## État de la génération (`RecipeGenerationState`)

Valeurs exposées en lecture seule par `RecipeGenerationStateService` :

| Signal | Type | Rôle |
|---|---|---|
| `status` | `'idle' \| 'loading' \| 'success' \| 'error'` | état courant (FR-008) |
| `recipes` | `Recipe[]` | dernière liste reçue ; conservée si une génération ultérieure échoue |
| `error` | `GenerationError \| null` | erreur courante, `null` hors `error` |
| `isLoading` (computed) | `boolean` | `status() === 'loading'` |

`GenerationError` = `ApiErrorCode | 'UNKNOWN'` (`UNKNOWN` = réponse non conforme ou erreur imprévue, message générique).

## Transitions

```text
idle ──generate()──▶ loading ──succès──▶ success   (recipes remplacées)
                        │
                        └──échec──▶ error           (recipes précédentes conservées)

success | error ──generate()──▶ loading   (error effacée au démarrage)
loading ──generate()──▶ loading           (ignoré : aucun second appel)
```

- Entrée en `loading` : `error` remis à `null`, `recipes` inchangées (jusqu'à la réussite).
- Réussite : `recipes` remplacées par la réponse, `status = 'success'`.
- Échec : `status = 'error'`, `error` renseignée, `recipes` conservées (cf. research §1).

## Règles de validation (forme uniquement)

Cf. research §5 : une réponse 200 est acceptée si `recipes` est un tableau non vide d'objets dont les champs requis ont le bon type de base. Un tableau vide → `GENERATION_IMPOSSIBLE`. Toute autre non-conformité → `UNKNOWN`.

## Statut du garde-manger (entrée du composant)

`PantryStatus = 'loading' | 'ready' | 'empty' | 'unavailable'`. Le bouton n'est actif que si `ready` et `status !== 'loading'`.
