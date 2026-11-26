# Phase 1 — Data model : garde-manger modifiable avec autocomplétion

Le contrat des échanges (schémas, limites, codes) est celui de la spec 006 (voir
`specs/006-mvp2-contract-1-1/data-model.md`) ; ce document décrit la traduction côté back et
front, sans le redéfinir.

## Ingrédient du garde-manger (back : `model/PantryIngredient`, table `pantry_ingredient`)

| Champ | Type | Règles |
|-------|------|--------|
| `id` | `Long` (IDENTITY) | généré par le serveur, exposé en chaîne dans l'API ; stable pour modifier/supprimer |
| `name` | `String` (≤ 100) | non vide après trim ; unique **exactement** en base ; unique **par clé normalisée** en service (FR-005) |
| `quantity` | `BigDecimal` (10,3) | strictement positive (contrainte `@Check` existante + validation service) |
| `unit` | `Unit` (enum `G, KG, ML, L, TSP, TBSP, UNIT`) | sérialisée en minuscules (`@JsonValue`) |

Changements : ajout de `getId()` et de `update(name, quantity, unit)` ; pas de setters, pas de
changement de schéma (`ddl-auto=update`).

### Clé de comparaison des noms

`key(name) = lowercase(replace(stripDiacritics(NFD(trim(name))), "œ" → "oe"))`. Deux noms sont des
doublons si leurs clés sont égales. Exemples : `Œufs`, `Oeufs`, ` oeufs ` → `oeufs` ;
`Crème fraîche` → `creme fraiche`.

### Transitions d'état

```text
(absent) --POST valide, clé libre--> (présent)
(présent) --PUT valide, clé libre ou même ingrédient--> (présent, valeurs mises à jour)
(présent) --DELETE--> (absent)
(tout) --redémarrage du back--> jeu de départ exact (FR-018)
```

Erreurs : corps invalide → 400 `INVALID_REQUEST` ; clé déjà portée par un autre ingrédient → 409
`INGREDIENT_ALREADY_EXISTS` ; `id` inconnu ou non numérique (PUT/DELETE) → 404
`INGREDIENT_NOT_FOUND`. Un PUT qui conserve le même nom (clé identique pour le même `id`) n'est pas
un doublon.

## DTO (package `dto/`)

- `IngredientRequest(String name, BigDecimal quantity, Unit unit)` : corps de POST et PUT (les
  schémas `IngredientCreateRequest` et `IngredientUpdateRequest` du contrat sont identiques).
  Champs inconnus ignorés.
- `IngredientResponse(String id, String name, BigDecimal quantity, Unit unit)` : ajoute `id`.
- `IngredientSuggestionsResponse(List<String> suggestions)` : au plus 10 éléments.
- `ApiErrorResponse(code, message)` : existant, réutilisé.

## Suggestion d'ingrédient (ressource `ingredient-suggestions.txt`)

Une ligne = un nom (UTF-8, sans lignes vides ni doublons à clé égale), 150 à 500 noms, écrits par
l'équipe. Validations testées au chargement : fichier non vide, aucune ligne vide, aucune clé
dupliquée, aucun nom > 100 points de code. Indépendante de la table des ingrédients (FR-012).

## Front (`features/pantry/models/pantry/pantry.model.ts`)

- `PantryIngredient` gagne `id: string`.
- `IngredientDraft { name: string; quantity: number | null; unit: Unit | null }` : saisie du
  formulaire (peut être invalide).
- `IngredientFormErrors { name?: string; quantity?: string; unit?: string }` : messages par champ.
- `SaveStatus = 'idle' | 'saving' | 'error'` ; `PantryStatus` existant conservé pour le chargement.
- `ApiErrorCode` (`core/contract/recipe.models.ts`) : + `INVALID_REQUEST`, `INGREDIENT_NOT_FOUND`,
  `INGREDIENT_ALREADY_EXISTS` ; `toApiError` (`core/api/api-error.ts`) les reconnaît pour les
  statuts 400, 404 et 409.
- `Unit` vit désormais dans `core/contract/recipe.models.ts` (déplacé par la 010) ; le modèle du
  garde-manger l'importe de là.
- `id` : facultatif dans le contrat 1.1.0, mais toujours renvoyé par le serveur ; le type front
  `PantryIngredient` le déclare obligatoire (les écrans d'édition en dépendent).

## Règles de validation (front, FR-004/FR-009)

| Champ | Règle | Message (exemple) |
|-------|-------|-------------------|
| nom | non vide après trim ; ≤ 100 caractères | « Indiquez le nom de l'ingrédient. » |
| quantité | nombre ; > 0 | « La quantité doit être un nombre supérieur à zéro. » |
| unité | appartient à `Unit` | « Choisissez une unité. » |
