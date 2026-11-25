# Contrat d'échange Gremlin Kitchen (MVP1)

Contrat entre l'interface (Angular) et le serveur (Spring Boot). Il est la source de vérité unique des échanges au MVP1.

- Version courante : **1.0.0** (voir [CHANGELOG.md](CHANGELOG.md))
- Schémas normatifs : [openapi.yaml](openapi.yaml) (OpenAPI 3.1, schémas en JSON Schema 2020-12)
- Exemples : dossier [examples/](examples/) (valides dans `examples/valid/`, invalides dans `examples/invalid/`, listés dans `examples/manifest.json`)
- La vérification de santé (`/api/health`) est définie par la feature 001 et n'est pas redéfinie ici.

Convention : noms de champs en anglais (camelCase), corps en JSON UTF-8 (les accents sont acceptés tels quels). Un client ignore les champs inconnus des réponses.

## Les échanges

### 1. Lire le garde-manger : `GET /api/pantry`

- Pas de corps de requête.
- Réponse `200` : objet `Pantry`. Exemple : [pantry-valid.json](examples/valid/pantry-valid.json). Garde-manger vide : [pantry-empty.json](examples/valid/pantry-empty.json) (liste vide, ce n'est pas une erreur).

| Champ | Type | Obligatoire | Règle |
|---|---|---|---|
| `ingredients` | `Ingredient[]` | oui | peut être vide |

### 2. CRUD du garde-manger (jalon 48h)

Le garde-manger n'est plus seulement lu : il peut aussi être modifié. Chaque ingrédient du
garde-manger possède désormais un champ `id` facultatif (chaîne), renvoyé par le serveur et ignoré
par un client 1.0.0.

- `POST /api/pantry/ingredients` : ajoute un ingrédient. Corps : objet `IngredientCreateRequest`.
  Réponse `200` : l'`Ingredient` créé (avec son `id`). Exemple de requête :
  [ingredient-create-request-valid.json](examples/valid/ingredient-create-request-valid.json).
  Exemple d'ingrédient avec `id` : [ingredient-with-id.json](examples/valid/ingredient-with-id.json).
- `PUT /api/pantry/ingredients/{id}` : remplace un ingrédient existant (identifié par `id` dans
  l'URL). Corps : objet `IngredientUpdateRequest`. Réponse `200` : l'`Ingredient` mis à jour.
  Exemple de requête : [ingredient-update-request-valid.json](examples/valid/ingredient-update-request-valid.json).
- `DELETE /api/pantry/ingredients/{id}` : supprime un ingrédient existant. Réponse `204`, sans
  corps.

`IngredientCreateRequest` / `IngredientUpdateRequest` (même forme pour les deux) :

| Champ | Type | Obligatoire | Règle |
|---|---|---|---|
| `name` | string | oui | 1 à 100 caractères |
| `quantity` | number | oui | strictement supérieure à 0 |
| `unit` | string | oui | une valeur de l'énumération des unités |

**Règle d'unicité (FR-010)** : deux noms d'ingrédient sont considérés comme des doublons s'ils ne
diffèrent que par la casse, les accents, les espaces de bord, ou la ligature « œ » (par exemple
« œufs » = « Oeufs » = « oeufs »). Une création en doublon, ou une modification dont le nouveau nom
entre en conflit avec un autre ingrédient existant, est refusée.

Erreurs associées au CRUD du garde-manger (format `ApiError` commun, voir section 4) :

| Code | HTTP | Déclencheur | Exemple |
|---|---|---|---|
| `INVALID_REQUEST` | 400 | nom vide ou trop long, quantité nulle/négative, unité inconnue | [error-invalid-request.json](examples/valid/error-invalid-request.json) |
| `INGREDIENT_NOT_FOUND` | 404 | modification ou suppression d'un ingrédient inexistant | [error-ingredient-not-found.json](examples/valid/error-ingredient-not-found.json) |
| `INGREDIENT_ALREADY_EXISTS` | 409 | création d'un doublon, ou modification en conflit avec un ingrédient existant | [error-ingredient-already-exists.json](examples/valid/error-ingredient-already-exists.json) |

### 3. Demander des recettes : `POST /api/recipes/generate`

- Corps de requête : objet vide `{}` au MVP1 (le garde-manger est celui connu du serveur ; ni préférences, ni demande libre). Exemple : [generate-request-valid.json](examples/valid/generate-request-valid.json).
- Réponse `200` : objet `GenerateRecipesResponse`. Exemple : [generate-response-multiple-recipes.json](examples/valid/generate-response-multiple-recipes.json) (3 recettes complètes, avec un champ inconnu que le client ignore).
- Le serveur ne renvoie que des recettes conformes (voir « cas limites »).

`GenerateRecipesResponse`

| Champ | Type | Obligatoire | Règle |
|---|---|---|---|
| `recipes` | `Recipe[]` | oui | de 1 à 3 éléments |

`Recipe`

| Champ | Type | Obligatoire | Règle |
|---|---|---|---|
| `title` | string | oui | 1 à 120 caractères |
| `servings` | integer | oui | de 1 à 20 |
| `prepTimeMinutes` | integer | oui | >= 0 |
| `cookTimeMinutes` | integer | oui | >= 0 |
| `ingredients` | `Ingredient[]` | oui | au moins 1 élément |
| `steps` | string[] | oui | au moins 1 élément, ordre significatif, chaque étape non vide |

`Ingredient` (identique dans le garde-manger et dans une recette)

| Champ | Type | Obligatoire | Règle |
|---|---|---|---|
| `id` | string | non | identifiant technique renvoyé par le serveur ; ignoré par un client 1.0.0 (voir section 2) |
| `name` | string | oui | 1 caractère minimum |
| `quantity` | number | oui | strictement supérieure à 0 |
| `unit` | string | oui | une valeur de l'énumération ci-dessous |

Tous les champs listés sont obligatoires, à l'exception de `id` (ajouté au 1.1.0).

#### Unités

Énumération fermée : `g`, `kg`, `ml`, `l`, `tsp` (cuillère à café), `tbsp` (cuillère à soupe), `unit` (pièce : oeuf, oignon, etc.).

### 4. Réponses d'erreur

Format commun `ApiError`, renvoyé par `POST /api/recipes/generate` ainsi que par le CRUD du garde-manger (section 2) :

| Champ | Type | Obligatoire | Règle |
|---|---|---|---|
| `code` | string | oui | `GENERATION_IMPOSSIBLE`, `MODEL_RESPONSE_INVALID`, `SERVICE_UNAVAILABLE`, `INVALID_REQUEST`, `INGREDIENT_NOT_FOUND` ou `INGREDIENT_ALREADY_EXISTS` |
| `message` | string | oui | compréhensible par l'utilisateur, sans détail technique |

| Code | HTTP | Déclencheur | Comportement de l'interface | Exemple |
|---|---|---|---|---|
| `GENERATION_IMPOSSIBLE` | 422 | garde-manger vide, ou aucune recette cohérente après validation | message explicatif, possibilité de réessayer | [error-generation-impossible.json](examples/valid/error-generation-impossible.json) |
| `MODEL_RESPONSE_INVALID` | 502 | aucune réponse valide du générateur après le nombre maximal de tentatives | message d'échec temporaire, possibilité de réessayer | [error-model-response-invalid.json](examples/valid/error-model-response-invalid.json) |
| `SERVICE_UNAVAILABLE` | 503 | générateur inaccessible ou délai dépassé | message de service indisponible, possibilité de réessayer | [error-service-unavailable.json](examples/valid/error-service-unavailable.json) |

L'interface se base sur `code` (stable) et affiche `message` ; elle ne doit pas interpréter le texte du message.

## Cas limites

- **Garde-manger vide** : `GET /api/pantry` renvoie `200` avec `ingredients` vide. Demander des recettes dans cet état produit l'erreur `GENERATION_IMPOSSIBLE`.
- **Zéro recette exploitable** : si, après validation, aucune recette ne reste, le serveur répond `422` `GENERATION_IMPOSSIBLE` (jamais `200` avec `recipes` vide).
- **Recette invalide écartée** : si une recette produite par le générateur est invalide, le serveur l'écarte et conserve les autres ; la réponse `200` ne contient que des recettes conformes. Si la structure globale est invalide (non JSON, `recipes` absent) après les nouvelles tentatives, c'est `MODEL_RESPONSE_INVALID`.
- **Champ inconnu** : un champ inconnu dans une réponse n'est jamais une cause d'invalidité ; le client l'ignore (illustré par l'exemple de réponse de génération).
- **Quantités non numériques** (« une poignée ») : hors MVP1, prévues au jalon 72h, par ajout d'un champ facultatif ou d'une unité, avec entrée de CHANGELOG.

## Périmètre MVP1 et extension

Le contrat ne couvre que la lecture du garde-manger, la demande de génération (corps vide) et la réception des recettes, plus les trois erreurs. Profil, préférences, demande libre et comptes sont hors périmètre et n'apparaissent dans aucun schéma.

Les ajouts futurs se font par **champs facultatifs** (par exemple dans le corps de `POST /api/recipes/generate`), via une version compatible (MINOR) du contrat, donc sans casser un client existant.

## Vérifier la conformité

Un test de conformité de chaque côté lit `examples/manifest.json` et valide chaque exemple contre `openapi.yaml`, sans copier les exemples. Les exemples valides doivent être acceptés, les invalides refusés pour la règle indiquée au manifeste.

- Back (depuis `backend/`) : suite complète `./mvnw test` ; test seul : `./mvnw test -Dtest=ContractExamplesTest`
- Front (depuis `frontend/`) : suite complète `ng test --watch=false` ; test seul : `ng test --watch=false --include=src/app/core/contract/contract-examples.spec.ts` (chemin prévu du spec TypeScript, à confirmer à la création du test)

## Lire le contrat dans Swagger UI (facultatif)

[index.html](index.html) affiche `openapi.yaml` en lecture seule avec Swagger UI. La page ne s'ouvre pas en `file://` (le navigateur bloque le chargement du YAML) : la servir localement depuis la racine du dépôt.

```
npx http-server contract -p 8090
```

Puis ouvrir `http://localhost:8090`. Cet outil est facultatif, hors build et hors tests ; Swagger UI est chargé depuis un CDN (connexion nécessaire).

## Règle de gel et versionnement

- Version courante du contrat : **1.0.0** (`info.version` dans `openapi.yaml`).
- Historique : [CHANGELOG.md](CHANGELOG.md).
- **Règle de gel** : toute modification du contrat passe d'abord par une entrée de `CHANGELOG.md`, avant toute modification du code concerné (interface ou serveur).
- Un changement non compatible incrémente le MAJOR ; un ajout compatible (champ facultatif) incrémente le MINOR.
