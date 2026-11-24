# Phase 1 Data Model: Génération de recettes par LLM

Cette feature n'introduit aucune nouvelle table persistée (aucune entité JPA) : elle lit le
garde-manger déjà stocké par la feature 003 et renvoie une réponse éphémère, non persistée, à
l'interface. Les structures ci-dessous sont des objets métier/DTO en mémoire, le temps d'une
requête.

## Demande de génération

Déclenchement sans paramètre au MVP1 (cf. spec, Key Entities et contrat feature 002).

| Champ | Type | Règle |
|---|---|---|
| *(aucun champ au MVP1)* | - | Le garde-manger utilisé est celui connu du serveur (feature 003) |

## Garde-manger (lu depuis la feature 003 via `GET /api/pantry`, non redéfini ici)

| Champ | Type | Règle |
|---|---|---|
| ingredients | liste de `PantryIngredient` | Peut être vide (déclenche « génération impossible » sans appeler le générateur, FR-017) |

`PantryIngredient` : nom (1 caractère minimum), quantité (nombre strictement positif), unité
(même énumération que `RecipeIngredient` : `g`, `kg`, `ml`, `l`, `tsp`, `tbsp`, `unit`) — structure
propriété de la feature 003, exposée par `GET /api/pantry` (contrat 002, gelé). Cette feature la
consomme en lecture seule via le port `PantryReader` (contracts/, ci-dessous), en attendant
l'implémentation réelle de la feature 003 (non livrée au moment de ce plan).

## Recette candidate (sortie brute du générateur, avant validation)

Structure renvoyée par `RecipeGenerator`, reflet non garanti du contrat (peut être incomplète ou
incohérente ; voir Résultat de validation ci-dessous). Contraintes alignées sur le contrat **gelé
v1.0.0** (`contract/openapi.yaml`, feature 002, mergé le 2026-11-24).

| Champ | Type | Règle (contrat 002, v1.0.0) |
|---|---|---|
| title | String | 1 à 120 caractères ; absence ou vide → réponse invalide |
| servings | Integer | entier, 1 à 20 |
| prepTimeMinutes | Integer | entier ≥ 0 |
| cookTimeMinutes | Integer | entier ≥ 0 |
| ingredients | liste de `RecipeIngredient` | au moins un élément |
| steps | liste de String, ordonnée | au moins un élément, chaque étape non vide |

`RecipeIngredient` (identique à `PantryIngredient` dans le contrat, schéma `Ingredient` partagé) :
nom (String, 1 caractère minimum), quantité (nombre strictement positif), unité (String, l'une de
`g`, `kg`, `ml`, `l`, `tsp`, `tbsp`, `unit` — énumération fermée du contrat, `unit` désignant une
pièce comptable comme un œuf ou un oignon).

## Résultat de validation (par recette candidate)

| Champ | Type | Règle |
|---|---|---|
| recipe | Recette candidate ou absent | Présent seulement si `status = ACCEPTED` |
| status | Enum `ACCEPTED` / `REJECTED` | Voir raisons ci-dessous |
| rejectionReason | Enum (optionnel) | `INVALID_STRUCTURE`, `MISSING_INGREDIENT`, `INSUFFICIENT_QUANTITY`, `INCOMPATIBLE_UNIT` |

- Une recette structurellement invalide (champ manquant, type incorrect, étapes vides, quantité ≤ 0)
  est `REJECTED` avec `INVALID_STRUCTURE` et **n'invalide pas** le reste de la réponse (politique de
  la feature 002 : recette fautive écartée, les autres conservées).
- Une recette structurellement valide mais utilisant un ingrédient absent du garde-manger (hors
  liste tolérée, cf. research.md) est `REJECTED` avec `MISSING_INGREDIENT`.
- Une recette demandant plus que la quantité disponible est `REJECTED` avec
  `INSUFFICIENT_QUANTITY`.
