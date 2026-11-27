# Data Model: Serveur MCP garde-manger et allergènes

Aucune donnée nouvelle n'est persistée : le serveur MCP est sans état. Il manipule les types du contrat `contract/openapi.yaml` (version 1.1.0), source de vérité.

## PantryIngredient (schéma `Ingredient`)

| Champ | Type | Règles (appliquées par le back) |
|-------|------|----------------------------------|
| id | texte | renvoyé par le back ; désigne l'ingrédient pour modifier/supprimer |
| name | texte | non vide (max 100 à la création) ; unique à la casse, aux accents, aux espaces de bord et à la ligature « œ » près |
| quantity | nombre | strictement positif |
| unit | énumération | `g`, `kg`, `ml`, `l`, `tsp`, `tbsp`, `unit` |

## Profile

| Champ | Type | Règles (appliquées par le back) |
|-------|------|----------------------------------|
| allergens | liste de textes | max 20 éléments, 50 caractères chacun ; éléments vides ignorés, doublons fusionnés, normalisation par le back |

## ToolError (résultat d'erreur renvoyé à l'agent)

Message texte en français : cause + correction possible. Correspondance :

| Source | Message à l'agent |
|--------|-------------------|
| 400 `INVALID_REQUEST` | demande invalide + règles et unités acceptées |
| 404 `INGREDIENT_NOT_FOUND` | ingrédient introuvable, suggérer de relister |
| 409 `INGREDIENT_ALREADY_EXISTS` | ingrédient déjà présent |
| connexion refusée / délai dépassé | application injoignable, vérifier qu'elle est démarrée |
| autre (5xx) | erreur inattendue du serveur, sans détail interne |

## Transitions

- Ingrédient : absent → présent (ajout) → modifié (modification, même `id`) → supprimé.
- Allergène : absent ⇄ présent (ajout / retrait ; modification = retrait + ajout).
