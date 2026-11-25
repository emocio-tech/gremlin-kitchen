# Tasks: Socle front et navigation pour le jalon 48h

**Input**: documents de conception de `specs/010-front-foundation/` (`plan.md`, `spec.md`, `research.md`, `data-model.md`, `contracts/ui-contracts.md`, `quickstart.md`)

**Prérequis**: `plan.md`, `spec.md`. Constitution : [.specify/memory/constitution.md](../../.specify/memory/constitution.md).

**Tests**: inclus. La constitution (principe IV) exige qu'une règle de spec soit couverte par au moins un test, et SC-010 demande un test automatisé par comportement du socle. Dans chaque phase, le spec s'écrit avant l'implémentation et doit échouer d'abord.

**Organisation**: tâches regroupées par user story. Les briques communes à plusieurs stories (jeton d'adresse, gestion partagée des appels, composants partagés) sont en phase Fondations.

## Format: `[ID] [P?] [Story] Description`

- **[P]** : parallélisable (fichiers différents, aucune dépendance sur une tâche inachevée)
- **[Story]** : US1 à US5, correspond aux user stories de `spec.md`
- Tous les chemins sont relatifs à `frontend/` (code sous `src/app/`). Commandes de test : `ng test --watch=false [--include=<chemin>]` depuis `frontend/`.
- Rappels impératifs : composants « dumb », logique et HTTP dans des services, état par services à signals, aucune importation d'une feature dans une autre, identifiants en anglais, textes visibles en français, **aucun commit sans la permission explicite de l'utilisateur**.

---

## Phase 1 : Setup

**Purpose**: environnements de build (prévus par CLAUDE.md, absents aujourd'hui)

- [x] T001 Créer `src/environments/environment.ts` et `src/environments/environment.production.ts` (champ `apiBaseUrl`, valeur `http://localhost:8080` dans les deux ; cf. `Configuration d'environnement.apiBaseUrl` dans [data-model.md](data-model.md), sans `/` final) et ajouter `fileReplacements` (`environment.ts` → `environment.production.ts`) à la configuration `production` de `angular.json`. Vérifier avec `ng build`.

---

## Phase 2 : Fondations (bloquant pour toutes les stories)

**Purpose**: briques réutilisées par US1, US3, US4 et US5. Aucune story ne démarre avant la fin de cette phase.

**Checkpoint**: `ng test --watch=false --include=src/app/core/` et `--include=src/app/shared/` passent.

- [x] T002 [P] Écrire `src/app/core/config/api-base-url.spec.ts` : le jeton `API_BASE_URL` vaut `http://localhost:8080` par défaut (valeur de `environment.ts`) et peut être surchargé par `{ provide: API_BASE_URL, useValue }`.
- [x] T003 Implémenter `src/app/core/config/api-base-url.ts` : `InjectionToken<string>` `API_BASE_URL` dont la fabrique lit `environment.apiBaseUrl` (`Configuration d'environnement.apiBaseUrl`, [data-model.md](data-model.md)). Dépend de T001.
- [x] T004 [P] Écrire `src/app/core/api/api-error.spec.ts` couvrant le tableau de classement de `ApiError` ([data-model.md](data-model.md)) : HTTP 422/502/503 avec `code` connu → `CONTRACT` + `code` ; code connu avec statut incohérent → `UNEXPECTED` ; statut 0 → `UNREACHABLE` ; `TimeoutError` rxjs → `TIMEOUT` ; autre statut, corps non conforme, `code` inconnu, valeur non HTTP → `UNEXPECTED`.
- [x] T005 Implémenter `src/app/core/api/api-error.ts` : types `ApiError` (`ApiError.kind`, `ApiError.code`, [data-model.md](data-model.md)) et fonction `toApiError(error: unknown)`. Réutiliser `ApiErrorCode` de `src/app/core/contract/recipe.models.ts` ; s'inspirer de `toGenerationError` de `features/recipes/services/recipe-generation-api/recipe-generation-api.service.ts` sans le modifier. Rendre T004 vert.
- [x] T006 [P] Écrire `src/app/core/api/api-error-messages.spec.ts` : un message français non vide et distinct pour chacune des causes (3 codes du contrat, `UNREACHABLE`, `TIMEOUT`, `UNEXPECTED`) ; aucun message ne contient de détail technique (pas de code HTTP ni de nom de code du contrat) ; une surcharge fournie par la feature remplace le message commun.
- [x] T007 Implémenter `src/app/core/api/api-error-messages.ts` : table des messages communs (`Message d'erreur affiché`, [data-model.md](data-model.md)) et `messageFor(error, overrides?)`. Reprendre les textes des trois codes depuis `features/recipes/services/recipe-error-messages/recipe-error-messages.ts` sans l'importer ni le modifier ; ajouter les textes « service indisponible » (injoignable), « délai dépassé » et générique. Aucune règle métier de feature (FR-018). Dépend de T005.
- [x] T008 [P] Écrire `src/app/core/api/api-call.spec.ts` : états `idle → loading → success` et `loading → error` ; `data` conservé jusqu'au prochain succès ; `error` effacée dès `run()`/`retry()` ; `run()` ignoré pendant `loading` ; signaux exposés en lecture seule ; abonnement terminé à la destruction du contexte (`État d'un appel`, [data-model.md](data-model.md)).
- [x] T009 Implémenter `src/app/core/api/api-call.ts` : `createApiCall<T>(source)` (signaux privés exposés via `asReadonly()`, `takeUntilDestroyed`, erreurs converties par `toApiError`). Dépend de T005. Rendre T008 vert.
- [x] T010 [P] Écrire `src/app/shared/loading-indicator/loading-indicator.component.spec.ts` : affiche le `label` fourni, `role="status"`.
- [x] T011 [P] Implémenter `src/app/shared/loading-indicator/loading-indicator.component.{ts,html}` : composant autonome `OnPush`, entrée `label`, sans service injecté.
- [x] T012 [P] Écrire `src/app/shared/error-message/error-message.component.spec.ts` : affiche le `message`, `role="alert"`, bouton « Réessayer » qui émet `retry`.
- [x] T013 [P] Implémenter `src/app/shared/error-message/error-message.component.{ts,html}` : composant autonome `OnPush`, entrée `message`, sortie `retry`, sans service injecté. Reprendre le balisage actuel du garde-manger (`features/pantry/pages/pantry/pantry.component.html`, bloc d'erreur) pour le rendu.

---

## Phase 3 : User Story 1 — Naviguer entre Garde-manger, Profil et Recettes (P1) 🎯 MVP

**Goal**: coque commune (en-tête + navigation à trois destinations), Profil d'attente, page introuvable, échec de chargement de destination.

**Independent Test**: `ng serve`, cliquer chaque destination, vérifier écran, destination courante signalée, absence de rechargement, rechargement sur adresse profonde ([quickstart.md](quickstart.md) §2).

**Dépendance de livraison** : la destination « Recettes » est branchée par US5 (T036-T042). Jusqu'à là, son lien mène à la page introuvable. Les tests de la coque utilisent des routes de test, donc US1 reste testable seule.

- [x] T014 [P] [US1] Écrire `src/app/core/layout/destinations.spec.ts` : `DESTINATIONS` contient, dans l'ordre, « Garde-manger » (`pantry`), « Profil » (`profile`), « Recettes » (`recipes`) ; `health` n'y figure pas (`Destination.label`, `Destination.path`, [data-model.md](data-model.md)).
- [x] T015 [US1] Implémenter `src/app/core/layout/destinations.ts` : constante `DESTINATIONS` (`Destination.label`, `Destination.path`, [data-model.md](data-model.md)).
- [x] T016 [P] [US1] Écrire `src/app/core/layout/navigation-error.service.spec.ts` : `failedUrl` vaut `null` au départ, reçoit l'adresse sur erreur de navigation, est effacé au `NavigationStart` suivant (`Erreur de navigation`, [data-model.md](data-model.md)).
- [x] T017 [US1] Implémenter `src/app/core/layout/navigation-error.service.ts` : service `root` à signals (état privé, lecture seule, mutations par méthodes). Confirmer en Angular 22 le comportement de `withNavigationErrorHandler` ; repli : événements `NavigationError` du `Router` (research D6).
- [x] T018 [P] [US1] Écrire `src/app/core/layout/shell/shell.component.spec.ts` : en-tête avec le nom de l'application ; trois liens issus de `DESTINATIONS` ; `aria-current="page"` sur la destination courante ; navigation sans rechargement ; bloc d'erreur (`ErrorMessageComponent`) à la place du contenu quand `failedUrl` est défini, avec en-tête et navigation toujours présents ; « Réessayer » relance la navigation vers `failedUrl` et efface l'erreur (FR-001, FR-002, FR-008, FR-009).
- [x] T019 [US1] Implémenter `src/app/core/layout/shell/shell.component.{ts,html,css}` : `<header>`, `<nav aria-label="Navigation principale">` avec `routerLink`, `routerLinkActive`, `ariaCurrentWhenActive="page"`, `<router-outlet />` ; `flex-wrap`, cibles ≥ 44 px, focus visible conservé, jetons de `src/styles.css`. Pas de `<main>` dans la coque (les pages gardent le leur). Dépend de T013, T015, T017.
- [x] T020 [P] [US1] Écrire `src/app/features/profile/pages/profile/profile.component.spec.ts` : message d'attente en français, aucune erreur (FR-005).
- [x] T021 [P] [US1] Implémenter `src/app/features/profile/pages/profile/profile.component.{ts,html}` : page routable `OnPush` avec `<main>` et message « bientôt disponible ».
- [x] T022 [P] [US1] Écrire `src/app/features/not-found/pages/not-found/not-found.component.spec.ts` : message « page introuvable » en français et lien vers `/pantry` (FR-006).
- [x] T023 [P] [US1] Implémenter `src/app/features/not-found/pages/not-found/not-found.component.{ts,html}` : page routable `OnPush` avec `<main>`.
- [x] T024 [US1] Adapter `src/app/app.routes.spec.ts` : route parente `''` portant `ShellComponent` ; enfants `pantry`, `health`, `profile` en `loadComponent` (jamais `component:`) ; redirection `''` → `pantry` (`pathMatch: 'full'`) ; `**` → page introuvable. Conserver les trois assertions existantes (redirection, chargement à la demande de pantry et de health), seulement déplacées vers les enfants.
- [x] T025 [US1] Réécrire `src/app/app.routes.ts` pour rendre T024 vert (enfants lazy de la coque ; la route `recipes` est ajoutée en T042). Dépend de T019, T021, T023.
- [x] T026 [US1] Modifier `src/app/app.config.ts` : ajouter `withNavigationErrorHandler` (ou le repli décidé en T017) à `provideRouter`, branché sur `NavigationErrorService`.

**Checkpoint**: coque, Profil, introuvable et erreur de chargement testés ; navigation manuelle Garde-manger ↔ Profil fonctionnelle.

---

## Phase 4 : User Story 2 — Retrouver l'existant intact (P1)

**Goal**: garde-manger lecture seule et écran de santé fonctionnent dans la coque ; suite existante verte.

**Independent Test**: suite complète + parcours manuel du garde-manger et de `/health` ([quickstart.md](quickstart.md) §3).

- [x] T027 [US2] Écrire `src/app/app.integration.spec.ts` (avec `RouterTestingHarness`, `provideHttpClientTesting`) : `/pantry` et `/health` s'affichent dans la coque avec leurs états actuels (liste, vide, erreur avec nouvel essai, santé UP/DOWN) ; `/` ouvre le garde-manger (FR-004, FR-007).
- [x] T028 [US2] Lancer `ng test --watch=false` et consigner à la fin de ce fichier (section « Journal des tests ajustés ») tout test existant modifié, avec la raison ; aucun test supprimé ni assertion affaiblie (FR-022, SC-005). Dépend de T025 et T026.

**Checkpoint**: suite complète verte, aucun test affaibli.

---

## Phase 5 : User Story 3 — Changer d'environnement sans toucher aux features (P1)

**Goal**: plus aucune adresse de serveur en dur ; les trois services utilisent `API_BASE_URL`.

**Independent Test**: [quickstart.md](quickstart.md) §4 (changer `apiBaseUrl`, vérifier les appels ; `grep` vide).

- [x] T029 [P] [US3] Adapter `src/app/features/pantry/services/pantry-api/pantry-api.service.ts` et son spec : remplacer `PANTRY_URL` par `PANTRY_PATH = '/api/pantry'` et l'URL par `` `${inject(API_BASE_URL)}${PANTRY_PATH}` `` ; le spec attend `base + PANTRY_PATH` (même requête qu'avant) et ajoute un cas avec `API_BASE_URL` surchargé. Dépend de T003.
- [x] T030 [P] [US3] Idem pour `src/app/core/health/health-api.service.ts` et son spec (`HEALTH_CHECK_URL` → `HEALTH_CHECK_PATH = '/api/health'`).
- [x] T031 [P] [US3] Idem pour `src/app/features/recipes/services/recipe-generation-api/recipe-generation-api.service.ts` et son spec (`GENERATE_RECIPES_URL` → `GENERATE_RECIPES_PATH = '/api/recipes/generate'`). Adapter aussi les imports de `GENERATE_RECIPES_URL` dans `src/app/features/pantry/pages/pantry/pantry.component.spec.ts` (ajustement de type uniquement ; ces tests migrent ensuite en T034).
- [x] T032 [US3] Vérifier `grep -rn "localhost:8080" src/app --include=*.ts --exclude=*.spec.ts` : aucun résultat (FR-011, SC-003).

**Checkpoint**: trois services pilotés par la configuration, suite verte.

---

## Phase 6 : User Story 4 — Chargement et erreurs cohérents partout (P2)

**Goal**: le garde-manger adopte la gestion partagée sans changement visible.

**Independent Test**: simuler succès, lenteur, injoignable, délai dépassé, réponse inattendue sur le garde-manger ; messages et « Réessayer » conformes ([quickstart.md](quickstart.md) §5).

- [x] T033 [US4] Étendre `src/app/features/pantry/services/pantry-state/pantry-state.service.spec.ts` (sans toucher aux tests existants) : injoignable, délai dépassé et réponse inattendue aboutissent au statut `'error'` ; `retry()` repasse en `'loading'` et efface l'erreur.
- [x] T034 [US4] Faire adopter `createApiCall` à `src/app/features/pantry/services/pantry-state/pantry-state.service.ts` en conservant l'API publique (`status` à 3 valeurs `'loading' | 'loaded' | 'error'`, `sortedIngredients`, `count`, `isEmpty`, `retry`). Dépend de T009.
- [x] T035 [US4] Remplacer dans `src/app/features/pantry/pages/pantry/pantry.component.html` les blocs de chargement et d'erreur par `LoadingIndicatorComponent` et `ErrorMessageComponent`, avec le message actuel « Impossible de charger votre garde-manger. » et le libellé actuel de chargement (comportement visible identique, FR-017). Si un test existant cible une classe CSS du bloc, ajuster seulement le sélecteur et le consigner dans le journal (T028). Dépend de T011, T013, T034.

**Checkpoint**: `pantry.component.readonly.spec.ts`, `pantry.component.spec.ts` (hors génération) et `pantry-state.service.spec.ts` verts.

---

## Phase 7 : User Story 5 — Intégrer l'écran de génération dans la coque (P2)

**Goal**: le panneau de 005 migre vers « Recettes », qui relit le garde-manger à chaque ouverture ; le garde-manger redevient lecture seule.

**Independent Test**: ouvrir « Recettes », générer (réponse simulée conforme), vérifier le comportement 005 inchangé ; Garde-manger sans panneau ([quickstart.md](quickstart.md) §3).

- [x] T036 [P] [US5] Écrire `src/app/features/recipes/services/recipes-pantry/recipes-pantry.service.spec.ts` : lit `GET <API_BASE_URL>/api/pantry`, expose l'état de l'appel ; garde-manger vide détecté ; erreurs classées via `toApiError`. Type local minimal (`{ ingredients: readonly unknown[] }`), sans importer `features/pantry/` (research D7).
- [x] T037 [US5] Implémenter `src/app/features/recipes/services/recipes-pantry/recipes-pantry.service.ts` : service `@Injectable()` (fourni par la page), `createApiCall`, `API_BASE_URL`, timeout comparable à celui du garde-manger. Dépend de T003, T009.
- [x] T038 [P] [US5] Écrire `src/app/features/recipes/pages/recipes/recipes.component.spec.ts` : y **déplacer** les tests de génération de `features/pantry/pages/pantry/pantry.component.spec.ts` (chargement, double clic ignoré, liste, erreurs, relance, désactivation si garde-manger vide ou indisponible) sans changer leurs assertions ; ajouter : le garde-manger est relu à chaque nouvelle ouverture de l'écran (FR-026) et pas en direct pendant l'affichage (US5 scénario 5).
- [x] T039 [US5] Implémenter `src/app/features/recipes/pages/recipes/recipes.component.{ts,html,css}` : page routable `OnPush`, `<main>`, providers **au niveau du composant** (`RecipeGenerationApiService`, `RecipeGenerationStateService`, `RecipesPantryService`), `PantryAvailability` dérivé avec la même table que `PantryComponent` (code déplacé), `RecipeGenerationPanelComponent` inchangé. Dépend de T037.
- [x] T040 [P] [US5] Créer `src/app/features/recipes/recipes.routes.ts` (route `''` → `RecipesComponent` en `loadComponent`).
- [x] T041 [US5] Retirer le panneau de génération de `src/app/features/pantry/pages/pantry/pantry.component.{ts,html}` (imports, providers, `generationState`, `pantryAvailability`, `generateRecipes`) et les tests de génération de `pantry.component.spec.ts` (déplacés en T038, pas supprimés) ; ajouter une assertion « plus de bouton Générer » dans `pantry.component.readonly.spec.ts` ou `pantry.component.spec.ts` (FR-020). Dépend de T038 et T039.
- [x] T042 [US5] Ajouter la route `recipes` (`loadChildren` vers `recipes.routes.ts`) dans `src/app/app.routes.ts` et sa couverture dans `src/app/app.routes.spec.ts` (chargement à la demande). Dépend de T040.

**Checkpoint**: parcours « générer depuis Recettes » complet ; les trois destinations sont atteignables.

---

## Phase 8 : Finition et vérifications transverses

- [x] T043 [P] Vérifier l'arborescence (FR-023) : aucune importation d'une feature dans une autre (`grep -rn "features/pantry" src/app/features/recipes`, et l'inverse, doivent être vides), `core/` non importé depuis les features autrement que pour ses services et jetons, composants de `shared/` sans service injecté.
- [x] T044 [P] Vérifier `git diff --stat -- contract backend` : vide (FR-025).
- [x] T045 Lancer `ng test --watch=false` (suite complète) et `ng build` (AOT, budgets, remplacement d'environnement) : tout passe (SC-005).
- [x] T046 Dérouler [quickstart.md](quickstart.md) §2 à §5 à la main, dont 320 px et clavier (SC-006 à SC-009) ; consigner les écarts.
- [x] T047 Compléter le « Journal des tests ajustés » ci-dessous et demander à l'utilisateur la permission avant tout commit.

---

## Dépendances et ordre d'exécution

- **Setup (T001)** → **Fondations (T002-T013)** → stories.
- Dans les Fondations : T003 dépend de T001 ; T005 → T007, T009 ; les groupes spec/implémentation (T002-T013) sont parallélisables entre eux (hors dépendances citées).
- **US1** (T014-T026) : T019 dépend de T013, T015, T017 ; T025 de T019, T021, T023. **US2** (T027-T028) dépend de US1. **US3** (T029-T032) dépend de T003 seulement, parallélisable avec US1. **US4** (T033-T035) dépend de T009, T011, T013. **US5** (T036-T042) dépend de T003, T009 ; T042 touche `app.routes.ts` après T025 ; T041 après T038-T039.
- `src/app/app.routes.ts` et `app.routes.spec.ts` sont touchés par T024-T025 puis T042 : ne pas les paralléliser.
- Ordre recommandé pour un seul développeur : T001 → Fondations → US1 → US3 → US4 → US5 → US2 (vérification globale) → Finition.

## Opportunités de parallélisme

- Fondations : couples spec/implémentation T002-T003, T004-T005, T008-T009, T010-T011, T012-T013 en parallèle, puis T006-T007.
- US1 : T014/T016/T018/T020/T022 (specs) en parallèle ; Profil et introuvable (T020-T023) en parallèle de la coque.
- US3 : T029, T030, T031 en parallèle.
- Équipe de 3 après les Fondations : A → US1 + US2, B → US3 + US4, C → US5 (ne pas toucher `app.routes.*` en même temps ; fusionner T042 après T025).

## Stratégie de livraison

- **MVP** : Setup + Fondations + US1 (coque navigable, Profil, introuvable), puis US5 pour activer « Recettes ».
- Incrément suivant : US3 (configuration), US4 (garde-manger partagé), US2 en vérification globale.
- Le socle doit être livré **avant** 006 à 009 (ordre 010 → 006 → 007/008/009).

## Notes

- Point de suivi pour la spec 006 : `contract/README.md` dit que l'interface « affiche `message` » ; le front rédige ses messages d'après `code` et n'affiche pas `message` (research D3). Aucune modification de `contract/` dans cette feature.
- Choix visuels minimaux (jetons existants), conformément à la décision de ne pas définir de design détaillé.
- La page `/health` garde son `<h1>Gremlin Kitchen`, qui double le nom de l'en-tête : laissé tel quel (non-régression).

## Journal des tests ajustés (T028, T047)

Aucun test supprimé. Une seule assertion retirée, justifiée par la migration (voir ligne 4).

| Test | Modification | Raison |
|---|---|---|
| `pantry-api.service.spec.ts`, `health-api.service.spec.ts`, `recipe-generation-api.service.spec.ts` | `*_URL` → `base + *_PATH` (même requête attendue) ; 1 cas ajouté par spec avec `API_BASE_URL` surchargé | adresse configurable (T029-T031) |
| `app.routes.spec.ts` | assertions existantes (redirection racine, chargement à la demande de pantry et de health) déplacées vers les routes enfants de la coque ; ajouts profile, recipes, introuvable, coque | coque (T024, T042) |
| `pantry.component.spec.ts` : 7 tests du `describe('recipe generation')` | déplacés dans `recipes.component.spec.ts`, mêmes noms et mêmes assertions ; montage de `RecipesComponent`, garde-manger fourni par un `GET /api/pantry` simulé au lieu du faux service d'état | migration du panneau (T038, T041) |
| `should display the generate button below the pantry table` | renommé `should display the generate button` dans `recipes.component.spec.ts` ; **assertion de position retirée** (`compareDocumentPosition`, « sous le tableau ») car l'écran Recettes n'a plus de tableau ; ajout d'une assertion sur le `<h1>` « Recettes » | seule assertion supprimée : sa condition n'existe plus après la migration (FR-019, FR-020) |
| `pantry.component.spec.ts` | test ajouté : plus de panneau ni de bouton de génération (FR-020) ; imports devenus inutiles retirés | migration (T041) |
| `pantry.component.readonly.spec.ts` | inchangé ; son filtre `closest('app-recipe-generation-panel')` est désormais sans effet | laissé pour ne pas toucher un test existant |
| `pantry-state.service.spec.ts` | 6 tests existants inchangés ; 4 tests ajoutés (injoignable, délai dépassé, réponse inattendue, retry) | T033 |
