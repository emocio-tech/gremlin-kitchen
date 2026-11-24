# Contrat : lecture du garde-manger

**Feature** : `003-starter-pantry` | **Statut** : s'appuie sur le contrat figé de la feature 002 (non dupliqué)

## Source de vérité

`contract/openapi.yaml`, opération `getPantry` (`GET /api/pantry`), schémas `Pantry`, `Ingredient`, `Unit`. Ce fichier ne redéfinit rien : il précise seulement ce que **003** garantit en plus, dans le cadre de ce contrat. (Le brouillon `specs/002-api-contract/contracts/openapi.yaml` est obsolète et ne doit pas être utilisé.)

> Prérequis satisfait : 002 fusionnée dans `main` (PR #7). Contrat gelé en `info.version` 1.0.0 (voir `contract/CHANGELOG.md`). Règle de gel : toute modification du contrat passe d'abord par une entrée de `contract/CHANGELOG.md`, avant de toucher au code. Tests de conformité : back `ContractExamplesTest`, front `src/app/core/contract/contract-examples.spec.ts`.

## Rappel (informatif)

| Élément | Valeur |
|---|---|
| Méthode et chemin | `GET /api/pantry` |
| Succès | `200` `application/json` : `{ "ingredients": [ { "name": string, "quantity": number > 0, "unit": "g" \| "kg" \| "ml" \| "l" \| "tsp" \| "tbsp" \| "unit" } ] }` |
| Garde-manger vide | `200` avec `{ "ingredients": [] }` (jamais une erreur) |
| Erreur serveur | hors du `ApiError` de la 002 (ses trois codes concernent la génération) : le front traite tout échec (réseau, timeout, statut ≥ 400) comme l'état « erreur » avec « Réessayer » |

## Garanties propres à 003

1. **Contenu au MVP1** : exactement le jeu de départ de `data-model.md` (40 lignes), identique à chaque lecture et à chaque démarrage (FR-011).
2. **Ordre** : stable d'une lecture à l'autre (identifiant croissant). Le contrat n'impose aucun ordre ; **l'interface trie** par nom (alphabétique français).
3. **Forme** : seuls `name`, `quantity`, `unit` sont présents (pas d'identifiant interne).
4. **Lecture seule** : aucune autre méthode HTTP n'est acceptée sur `/api/pantry` ; `POST`, `PUT`, `PATCH`, `DELETE` répondent `405` (FR-009). Aucune route d'écriture n'est ajoutée au contrat.
5. **CORS** : origine `http://localhost:4200` autorisée, comme `GET /api/health` (`@CrossOrigin` sur le contrôleur).

## Exemple de réponse

```json
{
  "ingredients": [
    { "name": "Farine de blé", "quantity": 1, "unit": "kg" },
    { "name": "Œufs", "quantity": 12, "unit": "unit" },
    { "name": "Lait", "quantity": 1, "unit": "l" }
  ]
}
```

Les exemples normatifs partagés (valides/invalides) sont ceux de `contract/examples/` définis par la 002 ; 003 ne crée pas d'exemple concurrent. Ils illustrent la forme du contrat (ex. `pantry-valid.json`, 5 ingrédients) et ne sont pas le jeu de départ de 40 lignes de `data-model.md`.

## Évolution

Tout changement de forme (champ, unité, ordre garanti) passe par le `contract/CHANGELOG.md` de la 002. L'ajout futur de la modification du garde-manger (jalon 72h) ajoutera des opérations de lecture/écriture sans changer la forme de `Pantry`.
