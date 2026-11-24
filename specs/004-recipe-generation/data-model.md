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

## Garde-manger (lu depuis la feature 003, non redéfini ici)

| Champ | Type | Règle |
|---|---|---|
| ingredients | liste de `PantryIngredient` | Peut être vide (déclenche « génération impossible » sans appeler le générateur, FR-017) |

`PantryIngredient` : nom, quantité (nombre strictement positif), unité — structure propriété de la
feature 003 ; cette feature la consomme en lecture seule via le service de garde-manger existant.

## Recette candidate (sortie brute du générateur, avant validation)

Structure renvoyée par `RecipeGenerator`, reflet non garanti du contrat (peut être incomplète ou
incohérente ; voir Résultat de validation ci-dessous).

| Champ | Type | Règle |
|---|---|---|
| title | String | Attendu non vide ; absence ou vide → réponse invalide |
| servings | Integer | Attendu entier strictement positif |
| prepTimeMinutes | Integer | Attendu entier positif ou nul |
| cookTimeMinutes | Integer | Attendu entier positif ou nul |
| ingredients | liste de `RecipeIngredient` | Attendu au moins un élément |
| steps | liste de String, ordonnée | Attendu au moins un élément (FR-006 du contrat 002) |

`RecipeIngredient` : nom (String), quantité (nombre strictement positif attendu), unité (String,
attendue dans l'ensemble fixé par le contrat 002).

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
- Une recette dont l'unité est incompatible avec celle du garde-manger (hors conversions g/kg,
  ml/l gérées) est `REJECTED` avec `INCOMPATIBLE_UNIT`.

## Réponse de génération (vers l'interface, conforme au contrat feature 002)

| Champ | Type | Règle |
|---|---|---|
| recipes | liste de recettes acceptées | Au moins une recette ; sinon → erreur « génération impossible » (jamais une liste vide en succès) |

## Erreur de génération (vers l'interface, conforme au contrat feature 002)

| Code (provisoire, à aligner sur le gel du contrat 002) | Déclencheur |
|---|---|
| `GENERATION_IMPOSSIBLE` | Garde-manger vide, ou aucune recette ne reste après validation/cohérence |
| `INVALID_MODEL_RESPONSE` | Nombre maximal de tentatives atteint sans réponse structurellement valide |
| `SERVICE_UNAVAILABLE` | Clé absente/invalide, quota dépassé, fournisseur injoignable, délai dépassé |

**Note** : les codes ci-dessus sont une proposition de travail pour cette feature ; la forme
définitive (nom exact du champ code, structure JSON) est celle que fige le contrat de la feature
002, dont cette feature est dépendante (spec, Assumptions).

## Erreur du fournisseur (interne, traduite avant de sortir vers l'interface)

| Champ | Type | Règle |
|---|---|---|
| cause | Enum `INVALID_KEY` / `QUOTA_EXCEEDED` / `UNAVAILABLE` / `TIMEOUT` | Journalisée avec détail technique (jamais la clé elle-même) |
| mappedError | `SERVICE_UNAVAILABLE` | Toute cause ci-dessus se traduit vers la même erreur de contrat (FR-016) |

## Configuration du fournisseur (hors base de données, fichier de configuration locale)

| Paramètre | Valeur par défaut | Source |
|---|---|---|
| Fournisseur / base-url | OpenRouter (`https://openrouter.ai/api/v1`) | `application.properties` (non secret) |
| Modèle | `amazon/nova-lite-v1` | `application.properties` (non secret) |
| Clé d'accès | *(aucune valeur par défaut)* | fichier local non versionné (ex. `.env` / `application-local.properties`), cf. `.gitignore` |
| Nombre maximal de tentatives | 3 | `application.properties`, surchargeable |
| Délai maximal par tentative | 60 s | `application.properties`, surchargeable |
| Limite de générations par durée | à définir en implémentation (valeur modeste, ex. 10/heure) | `application.properties`, surchargeable |
| Nombre de recettes par demande | 3 | `application.properties`, aligné sur le contrat 002 |
| Liste d'ingrédients de base tolérés | eau, sel, poivre, huile | `application.properties`, surchargeable |
