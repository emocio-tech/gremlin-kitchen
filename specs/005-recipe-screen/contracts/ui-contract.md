# Contrat d'interface : écran de génération

## Interface HTTP consommée

Aucun nouveau contrat HTTP : l'écran consomme `POST /api/recipes/generate` tel que défini dans [contract/openapi.yaml](../../../contract/openapi.yaml) (opération `generateRecipes`). Corps de requête : `{}` (cf. `contract/examples/valid/generate-request-valid.json`).

| Réponse | Traitement par l'écran |
|---|---|
| 200 `GenerateRecipesResponse` conforme | état `success`, liste affichée |
| 200 avec `recipes` vide | erreur `GENERATION_IMPOSSIBLE` |
| 200 non conforme / JSON invalide | erreur `UNKNOWN` |
| 422 `GENERATION_IMPOSSIBLE` | message dédié |
| 502 `MODEL_RESPONSE_INVALID` | message dédié |
| 503 `SERVICE_UNAVAILABLE`, statut 0 (serveur arrêté), timeout | message « service indisponible » |
| autre statut / code inconnu | erreur `UNKNOWN` |

Toute évolution du contrat passe d'abord par `contract/CHANGELOG.md` (règle de gel). Cette feature n'en nécessite aucune.

## Contrat des composants

### `RecipeGenerationPanelComponent` (`app-recipe-generation-panel`, `features/recipes/components/recipe-generation-panel/`)

- Composant « dumb » : aucun service injecté.
- Entrées : `pantryStatus` (`'loading' | 'ready' | 'empty' | 'unavailable'`), `status` (`'idle' | 'loading' | 'success' | 'error'`), `recipes` (`Recipe[]`), `error` (`GenerationError | null`), toutes obligatoires.
- Sortie : `generateRequested` (émise au clic sur le bouton).
- Contenu : bouton « Générer des recettes », zone d'état, erreur, liste de cartes.

### Page `PantryComponent` (`features/pantry/pages/pantry/`)

- Injecte `RecipeGenerationStateService` (fourni dans ses `providers`), passe ses signals au panneau et appelle `generate()` sur `generateRequested`.

### `RecipeCardComponent` (`app-recipe-card`, `features/recipes/components/recipe-card/`)

- Entrée : `recipe` (`Recipe`, obligatoire). Aucune sortie, aucun état.

## Textes et éléments testables

| Élément | Texte / attribut |
|---|---|
| Bouton | « Générer des recettes » ; `disabled` si garde-manger non `ready` ou chargement |
| Chargement | « Génération en cours… » dans une zone `aria-live="polite"` |
| Garde-manger vide | « Votre garde-manger est vide : ajoutez des ingrédients pour générer des recettes. » |
| Garde-manger indisponible | « Le garde-manger n'a pas pu être chargé : impossible de générer des recettes. » |
| Erreur | message de [research.md](research.md) §3 dans un `role="alert"` |
| Carte | titre `<h3>`, « N couverts », « Préparation : X min », « Cuisson : Y min », `<ul>` d'ingrédients (« quantité unité nom »), `<ol>` d'étapes |

Les libellés d'unités (`g`, `kg`, `ml`, `l`, `tsp`, `tbsp`, `unit`) sont affichés tels que renvoyés par le contrat, sauf `unit` (affiché sans libellé : « 2 œufs ») et `tsp`/`tbsp` (« c. à café » / « c. à soupe »). À figer dans les tâches.
