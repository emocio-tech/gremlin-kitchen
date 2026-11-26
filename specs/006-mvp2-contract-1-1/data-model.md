# Phase 1 — Data Model : contrat 1.1.0 (jalon 48h)

Ce document décrit les entités du contrat d'échange, pas des entités de persistance (la
persistance relève des features 007/008, hors périmètre de cette spec). Les noms et types sont
ceux à reporter dans `contract/openapi.yaml`.

## Ingredient (étendu)

Champ ajouté par rapport au 1.0.0 (FR-009) :

| Champ      | Type   | Obligatoire | Règle                                              |
|------------|--------|-------------|-----------------------------------------------------|
| `id`       | string | non         | Identifiant technique renvoyé par le serveur. Un client 1.0.0 l'ignore. |
| `name`     | string | oui         | Inchangé (1.0.0) : `minLength: 1`.                  |
| `quantity` | number | oui         | Inchangé (1.0.0) : `exclusiveMinimum: 0`.            |
| `unit`     | Unit   | oui         | Inchangé (1.0.0) : énumération existante.            |

**Unicité** (FR-010) : deux noms sont des doublons s'ils ne diffèrent que par la casse, les
accents, les espaces de bord, ou la ligature « œ » (« œufs » = « Oeufs » = « oeufs »).

## IngredientCreateRequest / IngredientUpdateRequest (nouveaux)

| Champ      | Type   | Obligatoire | Règle                                   |
|------------|--------|-------------|-------------------------------------------|
| `name`     | string | oui         | `minLength: 1`, `maxLength: 100`.         |
| `quantity` | number | oui         | `exclusiveMinimum: 0`.                     |
| `unit`     | Unit   | oui         | Énumération `Unit` existante.               |

Même forme pour la création et la modification. Erreurs associées :

- `INVALID_REQUEST` (400) : nom vide ou trop long, quantité nulle/négative, unité inconnue.
- `INGREDIENT_NOT_FOUND` (404) : modification ou suppression d'un ingrédient inexistant.
- `INGREDIENT_ALREADY_EXISTS` (409) : création d'un doublon (règle d'unicité ci-dessus), ou
  modification dont le nouveau nom entre en conflit avec un autre ingrédient existant.

## GenerateRecipesRequest (étendu)

Remplace le corps vide du 1.0.0 par un champ optionnel ; `{}` reste valide (FR-011).

| Champ     | Type   | Obligatoire | Règle                                                        |
|-----------|--------|-------------|-----------------------------------------------------------------|
| `craving` | string | non         | `maxLength: 200` (points de code Unicode). Absent, vide ou blanc ⇒ traité comme « pas d'envie ». |

Plus de champ d'allergènes dans la demande (lus depuis `Profile`, voir plus bas).

## GenerateRecipesResponse (étendu)

| Champ     | Type       | Obligatoire | Règle                                                             |
|-----------|------------|-------------|--------------------------------------------------------------------|
| `recipes` | Recipe[]   | oui         | Inchangé (1.0.0).                                                   |
| `notices` | string[]   | non         | `maxItems: 5`, chaque élément `maxLength: 200`. Absence = réponse identique au 1.0.0 pour un client qui l'ignore. |

**Garantie** (FR-013) : aucune recette d'une réponse de succès ne contient d'allergène déclaré
dans `Profile.allergens`. Si aucune recette exploitable ne reste après exclusion, le serveur répond
`422 GENERATION_IMPOSSIBLE` (code existant, pas de nouveau statut).

## Profile (nouveau, ressource singleton)

`GET /api/profile`, `PUT /api/profile` (remplacement complet, pas de fusion).

| Champ       | Type     | Obligatoire | Règle                                                                 |
|-------------|----------|-------------|--------------------------------------------------------------------------|
| `allergens` | string[] | oui         | `maxItems: 20` ; chaque élément `maxLength: 50`. Éléments vides/blancs ignorés, doublons fusionnés par le serveur (sans erreur). Liste vide = aucun allergène déclaré. |

Erreur associée : `INVALID_REQUEST` (400) si la liste est mal formée, dépasse `maxItems`, ou si un
élément dépasse `maxLength` (profil mémorisé non modifié en cas de refus).

Au jalon 72h, des champs facultatifs supplémentaires (régimes, goûts, couverts, temps de cuisine,
équipement) s'ajoutent à cette même ressource par ajouts compatibles, sans renommer `allergens`.

## Suggestion d'autocomplétion (nouveau)

`GET /api/pantry/ingredients/suggestions?query=...`

Paramètre `query` : `minLength: 1`, `maxLength: 60`. Absent ou vide ⇒ `INVALID_REQUEST` (400).

Réponse :

| Champ         | Type     | Obligatoire | Règle                                   |
|---------------|----------|-------------|--------------------------------------------|
| `suggestions` | string[] | oui         | `maxItems: 10`. Liste vide = succès, pas une erreur. Chaque élément est le nom seul (FR-017). |

## ApiError (étendu)

Format inchangé (`code`, `message`). Énumération `code` étendue avec, en plus des trois codes
1.0.0 (`GENERATION_IMPOSSIBLE`, `MODEL_RESPONSE_INVALID`, `SERVICE_UNAVAILABLE`) :

- `INVALID_REQUEST` (400)
- `INGREDIENT_NOT_FOUND` (404)
- `INGREDIENT_ALREADY_EXISTS` (409)

Un client 1.0.0 qui reçoit un code inconnu le traite comme une erreur générique (FR-004, edge
case documenté dans `contract/README.md`).

## Entrée de CHANGELOG 1.1.0

Entité documentaire (pas un schéma JSON) : motif, nature (« compatible »), impacts interface et
serveur, statut de gel (date, relecture des trois développeurs) — suit le modèle existant de
`contract/CHANGELOG.md`.

## Relations

```text
Profile (1) ──allergens exclus de──> Recipe (dans GenerateRecipesResponse)
Pantry (1) ──contient──> Ingredient[] (CRUD via IngredientCreateRequest/IngredientUpdateRequest)
GenerateRecipesRequest ──craving optionnel, indépendant de──> Profile
```

Aucune relation n'introduit de clé étrangère au sens base de données : ce document décrit la forme
des échanges, pas un schéma de persistance.
