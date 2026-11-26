# Comportement serveur des échanges du garde-manger (contrat 1.1.0)

Ce fichier ne redéfinit pas le contrat : la source de vérité est `contract/openapi.yaml`
(version 1.1.0, spec 006 fusionnée) et `contract/README.md`.
Il précise le **comportement attendu du serveur** pour la feature 007, afin de guider les tests.

## Échanges concernés

| Opération | Méthode et chemin | Succès | Erreurs |
|-----------|-------------------|--------|---------|
| `createIngredient` | `POST /api/pantry/ingredients` | 200 `Ingredient` (avec `id`) | 400 `INVALID_REQUEST`, 409 `INGREDIENT_ALREADY_EXISTS` |
| `updateIngredient` | `PUT /api/pantry/ingredients/{id}` | 200 `Ingredient` | 400, 404 `INGREDIENT_NOT_FOUND`, 409 |
| `deleteIngredient` | `DELETE /api/pantry/ingredients/{id}` | 204 sans corps | 404 |
| `suggestIngredients` | `GET /api/pantry/ingredients/suggestions?query=` | 200 `{suggestions: string[]}` | 400 `INVALID_REQUEST` |
| lecture existante | `GET /api/pantry` | 200 `Pantry` (chaque ingrédient avec `id`) | — |

Erreurs au format `ApiError` : `{code, message}`, message en français sans détail technique.

## Règles de comportement (à couvrir par des tests)

1. **Création** : nom rogné, enregistré avec la casse saisie ; réponse = ingrédient tel qu'enregistré.
2. **400** : nom vide/espaces, nom > 100 points de code, quantité absente/≤ 0/non numérique, unité
   hors énumération, corps non JSON ou champ de mauvais type. Aucune modification du garde-manger.
3. **409** : la clé normalisée du nom (casse, accents, « œ », espaces de bord) est déjà portée par un
   autre ingrédient (POST ou PUT). Un PUT qui laisse inchangé le nom de l'ingrédient lui-même réussit.
4. **404** : `id` inconnu, déjà supprimé ou non numérique (PUT, DELETE). Le contrôle 404 précède la
   validation de corps pour un `id` inconnu.
5. **Suppression** : définitive jusqu'au prochain démarrage (FR-018) ; l'ingrédient n'apparaît plus
   dans `GET /api/pantry` ni dans le garde-manger lu par la génération (FR-008).
6. **Suggestions** : insensible à la casse et aux accents ; préfixe avant sous-chaîne ; au plus 10 ;
   aucun résultat = 200 `{"suggestions": []}` ; indépendantes du garde-manger. 400
   `INVALID_REQUEST` si `query` est absent, vide ou dépasse 60 caractères (contrat 1.1.0).
7. **Champs inconnus** dans les corps : ignorés.
8. **Mêmes routes, autres méthodes** : `/api/pantry` seul (sans `/ingredients`) reste en 405 pour
   POST/PUT/PATCH/DELETE.
9. **CORS** : origine `http://localhost:4200` autorisée pour GET, POST, PUT et DELETE (requête
   pré-vol incluse).

## Exemples du contrat à réutiliser

Fournis par la 006 (`contract/examples/`) : `ingredient-create-request-valid`,
`ingredient-update-request-valid`, `ingredient-with-id`, `error-ingredient-not-found`,
`error-ingredient-already-exists`, `error-invalid-request` et les invalides associés. Les tests de
contrôleur de cette feature s'appuient dessus plutôt que d'en dupliquer le contenu.
