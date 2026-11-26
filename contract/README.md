# Contrat d'échange Gremlin Kitchen (MVP1 + MVP2 48h)

Contrat entre l'interface (Angular) et le serveur (Spring Boot). Il est la source de vérité unique des échanges au MVP1 et au jalon 48h (MVP2, contrat 1.1.0).

- Version courante : **1.1.0** (voir [CHANGELOG.md](CHANGELOG.md))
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

Erreurs associées au CRUD du garde-manger (format `ApiError` commun, voir section 6) :

| Code | HTTP | Déclencheur | Exemple |
|---|---|---|---|
| `INVALID_REQUEST` | 400 | nom vide ou trop long, quantité nulle/négative, unité inconnue | [error-invalid-request.json](examples/valid/error-invalid-request.json) |
| `INGREDIENT_NOT_FOUND` | 404 | modification ou suppression d'un ingrédient inexistant | [error-ingredient-not-found.json](examples/valid/error-ingredient-not-found.json) |
| `INGREDIENT_ALREADY_EXISTS` | 409 | création d'un doublon, ou modification en conflit avec un ingrédient existant | [error-ingredient-already-exists.json](examples/valid/error-ingredient-already-exists.json) |

### 3. Autocomplétion des ingrédients (jalon 48h) : `GET /api/pantry/ingredients/suggestions`

- Paramètre de requête `query` (obligatoire) : 1 à 60 caractères. Absent, vide, ou dépassant 60
  caractères ⇒ `INVALID_REQUEST` (400). Exemple d'erreur :
  [error-invalid-request.json](examples/valid/error-invalid-request.json)
  (format `ApiError` générique du code `INVALID_REQUEST`, déjà utilisé par le CRUD du garde-manger).
- Réponse `200` : objet `IngredientSuggestions`. Une saisie sans correspondance renvoie une liste
  vide, ce qui reste un succès (pas une erreur). La saisie libre reste toujours permise même hors
  des suggestions proposées (FR-016/FR-017) : cet endpoint n'est qu'une aide, jamais une contrainte
  sur le nom finalement envoyé à `POST`/`PUT /api/pantry/ingredients`.

`IngredientSuggestions`

| Champ | Type | Obligatoire | Règle |
|---|---|---|---|
| `suggestions` | string[] | oui | au plus 10 éléments (`maxItems`, FR-015), chaque élément non vide ; liste vide = succès |

Exemples : [suggestions-non-empty.json](examples/valid/suggestions-non-empty.json),
[suggestions-empty.json](examples/valid/suggestions-empty.json) (aucune correspondance).

Erreur associée (format `ApiError` commun, voir section 6) :

| Code | HTTP | Déclencheur | Exemple |
|---|---|---|---|
| `INVALID_REQUEST` | 400 | paramètre `query` absent ou vide | [error-invalid-request.json](examples/valid/error-invalid-request.json) |

### 4. Profil mémorisé et allergènes (jalon 48h) : `GET /api/profile`, `PUT /api/profile`

Le profil est une **ressource singleton** : il n'y a qu'un seul profil (pas de notion de compte
utilisateur à ce stade). Au jalon 48h, il ne porte que la liste des allergènes déclarés ; au jalon
72h, des champs facultatifs supplémentaires (régimes, goûts, nombre de couverts, temps de cuisson,
équipement) s'y ajouteront par ajouts compatibles, sans renommer `allergens`.

- `GET /api/profile` : lit le profil mémorisé. Réponse `200` : objet `Profile`. Si le profil n'a
  jamais été renseigné, la liste `allergens` est vide (ce n'est pas une erreur). Exemple :
  [profile-read-response.json](examples/valid/profile-read-response.json).
- `PUT /api/profile` : remplace le profil mémorisé. Corps : objet `Profile`. **Remplacement
  complet, jamais de fusion** : la liste envoyée remplace entièrement la liste précédente. Réponse
  `200` : le `Profile` tel que mémorisé après remplacement. Exemples de requête :
  [profile-valid-with-allergens.json](examples/valid/profile-valid-with-allergens.json),
  [profile-empty.json](examples/valid/profile-empty.json) (liste vide = aucun allergène déclaré,
  cas valide).

`Profile`

| Champ | Type | Obligatoire | Règle |
|---|---|---|---|
| `allergens` | string[] | oui | au plus 20 éléments (`maxItems`), chaque élément 50 caractères maximum (`maxLength`) |

Normalisation côté serveur : le serveur ignore les éléments vides ou blancs de la liste envoyée,
fusionne les doublons, et normalise chaque élément (casse, accents, pluriel) avant mémorisation ;
la réponse d'un remplacement (`PUT /api/profile`) peut donc légitimement différer de la liste
envoyée. Le contrat n'impose pas l'algorithme de normalisation, seulement ce résultat.

Erreur associée (format `ApiError` commun, voir section 6) :

| Code | HTTP | Déclencheur | Exemple |
|---|---|---|---|
| `INVALID_REQUEST` | 400 | liste mal formée, plus de 20 éléments, ou élément de plus de 50 caractères (profil mémorisé non modifié en cas de refus) | [profile-too-many-allergens.json](examples/invalid/profile-too-many-allergens.json), [profile-allergens-not-array.json](examples/invalid/profile-allergens-not-array.json), [profile-allergen-too-long.json](examples/invalid/profile-allergen-too-long.json) |

### 5. Demander des recettes : `POST /api/recipes/generate`

- Corps de requête : objet `GenerateRecipesRequest`. L'objet vide `{}` reste valide (le garde-manger
  utilisé est celui connu du serveur). Exemple : [generate-request-valid.json](examples/valid/generate-request-valid.json).
