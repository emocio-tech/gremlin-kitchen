---

description: "Liste de tâches de la feature 005 : écran de génération de recettes"
---

# Tasks: Écran de génération de recettes

**Input**: documents de conception dans `/specs/005-recipe-screen/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/ui-contract.md, quickstart.md

**Tests**: obligatoires (SC-006, principe IV de la constitution) : tests unitaires Vitest (`ng test`) avec `HttpTestingController`, exemples de `contract/examples/valid/` et `invalid/` comme fixtures. Jamais de vrai back ni de vrai LLM. Chaque test est écrit avant son implémentation et doit d'abord échouer.

**Organization**: tâches groupées par user story. Frontend uniquement, aucune modification du back ni du contrat.

## Format: `[ID] [P?] [Story] Description`

- **[P]** : parallélisable (fichiers différents, pas de dépendance non terminée)
- **[Story]** : US1, US2, US3 (phases de user story uniquement)

## Path Conventions

Tous les chemins sont relatifs à la racine du dépôt ; code sous `frontend/src/app/`. Commandes de test depuis `frontend/` : `ng test --watch=false --include=<chemin du spec>`.

## ⚠️ Écarts entre plan.md et le code existant (à lire avant d'implémenter)

Le plan a été rédigé avant la feature 003 mergée. Constats sur le dépôt actuel, qui orientent les tâches ci-dessous :

1. **Page hôte** : la « page principale » (route `''` → `pantry`) est `PantryComponent` (`features/pantry/pages/pantry/`). `HomeComponent` n'est plus que la page d'état serveur (route `health`). Le panneau de génération est donc intégré dans **`PantryComponent`** (« sous le garde-manger », FR-001) et **`HomeComponent` n'est pas déplacé ni modifié**. Les mentions de `HomeComponent` dans plan.md et `ui-contract.md` sont à lire comme `PantryComponent`.
2. **Statut du garde-manger** (research §10, « point ouvert pour 003 ») : `PantryStateService.status` existe (`'loading' | 'loaded' | 'error'`) ainsi que `isEmpty`. Le `PantryStatus` du composant (`'loading' | 'ready' | 'empty' | 'unavailable'`) est dérivé dans la page ; aucun changement du service 003. Pour éviter le conflit de nom avec le type `PantryStatus` existant de `pantry.model.ts`, le type d'entrée du panneau est nommé `PantryAvailability`.
3. **Réutilisation** : `Unit` existe dans `features/pantry/models/pantry/pantry.model.ts` et `IngredientQuantityPipe` dans `features/pantry/pipes/ingredient-quantity/` (formate déjà « 1,5 kg », « c. à café », `unit` sans libellé). Ils sont réutilisés (ré-export de `Unit` depuis le miroir du contrat) ; pas de second formateur d'unités.
4. **Contrat** : `core/contract/` ne contient que `contract-examples.spec.ts` ; `recipe.models.ts` est à créer.

## Phase 1: Setup

**Purpose**: structure et types partagés

- [ ] T001 Créer `frontend/src/app/core/contract/recipe.models.ts` : types `Ingredient`, `Recipe`, `GenerateRecipesResponse`, `ApiErrorCode`, `GenerationError` (= `ApiErrorCode | 'UNKNOWN'`), `GenerationStatus` (`'idle' | 'loading' | 'success' | 'error'`) selon [data-model.md](data-model.md) ; `Unit` ré-exporté depuis `features/pantry/models/pantry/pantry.model.ts` (pas de redéfinition) ; champs `readonly` comme `pantry.model.ts`
- [ ] T002 [P] Créer l'arborescence `frontend/src/app/features/recipes/{components,services}/` (dossiers créés avec les fichiers des tâches suivantes ; pas de `pages/`, la feature n'a aucune page routable)

---

## Phase 2: Foundational (bloque toutes les user stories)

**Purpose**: couche d'appel HTTP et table de messages, communes à US1, US2 et US3

**⚠️ CRITICAL**: aucune user story avant la fin de cette phase

- [ ] T003 [P] Écrire les tests (rouges) de `RecipeGenerationApiService` dans `frontend/src/app/features/recipes/services/recipe-generation-api/recipe-generation-api.service.spec.ts` avec `HttpTestingController` : `POST` sur `GENERATE_RECIPES_URL` avec corps `{}` (cf. `contract/examples/valid/generate-request-valid.json`) ; 200 `generate-response-multiple-recipes.json` → recettes ; 200 `recipes` vide → `GENERATION_IMPOSSIBLE` ; 200 non conforme (`recipe-missing-required-field.json`, `recipe-wrong-type.json`) et corps non JSON → `UNKNOWN` ; 422/502/503 avec les 3 `error-*.json` valides → code correspondant ; 503 sans corps valide, statut 0 et timeout → `SERVICE_UNAVAILABLE` ; autre statut ou `error-unknown-code.json` → `UNKNOWN` (research §4, §8)
- [ ] T004 Implémenter `frontend/src/app/features/recipes/services/recipe-generation-api/recipe-generation-api.service.ts` : service HTTP (fourni par le service d'état/la page, pas `root`), constantes exportées `GENERATE_RECIPES_URL = 'http://localhost:8080/api/recipes/generate'` (comme `HEALTH_CHECK_URL`, research §9) et `GENERATE_TIMEOUT_MS = 120000` (research §8, à confirmer avec l'équipe), garde de type légère de la forme de réponse (research §5, `Recipe.*` et `Ingredient.*` de [data-model.md](data-model.md)), mapping HTTP → `GenerationError` (research §4) ; le `message` du back n'est jamais propagé. Dépend de T001, T003
- [ ] T005 [P] Écrire les tests (rouges) de la table de messages dans `frontend/src/app/features/recipes/services/recipe-error-messages/recipe-error-messages.spec.ts` : 4 textes distincts, en français, indexés par `GenerationError` (research §3, FR-012, SC-005)
- [ ] T006 [P] Implémenter `frontend/src/app/features/recipes/services/recipe-error-messages/recipe-error-messages.ts` : `Record<GenerationError, string>` avec les textes exacts de [research.md](research.md) §3. Dépend de T001, T005

**Checkpoint**: appel HTTP et messages testés ; les user stories peuvent commencer

---

## Phase 3: User Story 1 - Générer et lire des recettes en un clic (Priority: P1) 🎯 MVP

**Goal**: bouton sous le garde-manger ; un clic affiche la liste de cartes complètes ; relancer remplace la liste (FR-001, FR-002, FR-004, FR-005, FR-009, FR-012).

**Independent Test**: ouvrir `/pantry`, cliquer sur « Générer des recettes » avec une réponse simulée (`generate-response-multiple-recipes.json`) et vérifier que tous les champs de chaque recette sont à l'écran, puis qu'un second clic remplace la liste.

### Tests for User Story 1 (écrire d'abord, doivent échouer)

- [ ] T007 [P] [US1] Tests de `RecipeCardComponent` dans `frontend/src/app/features/recipes/components/recipe-card/recipe-card.component.spec.ts` : `<h3>` titre, « N couverts », « Préparation : X min », « Cuisson : Y min », `<ul>` d'ingrédients (« quantité unité nom », ex. « 2 œufs », « 1 c. à café … »), `<ol>` d'étapes dans l'ordre ; titre long et nombreuses étapes sans casser le rendu ; fixture issue de `contract/examples/valid/generate-response-multiple-recipes.json` (FR-004, SC-003)
- [ ] T008 [P] [US1] Tests de `RecipeGenerationStateService` (succès uniquement) dans `frontend/src/app/features/recipes/services/recipe-generation-state/recipe-generation-state.service.spec.ts` : état initial `idle` / `recipes` vide / `error` null ; `generate()` → `loading` puis `success` avec les recettes ; seconde génération réussie remplace `recipes` (FR-005) ; signaux exposés en lecture seule
- [ ] T009 [P] [US1] Tests du panneau (états prêt et succès) dans `frontend/src/app/features/recipes/components/recipe-generation-panel/recipe-generation-panel.component.spec.ts` : bouton « Générer des recettes » actif si `pantryStatus='ready'` et `status='idle'` ; clic émet `generateRequested` ; en `success`, une `app-recipe-card` par recette (FR-001, FR-008)
- [ ] T010 [P] [US1] Tests d'intégration de la page dans `frontend/src/app/features/pantry/pages/pantry/pantry.component.spec.ts` (compléter l'existant) : le panneau apparaît sous le tableau du garde-manger ; clic → un `POST` ; la réponse simulée s'affiche (FR-002, SC-001)

### Implementation for User Story 1

- [ ] T011 [P] [US1] Implémenter `frontend/src/app/features/recipes/components/recipe-card/recipe-card.component.{ts,html}` (+ `.css` si besoin) : composant « dumb » `app-recipe-card`, `recipe = input.required<Recipe>()`, `OnPush`, ingrédients rendus avec `IngredientQuantityPipe` (réutilisé, cf. écart 3 ; son paramètre accepte un `Ingredient` du contrat, structurellement identique à `PantryIngredient`) ; textes français ; mise en page tolérante aux longs titres / petits écrans. Dépend de T001, T007
- [ ] T012 [US1] Implémenter `frontend/src/app/features/recipes/services/recipe-generation-state/recipe-generation-state.service.ts` : signaux privés `status`, `recipes`, `error` exposés via `asReadonly()`, `computed isLoading`, méthode `generate()` appelant `RecipeGenerationApiService` (transitions de [data-model.md](data-model.md), chemin succès) ; fourni au niveau de la page, pas `root`. Dépend de T004, T008
- [ ] T013 [US1] Implémenter `frontend/src/app/features/recipes/components/recipe-generation-panel/recipe-generation-panel.component.{ts,html}` : `app-recipe-generation-panel`, entrées obligatoires `pantryStatus` (`PantryAvailability` = `'loading' | 'ready' | 'empty' | 'unavailable'`, type exporté par le composant), `status`, `recipes`, `error`, sortie `generateRequested` ; `<button type="button">` « Générer des recettes » + `@for` de `app-recipe-card` (track par index ou titre) ; composant sans service. Dépend de T011, T009
- [ ] T014 [US1] Intégrer le panneau dans `frontend/src/app/features/pantry/pages/pantry/pantry.component.{ts,html}` : fournir `RecipeGenerationStateService` (et l'API) dans `providers`, dériver `pantryAvailability` (`loading`→`loading`, `error`→`unavailable`, `loaded`+`isEmpty`→`empty`, sinon `ready`) depuis `PantryStateService`, afficher `<app-recipe-generation-panel>` sous le garde-manger (dans `<main>`, hors du `@switch`), relier `generateRequested` à `generate()`. Ne pas toucher `home.component.*` ni `app.routes.ts`. Dépend de T012, T013, T010

**Checkpoint**: US1 démontrable seule : un clic produit des cartes complètes, relancer remplace la liste

---

## Phase 4: User Story 2 - Chargement visible, pas de double génération (Priority: P1)

**Goal**: indicateur de chargement, bouton désactivé, un seul appel même en double clic ; bouton désactivé avec explication si garde-manger vide ou indisponible (FR-003, FR-007, FR-008, FR-011, SC-002, SC-004).

**Independent Test**: déclencher une génération dont la réponse est retenue (`HttpTestingController` non flushé) et vérifier indicateur + bouton désactivé + un seul `POST` après deux clics ; vérifier les textes pour garde-manger vide/indisponible.

### Tests for User Story 2

- [ ] T015 [P] [US2] Compléter `recipe-generation-state.service.spec.ts` : `generate()` pendant `loading` est un no-op (un seul `POST` pour deux appels successifs, SC-004) ; `isLoading` vrai pendant l'attente, faux après succès ou échec ; abandon (destruction du contexte d'injection/`DestroyRef`) annule la requête sans passer en `error` (research §6, §7)
- [ ] T016 [P] [US2] Compléter `recipe-generation-panel.component.spec.ts` : en `loading`, texte « Génération en cours… » dans une zone `aria-live="polite"`, bouton `disabled` et `aria-busy="true"` ; `pantryStatus='empty'` → bouton désactivé + « Votre garde-manger est vide : ajoutez des ingrédients pour générer des recettes. » ; `'unavailable'` → bouton désactivé + « Le garde-manger n'a pas pu être chargé : impossible de générer des recettes. » ; `'loading'` du garde-manger → bouton désactivé ; bouton atteignable et activable au clavier (FR-007, FR-011, [ui-contract.md](contracts/ui-contract.md) « Textes et éléments testables »)
- [ ] T017 [P] [US2] Compléter `pantry.component.spec.ts` : mapping `PantryStateService` → `pantryAvailability` (garde-manger vide → bouton désactivé ; erreur de chargement → bouton désactivé et message) ; double clic rapide → un seul `POST` (SC-004)

### Implementation for User Story 2

- [ ] T018 [US2] Dans `recipe-generation-state.service.ts` : garde anti double appel (`generate()` ignoré si `status() === 'loading'`), annulation de la souscription à la destruction (`takeUntilDestroyed`/`DestroyRef`), timeout via `GENERATE_TIMEOUT_MS`. Dépend de T012, T015
- [ ] T019 [US2] Dans `recipe-generation-panel.component.{ts,html}` : zone d'état `aria-live="polite"` avec « Génération en cours… », `[disabled]` et `[attr.aria-busy]` du bouton selon `pantryStatus !== 'ready' || status === 'loading'`, messages garde-manger vide / indisponible, distinction visuelle des 4 états (classes CSS modificatrices, FR-008). Dépend de T013, T016
- [ ] T020 [US2] Vérifier dans `pantry.component.ts` que la dérivation `pantryAvailability` correspond à T017 et l'ajuster si besoin. Dépend de T014, T017, T018, T019

**Checkpoint**: US1 et US2 fonctionnent ensemble, sans double appel

---

## Phase 5: User Story 3 - Comprendre un échec et réessayer (Priority: P2)

**Goal**: message français propre à la cause, sans détail technique ; réessai en un clic ; liste précédente conservée (FR-006, FR-010, SC-005, research §1).

**Independent Test**: simuler 422, 502, 503, statut 0, 200 vide et 200 non conforme ; vérifier les messages distincts dans un `role="alert"` et que le bouton relance une génération.

### Tests for User Story 3

- [ ] T021 [P] [US3] Compléter `recipe-generation-state.service.spec.ts` : échec → `status='error'`, `error` = code attendu pour chacun des 3 codes, `UNKNOWN` pour réponse non conforme (`contract/examples/invalid/`) ; `recipes` précédentes conservées après échec ; `generate()` depuis `error` repasse en `loading` et remet `error` à `null` ; serveur arrêté (statut 0) → `SERVICE_UNAVAILABLE`
- [ ] T022 [P] [US3] Compléter `recipe-generation-panel.component.spec.ts` : en `error`, message de la table (T006) dans un élément `role="alert"`, distinct pour chaque code et pour `UNKNOWN`, aucun détail technique ; bouton redevenu actif ; recettes déjà présentes toujours affichées sous l'erreur ; l'erreur disparaît au clic suivant (FR-006, FR-010, FR-012)
- [ ] T023 [P] [US3] Test de bout en bout de la page dans `pantry.component.spec.ts` : réponse 503 puis réessai réussi (message effacé, recettes affichées) ; réponse non conforme → message générique sans exception levée

### Implementation for User Story 3

- [ ] T024 [US3] Dans `recipe-generation-state.service.ts` : chemin d'échec (`status='error'`, `error` renseignée, `recipes` conservées, `error` remise à `null` au démarrage d'une nouvelle génération). Dépend de T018, T021
- [ ] T025 [US3] Dans `recipe-generation-panel.component.{ts,html}` : bloc `role="alert"` affichant `RECIPE_ERROR_MESSAGES[error()]` (T006) au-dessus de la liste conservée ; le panneau ne lit jamais `ApiError.message`. Dépend de T006, T019, T022
- [ ] T026 [US3] Vérifier que l'intégration `pantry.component.html` transmet bien `error` et `recipes` au panneau et que T023 passe. Dépend de T020, T024, T025

**Checkpoint**: les 3 stories sont fonctionnelles et indépendamment testables

---

## Phase 6: Polish & Cross-Cutting Concerns

- [ ] T027 [P] Revue des textes affichés : tout en français (FR-012) et libellés/ARIA conformes à [research.md](research.md) §11 dans `features/recipes/components/**`
- [ ] T028 [P] Vérifier la lisibilité sur petit écran (cartes, titres longs) dans `recipe-card.component.css` / `recipe-generation-panel.component.css` (edge cases de la spec)
- [ ] T029 Lancer la suite complète `ng test --watch=false` depuis `frontend/` (dont `core/contract/contract-examples.spec.ts` inchangé) et `ng build` ; corriger toute régression (notamment les specs existantes de `pantry.component`)
- [ ] T030 Dérouler [quickstart.md](quickstart.md) §2 (démo bout en bout, SC-007) avec le back local, back arrêté inclus
- [ ] T031 Mettre à jour [plan.md](plan.md) et [contracts/ui-contract.md](contracts/ui-contract.md) pour remplacer `HomeComponent` par `PantryComponent` (cf. écarts) et mettre à jour `CLAUDE.md` si une nouvelle commande ou convention le justifie

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (1)** : aucune dépendance
- **Foundational (2)** : dépend de T001 ; bloque les user stories
- **US1 (3)** : dépend de la phase 2
- **US2 (4)** : dépend de US1 (elle complète le service d'état, le panneau et la page créés par US1)
- **US3 (5)** : dépend de US2 (mêmes fichiers : service d'état et panneau)
- **Polish (6)** : dépend de toutes les stories

### Dans chaque story

Tests (échouent d'abord) → service → composants → intégration page. US2 et US3 modifient les mêmes fichiers que US1 : les stories sont donc livrées dans l'ordre P1 → P1 → P2, pas en parallèle.

### Parallel Opportunities

- Phase 2 : T003 ∥ T005 ; T006 ∥ T004
- US1 : T007, T008, T009, T010 (tests) en parallèle ; T011 ∥ T012 (fichiers distincts)
- US2 : T015, T016, T017 en parallèle
- US3 : T021, T022, T023 en parallèle
- Polish : T027 ∥ T028

### Exemple parallèle : US1

```text
Task: "Tests RecipeCardComponent  → recipe-card.component.spec.ts"
Task: "Tests RecipeGenerationStateService → recipe-generation-state.service.spec.ts"
Task: "Tests du panneau → recipe-generation-panel.component.spec.ts"
Task: "Tests d'intégration de la page → pantry.component.spec.ts"
```

---

## Implementation Strategy

### MVP d'abord (US1)

1. Phases 1 et 2
2. Phase 3 (US1) → **valider** : clic → cartes complètes, relance remplace la liste
3. Démo possible dès ici (sans chargement ni erreurs gérés : US2 est P1 et doit suivre immédiatement pour un MVP1 présentable)

### Livraison incrémentale

1. Setup + Foundational → couche HTTP et messages prêts
2. US1 → démo « un clic = des recettes »
3. US2 → UX d'attente fiable, pas de double génération
4. US3 → échecs compréhensibles et réessai
5. Polish → démo SC-007

## Notes

- Ne jamais commiter sans permission explicite de l'utilisateur (CLAUDE.md).
- Commandes de test : toujours `ng test --watch=false --include=...` (pas `npx vitest`).
- Aucun test ne doit appeler un vrai back ni un vrai LLM.
- Pas de contrainte de longueur/borne métier revérifiée côté UI (FR-009) : seule la forme est contrôlée (research §5).
- Valeur de `GENERATE_TIMEOUT_MS` (120 s) à confirmer avec l'équipe (research §8).
