# Modèle de données du contrat

Noms de champs en anglais (camelCase). Valeurs de limites : voir [research.md](research.md) §9. Schémas normatifs : [contracts/openapi.yaml](contracts/openapi.yaml).

## Entités

### PantryIngredient (ingrédient du garde-manger)

Dans `openapi.yaml`, PantryIngredient et RecipeIngredient partagent un seul schéma `Ingredient`, car leurs champs et règles sont identiques.

| Champ | Type | Obligatoire | Règle |
|---|---|---|---|
| `name` | string | oui | 1 caractère minimum, accents acceptés tels quels |
| `quantity` | number | oui | strictement > 0 |
| `unit` | string | oui | l'une de `g`, `kg`, `ml`, `l`, `tsp`, `tbsp`, `unit` |

### Pantry (réponse de `GET /api/pantry`)

| Champ | Type | Obligatoire | Règle |
|---|---|---|---|
| `ingredients` | PantryIngredient[] | oui | peut être vide (pas une erreur) |

### GenerateRecipesRequest (corps de `POST /api/recipes/generate`)

Objet vide `{}` au MVP1 : aucune préférence, aucune demande libre, le garde-manger étant celui du serveur. Les ajouts futurs seront des champs facultatifs.

### RecipeIngredient (ingrédient de recette)

Mêmes champs et règles que PantryIngredient.

### Recipe

| Champ | Type | Obligatoire | Règle |
|---|---|---|---|
| `title` | string | oui | 1 à 120 caractères |
| `servings` | integer | oui | 1 à 20 |
| `prepTimeMinutes` | integer | oui | ≥ 0 |
| `cookTimeMinutes` | integer | oui | ≥ 0 |
| `ingredients` | RecipeIngredient[] | oui | au moins 1 élément |
| `steps` | string[] | oui | au moins 1 élément, ordre significatif, chaque étape non vide |

### GenerateRecipesResponse

| Champ | Type | Obligatoire | Règle |
|---|---|---|---|
| `recipes` | Recipe[] | oui | de 1 à 3 éléments |

### ApiError

| Champ | Type | Obligatoire | Règle |
|---|---|---|---|
| `code` | string | oui | `GENERATION_IMPOSSIBLE`, `MODEL_RESPONSE_INVALID` ou `SERVICE_UNAVAILABLE` |
| `message` | string | oui | message compréhensible par l'utilisateur, sans détail technique |

| Code | HTTP | Déclencheur | Comportement de l'interface |
|---|---|---|---|
| `GENERATION_IMPOSSIBLE` | 422 | garde-manger vide, ou aucune recette cohérente après validation | message explicatif, possibilité de réessayer |
| `MODEL_RESPONSE_INVALID` | 502 | aucune réponse valide du générateur après le nombre maximal de tentatives | message d'échec temporaire, possibilité de réessayer |
| `SERVICE_UNAVAILABLE` | 503 | générateur inaccessible ou délai dépassé | message de service indisponible, possibilité de réessayer |

### ContractVersion

Numéro `MAJOR.MINOR.PATCH` (`info.version` d'OpenAPI, 1.0.0 au gel) et historique dans `contract/CHANGELOG.md` : version, date, motif, nature (compatible / non compatible), parties impactées.

## Jeu d'exemples (`contract/examples/`)

| Fichier | Schéma | Verdict | Règle violée |
|---|---|---|---|
| `valid/pantry-valid.json` | Pantry | valide | n/a |
| `valid/pantry-empty.json` | Pantry | valide | n/a (liste vide) |
| `valid/generate-request-valid.json` | GenerateRecipesRequest | valide | n/a |
| `valid/generate-response-multiple-recipes.json` | GenerateRecipesResponse | valide | n/a (3 recettes, un champ inconnu) |
| `valid/error-*.json` (3 fichiers) | ApiError | valide | n/a |
| `invalid/recipe-missing-required-field.json` | GenerateRecipesResponse | invalide | `title` obligatoire |
| `invalid/recipe-wrong-type.json` | GenerateRecipesResponse | invalide | `servings` doit être un entier |
| `invalid/ingredient-quantity-negative.json` | GenerateRecipesResponse | invalide | `quantity` > 0 |
| `invalid/ingredient-quantity-zero.json` | GenerateRecipesResponse | invalide | `quantity` > 0 |
| `invalid/recipe-empty-steps.json` | GenerateRecipesResponse | invalide | `steps` au moins 1 élément |
| `invalid/not-json.txt` | GenerateRecipesResponse | invalide | corps non JSON |
| `invalid/ingredient-unknown-unit.json` | GenerateRecipesResponse | invalide | `unit` hors énumération |
| `invalid/error-unknown-code.json` | ApiError | invalide | `code` hors des trois valeurs |

Les trois erreurs du MVP1 apparaissent en exemples valides (`valid/error-*.json`) ; la couverture exigée par SC-003 (au moins 8 invalides) est respectée avec les 8 fichiers invalides ci-dessus.

`manifest.json` : liste d'objets `{ "file", "schema", "valid", "violatedRule" }` ; les tests des deux côtés le parcourent.

## Règles de la spec → vérification

| Exigence | Vérifiée par |
|---|---|
| FR-002, FR-004, FR-005, FR-006 | schémas `openapi.yaml` + exemples valides acceptés |
| FR-007, FR-008, SC-006 | schéma ApiError + 3 exemples d'erreur valides + exemple invalide à code inconnu |
| FR-009, FR-010, SC-002, SC-003 | manifeste parcouru par le test de conformité de chaque côté |
| FR-011 | un seul dossier `contract/examples/`, lu en place |
| FR-012 | test de conformité qui valide chaque exemple contre le schéma |
| FR-013, FR-014, SC-004 | `contract/CHANGELOG.md` + relecture de l'historique git (revue) |
| FR-015 | section « cas limites » de `contract/README.md` + exemples `pantry-empty` et champ inconnu |
| FR-016 | absence de champs hors périmètre dans les schémas + règle d'évolution du CHANGELOG |
| FR-001, SC-001, SC-005 | relecture par les trois développeurs (revue, pas test automatisé) |