- Réponse `200` : objet `GenerateRecipesResponse`. Exemple : [generate-response-multiple-recipes.json](examples/valid/generate-response-multiple-recipes.json) (3 recettes complètes, avec un champ inconnu que le client ignore).
- Le serveur ne renvoie que des recettes conformes (voir « cas limites »).

`GenerateRecipesRequest`

| Champ | Type | Obligatoire | Règle |
|---|---|---|---|
| `craving` | string | non | 200 caractères maximum, mesurés en **points de code Unicode** (pas en unités UTF-16, pas en « graphèmes » visuels) ; absent, vide ou ne contenant que des espaces, traité comme « pas d'envie » |

Les allergènes ne font pas partie de ce corps de requête : ils sont lus depuis le profil mémorisé
(section 4), jamais depuis la demande de génération. Le serveur lit lui-même le profil mémorisé lors
de la génération, à la fois pour exclure les recettes contenant un allergène déclaré et pour
transmettre ces allergènes au modèle de langage (FR-014) ; l'envie du moment et le profil sont
indépendants, la génération fonctionnant avec ou sans envie, avec ou sans allergènes mémorisés.

Erreur associée (format `ApiError` commun, voir section 6) :

| Code | HTTP | Déclencheur | Exemple |
|---|---|---|---|
| `INVALID_REQUEST` | 400 | `craving` dépassant 200 points de code Unicode | [generate-request-craving-too-long.json](examples/invalid/generate-request-craving-too-long.json) |

Exemples :

- [generate-request-with-craving.json](examples/valid/generate-request-with-craving.json) :
  `craving` simple.
- [generate-request-craving-emoji-boundary.json](examples/valid/generate-request-craving-emoji-boundary.json) :
  `craving` à la limite (200 points de code Unicode), incluant un émoji composite (famille, assemblé
  à partir de plusieurs points de code liés par des « zero-width joiner ») pour illustrer que la
  limite se compte en points de code, pas en caractères visibles à l'écran.
- [generate-request-craving-too-long.json](examples/invalid/generate-request-craving-too-long.json) :
  `craving` au-delà de la limite (invalide).

`GenerateRecipesResponse`

| Champ | Type | Obligatoire | Règle |
|---|---|---|---|
| `recipes` | `Recipe[]` | oui | de 1 à 3 éléments |
| `notices` | string[] | non | au plus 5 éléments (`maxItems`), chaque élément 200 caractères maximum (`maxLength`) ; absence = réponse identique à la version 1.0.0 pour un client qui l'ignore |

Exemple avec `notices` : [generate-response-with-notice.json](examples/valid/generate-response-with-notice.json).

**Garantie sur les allergènes** : dans une réponse de succès (`200`), aucune recette renvoyée ne
contient d'allergène déclaré dans le profil mémorisé (`Profile.allergens`, section 4). Si aucune
recette exploitable ne reste une fois les recettes contenant un allergène exclues, le serveur répond
`422 GENERATION_IMPOSSIBLE` (code et statut déjà existants, aucun nouveau cas introduit).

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

### 6. Réponses d'erreur

Format commun `ApiError`, renvoyé par `POST /api/recipes/generate`, par le CRUD du garde-manger (section 2), par `GET /api/pantry/ingredients/suggestions` (section 3) ainsi que par `PUT /api/profile` (section 4) :

| Champ | Type | Obligatoire | Règle |
|---|---|---|---|
| `code` | string | oui | `GENERATION_IMPOSSIBLE`, `MODEL_RESPONSE_INVALID`, `SERVICE_UNAVAILABLE`, `INVALID_REQUEST`, `INGREDIENT_NOT_FOUND` ou `INGREDIENT_ALREADY_EXISTS` |
| `message` | string | oui | compréhensible par l'utilisateur, sans détail technique |