- Une recette dont l'unité est incompatible avec celle du garde-manger est `REJECTED` avec
  `INCOMPATIBLE_UNIT`. Compatibilité gérée, parmi les 7 unités fermées du contrat 002 (`g`, `kg`,
  `ml`, `l`, `tsp`, `tbsp`, `unit`) : conversions `g` ↔ `kg` et `ml` ↔ `l` ; les autres paires (y
  compris `tsp`/`tbsp` entre elles ou vers `ml`/`l`) sont traitées comme incompatibles sans
  conversion, faute d'équivalence fixée par le contrat.

## Réponse de génération (vers l'interface, conforme au contrat feature 002, v1.0.0)

| Champ | Type | Règle |
|---|---|---|
| recipes | liste de recettes acceptées | **De 1 à 3 éléments** (contrat `GenerateRecipesResponse.recipes`, `minItems: 1`, `maxItems: 3`) ; 0 recette acceptée → erreur « génération impossible », jamais une réponse `200` avec une liste vide |

## Erreur de génération (vers l'interface, conforme au contrat feature 002, v1.0.0 — **figé**)

Le contrat 002 a gelé sa version 1.0.0 le 2026-11-24 (`contract/CHANGELOG.md`). Les codes et
statuts HTTP ci-dessous sont désormais définitifs, non plus provisoires :

| Code (`ApiError.code`) | Statut HTTP | Déclencheur |
|---|---|---|
| `GENERATION_IMPOSSIBLE` | 422 | Garde-manger vide, ou aucune recette ne reste après validation/cohérence |
| `MODEL_RESPONSE_INVALID` | 502 | Nombre maximal de tentatives atteint sans réponse structurellement valide |
| `SERVICE_UNAVAILABLE` | 503 | Clé absente/invalide, quota dépassé, fournisseur injoignable, délai dépassé |

`ApiError` : `code` (une des trois valeurs ci-dessus) et `message` (texte utilisateur, sans détail
technique) — tous deux obligatoires.

**Changement par rapport à la version de travail de ce plan** : le code était provisoirement nommé
`INVALID_MODEL_RESPONSE` ; le contrat gelé retient `MODEL_RESPONSE_INVALID`. Toute mention de
l'ancien nom dans le code ou les tests doit être corrigée (cf. tasks.md, T044).

## Erreur du fournisseur (interne, traduite avant de sortir vers l'interface)

| Champ | Type | Règle |
|---|---|---|
| cause | Enum `INVALID_KEY` / `QUOTA_EXCEEDED` / `UNAVAILABLE` / `TIMEOUT` | Journalisée avec détail technique (jamais la clé elle-même) |
| mappedError | `SERVICE_UNAVAILABLE` | Toute cause ci-dessus se traduit vers la même erreur de contrat (FR-016) |

## Configuration du fournisseur (hors base de données, fichier de configuration locale)

| Paramètre | Valeur par défaut | Source |
|---|---|---|
| Fournisseur / base-url | Proxy LLM interne, AWS App Runner (`https://g3jnmn4dyf.eu-west-3.awsapprunner.com/v1`) | `application.properties` (non secret) |
| Modèle | `nova-lite` | `application.properties` (non secret) |
| Clé d'accès | *(aucune valeur par défaut)* | fichier local non versionné (ex. `.env` / `application-local.properties`), cf. `.gitignore` |
| Nombre maximal de tentatives | 3 | `application.properties`, surchargeable |
| Délai maximal par tentative | 60 s | `application.properties`, surchargeable |
| Limite de générations par durée | à définir en implémentation (valeur modeste, ex. 10/heure) | `application.properties`, surchargeable |
| Nombre de recettes par demande | 3 | `application.properties`, **plafonné à 3 par le contrat 002** (`GenerateRecipesResponse.recipes`, `maxItems: 3`) ; une valeur configurée au-delà doit être rejetée ou ramenée à 3 |
| Liste d'ingrédients de base tolérés | eau, sel, poivre, huile | `application.properties`, surchargeable |
