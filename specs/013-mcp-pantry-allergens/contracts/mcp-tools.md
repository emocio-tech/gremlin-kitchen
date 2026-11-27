# Contrat MCP : outils exposés

Le contrat HTTP du back (`contract/openapi.yaml` 1.1.0) reste inchangé. Ce document décrit l'interface exposée à l'agent. Aucun outil de recettes (FR-011), aucun outil en masse (FR-014).

Transport : stdio. Les noms et descriptions sont ceux que l'agent verra (descriptions en français).

## Garde-manger

| Outil | Paramètres | Appel back | Résultat |
|-------|-----------|------------|----------|
| `list_pantry_ingredients` | aucun | `GET /api/pantry` | liste `{id, name, quantity, unit}` (vide possible) |
| `add_pantry_ingredient` | `name` (texte), `quantity` (> 0), `unit` (`g`,`kg`,`ml`,`l`,`tsp`,`tbsp`,`unit`) | `POST /api/pantry/ingredients` | ingrédient créé avec `id` |
| `update_pantry_ingredient` | `id` (requis), `name`, `quantity`, `unit` (au moins un des trois) | `GET /api/pantry` puis `PUT /api/pantry/ingredients/{id}` | ingrédient mis à jour |
| `delete_pantry_ingredient` | `id` | `DELETE /api/pantry/ingredients/{id}` | confirmation texte |

## Allergènes

| Outil | Paramètres | Appel back | Résultat |
|-------|-----------|------------|----------|
| `list_allergens` | aucun | `GET /api/profile` | liste de textes (vide possible) |
| `add_allergen` | `allergen` (texte non vide) | `GET /api/profile` puis `PUT /api/profile` | liste complète après ajout ; pas d'erreur si déjà présent |
| `remove_allergen` | `allergen` (texte non vide) | `GET /api/profile` puis `PUT /api/profile` | liste complète après retrait ; erreur lisible si absent |

## Erreurs

Toute erreur est renvoyée comme résultat d'outil en erreur avec un message français (voir [data-model.md](../data-model.md), table ToolError). Les exemples de contrat existants (`contract/examples/`) servent de référence pour les formes JSON des réponses du back.

## Configuration

| Propriété | Défaut | Rôle |
|-----------|--------|------|
| URL du back | `http://localhost:8080` | adresse de l'API appelée |