| Code | HTTP | Déclencheur | Comportement de l'interface | Exemple |
|---|---|---|---|---|
| `GENERATION_IMPOSSIBLE` | 422 | garde-manger vide, ou aucune recette cohérente après validation | message explicatif, possibilité de réessayer | [error-generation-impossible.json](examples/valid/error-generation-impossible.json) |
| `INVALID_REQUEST` | 400 | `POST /api/recipes/generate` : `craving` dépassant 200 points de code Unicode (nouveau en 1.1.0) | message de demande invalide | [error-invalid-request.json](examples/valid/error-invalid-request.json) |
| `MODEL_RESPONSE_INVALID` | 502 | aucune réponse valide du générateur après le nombre maximal de tentatives | message d'échec temporaire, possibilité de réessayer | [error-model-response-invalid.json](examples/valid/error-model-response-invalid.json) |
| `SERVICE_UNAVAILABLE` | 503 | générateur inaccessible ou délai dépassé | message de service indisponible, possibilité de réessayer | [error-service-unavailable.json](examples/valid/error-service-unavailable.json) |

L'interface se base sur `code` (stable) et affiche `message` ; elle ne doit pas interpréter le texte du message.

## Cas limites

- **Garde-manger vide** : `GET /api/pantry` renvoie `200` avec `ingredients` vide. Demander des recettes dans cet état produit l'erreur `GENERATION_IMPOSSIBLE`.
- **Zéro recette exploitable** : si, après validation, aucune recette ne reste, le serveur répond `422` `GENERATION_IMPOSSIBLE` (jamais `200` avec `recipes` vide).
- **Recette invalide écartée** : si une recette produite par le générateur est invalide, le serveur l'écarte et conserve les autres ; la réponse `200` ne contient que des recettes conformes. Si la structure globale est invalide (non JSON, `recipes` absent) après les nouvelles tentatives, c'est `MODEL_RESPONSE_INVALID`.
- **Champ inconnu dans une réponse** : jamais une cause d'invalidité ; le client l'ignore (illustré par l'exemple de réponse de génération).
- **Champ inconnu dans une demande (FR-004)** : un champ non reconnu dans le corps d'une demande (CRUD du garde-manger, génération, remplacement du profil) est ignoré par le serveur, sans erreur — même règle que pour les champs inconnus des réponses, appliquée symétriquement aux demandes.
- **Code d'erreur inconnu (FR-004)** : un client 1.0.0 qui reçoit un `code` d'erreur qu'il ne connaît pas (ajouté en 1.1.0 ou dans une version ultérieure) DOIT le traiter comme une erreur générique (afficher `message` sans logique spécifique à ce code) plutôt que d'échouer ou de l'ignorer silencieusement. C'est une règle de compatibilité côté client, pas un nouveau comportement serveur.
- **Suppression d'un ingrédient déjà supprimé** : `DELETE /api/pantry/ingredients/{id}` sur un identifiant qui n'existe plus (ou n'a jamais existé) renvoie `INGREDIENT_NOT_FOUND` (404), comme pour toute modification ou suppression d'un ingrédient inexistant (section 2).
- **Suppression du dernier ingrédient** : la suppression réussit normalement (`204`), le garde-manger devient vide ; une demande de génération qui suit retombe alors sur le cas « garde-manger vide » déjà documenté ci-dessus (`422 GENERATION_IMPOSSIBLE`), sans comportement nouveau.
- **Redémarrage du serveur** : le garde-manger est rechargé avec son jeu de départ à chaque démarrage (détail d'implémentation, spec 007, FR-018) ; cela ne modifie en rien la forme des échanges du contrat, qui reste valable indépendamment de l'état mémorisé au moment de l'appel. Le profil d'allergènes, ressource séparée, n'est pas concerné par ce rechargement.
- **Quantités non numériques** (« une poignée ») : hors MVP1, prévues au jalon 72h, par ajout d'un champ facultatif ou d'une unité, avec entrée de CHANGELOG.

## Périmètre MVP1 et extension (1.1.0, jalon 48h)

Le contrat couvre désormais, au-delà du socle MVP1 (lecture du garde-manger, demande de génération
à corps vide, réception des recettes, trois erreurs du MVP1) : le CRUD complet du garde-manger
(section 2), l'envie du moment en texte libre dans la génération (`craving`, section 5), le profil
limité à la liste d'allergènes (section 4), l'autocomplétion des ingrédients (section 3), et les
trois nouveaux codes d'erreur associés (`INVALID_REQUEST`, `INGREDIENT_NOT_FOUND`,
`INGREDIENT_ALREADY_EXISTS`, section 6).

Restent hors périmètre du contrat (FR-021) : les champs facultatifs du profil complet prévus au
jalon 72h (régimes, goûts, nombre de couverts, temps de cuisson, équipement), les comptes
utilisateurs, et les substitutions d'ingrédients.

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

- Version courante du contrat : **1.1.0** (`info.version` dans `openapi.yaml`).
- Historique : [CHANGELOG.md](CHANGELOG.md).
- **Règle de gel** : toute modification du contrat passe d'abord par une entrée de `CHANGELOG.md`, avant toute modification du code concerné (interface ou serveur).
- Un changement non compatible incrémente le MAJOR ; un ajout compatible (champ facultatif) incrémente le MINOR.
