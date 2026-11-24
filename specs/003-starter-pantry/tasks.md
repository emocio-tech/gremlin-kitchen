---

description: "Liste de tâches de la feature 003 : garde-manger de départ affiché"
---

# Tasks: Garde-manger de départ affiché

**Input**: documents de conception dans `specs/003-starter-pantry/` (plan.md, spec.md, research.md, data-model.md, contracts/pantry-read.md, quickstart.md)

**Prerequisites**: plan.md, spec.md ; feature 002 (contrat) fusionnée dans `main` (PR #7), contrat gelé en 1.0.0 (voir T001)

**Tests**: inclus. La constitution (principe IV) impose qu'une règle de spec soit couverte par au moins un test ; chaque test est écrit avant le code qu'il vérifie et doit d'abord échouer. Aucun LLM n'est concerné par cette feature.

**Organization**: tâches regroupées par user story. US2 (le jeu de données) précède US1 (lecture et affichage) parce qu'US1 a besoin des données pour être démontrée ; ses tâches front peuvent toutefois avancer en parallèle d'US2.

## Format: `[ID] [P?] [Story] Description`

- **[P]** : parallélisable (fichiers différents, sans dépendance non terminée)
- **[Story]** : US1, US2 ou US3 (voir spec.md)
- Les contraintes de champs sont citées par renvoi à `data-model.md` (`Entité.champ`) ; elles ne sont pas recopiées.

## Path Conventions

- Back : `backend/src/main/java/com/gremlinkitchen/backend/pantry/`, `backend/src/main/resources/`, `backend/src/test/java/com/gremlinkitchen/backend/pantry/`
- Front : `frontend/src/app/features/pantry/`, `frontend/src/app/`, `frontend/src/styles.css`

---

## Phase 1: Setup

**Purpose**: vérifier les prérequis avant d'écrire du code

- [ ] T001 Vérifier que `contract/openapi.yaml` (opération `getPantry`, schémas `Pantry`, `Ingredient`, `Unit`) est toujours en `info.version` 1.0.0, sans nouvelle entrée dans `contract/CHANGELOG.md` depuis la fusion de la 002 (PR #7) ; sinon reporter l'écart dans `specs/003-starter-pantry/contracts/pantry-read.md` et prévenir l'équipe avant de coder
- [ ] T002 Faire vérifier ou compléter par un membre de l'équipe (les agents n'ont pas le droit de lire ce fichier) `backend/src/main/resources/application.properties` : ajouter `spring.jpa.defer-datasource-initialization=true` (et `spring.sql.init.mode=always` si la base H2 est en mode fichier), confirmer le mode de la base H2 et la valeur de `ddl-auto` (voir `research.md` §3)

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: stockage et types partagés par toutes les user stories

**⚠️ CRITICAL**: aucune user story ne peut commencer avant la fin de cette phase

- [ ] T003 [P] Écrire `UnitTest` dans `backend/src/test/java/com/gremlinkitchen/backend/pantry/UnitTest.java` : chaque valeur de l'enum `Unit` se sérialise et se désérialise en minuscules (`g`, `kg`, `ml`, `l`, `tsp`, `tbsp`, `unit`) ; une valeur inconnue est refusée (Jackson 3, package `tools.jackson`)
- [ ] T004 [P] Écrire `PantryIngredientConstraintsTest` dans `backend/src/test/java/com/gremlinkitchen/backend/pantry/PantryIngredientConstraintsTest.java` (`@DataJpaTest`) : insertion refusée pour un `name` en double, une `quantity` ≤ 0, et une `unit` ou un `name` absents, selon `data-model.md` `PantryIngredient.name`, `PantryIngredient.quantity`, `PantryIngredient.unit`
- [ ] T005 Créer l'enum `Unit` dans `backend/src/main/java/com/gremlinkitchen/backend/pantry/Unit.java` : valeurs `G, KG, ML, L, TSP, TBSP, UNIT` sérialisées en minuscules, selon `data-model.md` §Entités (« Unit ») (fait passer T003)
- [ ] T006 Créer l'entité JPA `PantryIngredient` dans `backend/src/main/java/com/gremlinkitchen/backend/pantry/PantryIngredient.java`, table `pantry_ingredient`, contraintes selon `data-model.md` `PantryIngredient.id`, `PantryIngredient.name`, `PantryIngredient.quantity`, `PantryIngredient.unit` (unicité, `CHECK` > 0, `unit` en `EnumType.STRING`) ; pas de setter inutile (fait passer T004 ; dépend de T005)
- [ ] T007 Créer `PantryIngredientRepository` (Spring Data JPA) dans `backend/src/main/java/com/gremlinkitchen/backend/pantry/PantryIngredientRepository.java` (dépend de T006)
- [ ] T008 [P] Créer les types front dans `frontend/src/app/features/pantry/pantry.model.ts` : `Unit`, `PantryIngredient`, `PantryResponse`, `PantryStatus` selon `data-model.md` §Modèle front (valeurs d'unité identiques à `Unit` côté back)

**Checkpoint**: le stockage et les types existent ; les user stories peuvent démarrer.

---

## Phase 3: User Story 2 - Garde-manger de départ varié et réaliste (Priority: P1)

**Goal**: la base contient, après démarrage, un jeu de 40 ingrédients variés, chargé sans doublon.

**Independent Test**: lancer `StarterPantrySeedTest` ; relire `data-model.md` §Jeu de départ et §Recettes de validation.

### Tests for User Story 2

> Écrire ce test d'abord : il doit échouer tant que `data.sql` n'existe pas.

- [ ] T009 [P] [US2] Écrire `StarterPantrySeedTest` dans `backend/src/test/java/com/gremlinkitchen/backend/pantry/StarterPantrySeedTest.java` (`@DataJpaTest` avec initialisation SQL active) : entre 35 et 45 lignes (FR-001) ; noms uniques, `quantity` > 0, `unit` valide (FR-002, SC-002) ; au moins un ingrédient de référence par catégorie de `data-model.md` §Jeu de départ (FR-003) ; noms accentués « Œufs » et « Crème fraîche » présents ; ré-exécuter `data.sql` (par exemple avec `ResourceDatabasePopulator`) ne change pas le nombre de lignes (FR-004, SC-004)

### Implementation for User Story 2

- [ ] T010 [US2] Créer `backend/src/main/resources/data.sql` : les 40 lignes de `data-model.md` §Jeu de départ, avec `name`, `quantity` et `unit` conformes à `data-model.md` `PantryIngredient.name`, `PantryIngredient.quantity`, `PantryIngredient.unit` ; insertion idempotente `MERGE INTO pantry_ingredient … USING (VALUES …) … WHEN NOT MATCHED THEN INSERT` (jamais `MERGE … KEY`, pour ne pas écraser de quantités modifiées plus tard) ; apostrophe typographique `’` (fait passer T009 ; dépend de T006 et T002)
- [ ] T011 [US2] Relecture d'équipe du jeu de départ (SC-003) : confirmer que les 7 recettes de `data-model.md` §Recettes de validation sont réalisables avec le seul contenu de `data.sql` (dont un plat salé et un dessert) ; ajuster `data.sql` et `data-model.md` si besoin

**Checkpoint**: la base se remplit au démarrage ; US2 est vérifiable seule.

---

## Phase 4: User Story 1 - Consulter le contenu de son garde-manger (Priority: P1) 🎯 MVP

**Goal**: l'utilisateur ouvre l'application et voit la liste du garde-manger (nom, quantité, unité), avec les états chargement, vide et erreur.

**Independent Test**: `curl http://localhost:8080/api/pantry` puis ouvrir `http://localhost:4200` (parcours de `quickstart.md` §2 et §3).

### Tests for User Story 1

> Écrire d'abord ; chaque test doit échouer avant l'implémentation correspondante.

- [ ] T012 [P] [US1] Écrire `PantryControllerTest` dans `backend/src/test/java/com/gremlinkitchen/backend/pantry/PantryControllerTest.java` (`@SpringBootTest(webEnvironment = RANDOM_PORT)` + `TestRestTemplate`, comme `HealthControllerTest`) : `GET /api/pantry` → 200 ; corps `{ "ingredients": [...] }` dont chaque élément n'a que `name`, `quantity`, `unit` (pas d'`id`, FR-010) ; unités en minuscules ; deux lectures successives identiques (FR-011) ; forme conforme à `contracts/pantry-read.md` (FR-005)
- [ ] T013 [P] [US1] Écrire `PantryControllerEmptyAndErrorTest` dans `backend/src/test/java/com/gremlinkitchen/backend/pantry/PantryControllerEmptyAndErrorTest.java` (`@WebMvcTest(PantryController.class)`, `PantryService` simulé par `@MockitoBean`) : garde-manger vide → 200 et `{"ingredients":[]}` (jamais une erreur)
- [ ] T014 [P] [US1] Écrire `pantry-api.service.spec.ts` dans `frontend/src/app/features/pantry/pantry-api.service.spec.ts` (`HttpTestingController`, modèle de `core/health/health-api.service.spec.ts`) : appel `GET` sur `PANTRY_URL`, réponse typée `PantryResponse`, échec réseau et statut ≥ 400 remontés comme erreur, timeout
- [ ] T015 [P] [US1] Écrire `pantry-state.service.spec.ts` dans `frontend/src/app/features/pantry/pantry-state.service.spec.ts` : `loading` → `loaded` ; `loading` → `error` puis `retry()` → `loading` → `loaded` ; `isEmpty` pour une liste vide ; `count` ; `sortedIngredients` en tri français (« Épinards » avant « Farine de blé », « Œufs » après « Lentilles vertes ») ; `ingredients` et `status` exposés en lecture seule (FR-006, FR-007)
- [ ] T016 [P] [US1] Écrire `ingredient-quantity.pipe.spec.ts` dans `frontend/src/app/features/pantry/ingredient-quantity.pipe.spec.ts` : `500 g`, `1,5 kg`, `250 ml`, `1 L`, `unit` → nombre seul (`12`), `tsp` → « c. à café », `tbsp` → « c. à soupe »
- [ ] T017 [P] [US1] Écrire `pantry.component.spec.ts` dans `frontend/src/app/features/pantry/pantry.component.spec.ts` (faux service d'état injecté, modèle de `features/home/home.component.spec.ts`) : état chargement (indicateur), liste (un ingrédient par ligne, nom + quantité, « N ingrédients », « Œufs » et « Crème fraîche » affichés correctement), vide (« Votre garde-manger est vide »), erreur (message + bouton « Réessayer » qui appelle `retry()`) (FR-006, FR-007, SC-006)
- [ ] T018 [P] [US1] Écrire `app.routes.spec.ts` dans `frontend/src/app/app.routes.spec.ts` : `/` redirige vers `/pantry` ; `/pantry` et `/health` sont chargées en `loadComponent` (`/health` vers `HomeComponent`), jamais importées en eager

### Implementation for User Story 1

- [ ] T019 [P] [US1] Créer les DTO `IngredientResponse` et `PantryResponse` (`record`) dans `backend/src/main/java/com/gremlinkitchen/backend/pantry/IngredientResponse.java` et `PantryResponse.java`, champs selon `data-model.md` `IngredientResponse.name`, `IngredientResponse.quantity`, `IngredientResponse.unit` et `PantryResponse.ingredients` ; l'entité n'est jamais sérialisée
- [ ] T020 [US1] Créer `PantryService` dans `backend/src/main/java/com/gremlinkitchen/backend/pantry/PantryService.java` : lecture du garde-manger depuis le repository, ordre stable (identifiant croissant), conversion entité → DTO ; point d'entrée destiné à être injecté par la feature 004 (dépend de T007, T019)
- [ ] T021 [US1] Créer `PantryController` dans `backend/src/main/java/com/gremlinkitchen/backend/pantry/PantryController.java` : unique `@GetMapping("/api/pantry")`, classe package-private à injection par constructeur, `@CrossOrigin(origins = "http://localhost:4200")` comme `HealthController` (fait passer T012 et T013 ; dépend de T020)
- [ ] T022 [US1] Créer `pantry-api.service.ts` dans `frontend/src/app/features/pantry/pantry-api.service.ts` : HTTP seul, `providedIn: 'root'`, constantes exportées `PANTRY_URL = 'http://localhost:8080/api/pantry'` et un timeout, sur le modèle de `core/health/health-api.service.ts` (fait passer T014 ; dépend de T008)
- [ ] T023 [US1] Créer `pantry-state.service.ts` dans `frontend/src/app/features/pantry/pantry-state.service.ts` : `providedIn: 'root'` (lu par la 005), signals privés `status` et `ingredients` exposés via `asReadonly()`, `computed` `sortedIngredients` (`Intl.Collator('fr')`), `count`, `isEmpty` selon `data-model.md` §État du garde-manger, chargement dans le constructeur et méthode `retry()` ; aucune autre mutation (fait passer T015 ; dépend de T022)
- [ ] T024 [P] [US1] Créer `ingredient-quantity.pipe.ts` dans `frontend/src/app/features/pantry/ingredient-quantity.pipe.ts` : formatage de la quantité et de l'unité (libellés français et séparateur décimal selon `research.md` §8) (fait passer T016 ; dépend de T008)
- [ ] T025 [P] [US1] Ajouter dans `frontend/src/styles.css` les variables CSS des tokens du design (couleurs, rayons, espacements) selon `research.md` §9 ; police par défaut, aucune `font-family` personnalisée ni ressource externe
- [ ] T026 [US1] Créer `PantryComponent` dans `frontend/src/app/features/pantry/pantry.component.ts`, `.html` et `.css` : composant standalone `OnPush` sans logique métier qui lit `PantryStateService` ; `@switch` sur les 4 états ; titre « Mon garde-manger » et « N ingrédients » ; `<table>` sémantique (Ingrédient / Quantité) passant en lignes flex sous 640 px (une seule media query) ; `role="status"` pour le chargement, `role="alert"` pour l'erreur ; messages en français (fait passer T017 ; dépend de T023, T024, T025)
- [ ] T027 [US1] Modifier `frontend/src/app/app.routes.ts` : ajouter `{ path: 'pantry', loadComponent: () => import('./features/pantry/pantry.component').then(m => m.PantryComponent) }` et déplacer la Home de la 001 sur `{ path: 'health', loadComponent: () => import('./features/home/home.component').then(m => m.HomeComponent) }`, puis remplacer la route `''` par `{ path: '', redirectTo: 'pantry', pathMatch: 'full' }` (fait passer T018 ; dépend de T026)
- [ ] T028 [US1] Vérifier que les specs existantes de la 001 (`frontend/src/app/app.spec.ts`, `frontend/src/app/features/home/home.component.spec.ts`, specs de `frontend/src/app/core/health/`) passent toujours après le changement de route, et corriger celles qui dépendaient de la route `''` vers `HomeComponent` (la Home est désormais sur `/health`) (dépend de T027)

**Checkpoint**: US1 est fonctionnelle de bout en bout (back + front) et démontrable.

---

## Phase 5: User Story 3 - Ne pas pouvoir modifier le garde-manger au MVP1 (Priority: P2)

**Goal**: aucune action de modification n'existe, ni dans l'interface ni dans les échanges, et la lecture se fait bien depuis le stockage.

**Independent Test**: `curl -X POST|PUT|PATCH|DELETE http://localhost:8080/api/pantry` répond 405 ; la page ne montre aucun contrôle d'ajout, de modification ou de suppression.

### Tests for User Story 3

- [ ] T029 [P] [US3] Écrire `PantryReadOnlyTest` dans `backend/src/test/java/com/gremlinkitchen/backend/pantry/PantryReadOnlyTest.java` (`@SpringBootTest`, `TestRestTemplate`) : `POST`, `PUT`, `PATCH` et `DELETE` sur `/api/pantry` répondent 405 (FR-009)
- [ ] T030 [P] [US3] Écrire `PantryReadsFromStorageTest` dans `backend/src/test/java/com/gremlinkitchen/backend/pantry/PantryReadsFromStorageTest.java` (`@SpringBootTest`) : le jeu de départ est présent en base au démarrage, puis une ligne modifiée directement par le repository est restituée telle quelle par `GET /api/pantry` (la lecture vient du stockage, pas du script ; FR-004, FR-010)
- [ ] T031 [P] [US3] Écrire `pantry.component.readonly.spec.ts` dans `frontend/src/app/features/pantry/pantry.component.readonly.spec.ts` : dans l'état liste, aucun champ de saisie ni bouton d'ajout, de modification ou de suppression ; le seul bouton possible est « Réessayer » en état erreur (FR-008, SC-005)

### Implementation for User Story 3

- [ ] T032 [US3] Vérifier que `PantryController` et `PantryComponent` n'exposent aucune écriture (un seul `@GetMapping`, aucun contrôle d'édition) ; corriger au besoin pour faire passer T029, T030 et T031 (dépend de T021, T026)

**Checkpoint**: les trois user stories sont indépendamment vérifiées.

---

## Phase 6: Polish & Cross-Cutting Concerns

- [ ] T033 Lancer la suite back complète `./mvnw test` depuis `backend/` (y compris `ContractExamplesTest` de la 002) et corriger les échecs
- [ ] T034 Lancer la suite front complète `ng test --watch=false` depuis `frontend/` (y compris `src/app/core/contract/contract-examples.spec.ts`) et corriger les échecs
- [ ] T035 Dérouler `specs/003-starter-pantry/quickstart.md` de bout en bout : liste visible en moins de 2 s (SC-001), contenu identique sur 3 lancements successifs (SC-004), 405 par `curl`, les 4 états de la page (SC-006), affichage sous 640 px
- [ ] T036 Trancher avec l'équipe les points ouverts de `plan.md` qui dépassent 003 : alignement de la spec 005 sur le design (point 4) ; reporter les décisions dans `plan.md`
- [ ] T037 Relire `CLAUDE.md` et vérifier chaque règle : identifiants en anglais, doc en français, état en signals lecture seule, feature en lazy loading, aucune dépendance ajoutée, aucun commit sans accord de l'utilisatrice

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)** : aucune dépendance ; T002 est une action humaine (fichier non lisible par les agents).
- **Foundational (Phase 2)** : après T002 ; bloque les user stories. Ordre : T003/T004 → T005 → T006 → T007 ; T008 en parallèle de tout le back.
- **US2 (Phase 3)** : après T006 et T002.
- **US1 (Phase 4)** : tâches back après T007 ; tâches front après T008 (donc parallèles à US2). La démonstration complète demande `data.sql` (T010).
- **US3 (Phase 5)** : après US1 (elle vérifie `PantryController`, `PantryComponent` et le seed).
- **Polish (Phase 6)** : après les user stories voulues.

### User Story Dependencies

- **US2 (P1)** : démarre après Foundational, sans dépendance sur les autres stories.
- **US1 (P1)** : démarre après Foundational ; ses tests d'intégration de bout en bout s'appuient sur les données d'US2.
- **US3 (P2)** : vérifie le comportement d'US1 et d'US2 ; se teste isolément avec les deux en place.

### Within Each User Story

- Tests écrits et en échec avant l'implémentation.
- Back : DTO et entité → service → contrôleur. Front : API → état → pipe/styles → composant → route.

### Parallel Opportunities

- T003, T004 et T008 (Foundational) ; T009 en parallèle des tâches front d'US1.
- Dans US1 : T012 à T018 (tests, fichiers distincts) en parallèle ; T019, T024 et T025 en parallèle.
- Dans US3 : T029, T030 et T031 en parallèle.
- Un développeur sur le back (US2 puis contrôleur d'US1), un autre sur le front (US1) après la phase 2.

---

## Parallel Example: User Story 1

```text
# Tests d'US1 ensemble (fichiers distincts) :
Task: "PantryControllerTest dans backend/src/test/java/.../pantry/PantryControllerTest.java"
Task: "pantry-state.service.spec.ts dans frontend/src/app/features/pantry/"
Task: "pantry.component.spec.ts dans frontend/src/app/features/pantry/"

# Briques indépendantes d'US1 ensemble :
Task: "DTO IngredientResponse et PantryResponse dans backend/.../pantry/"
Task: "ingredient-quantity.pipe.ts dans frontend/src/app/features/pantry/"
Task: "variables CSS dans frontend/src/styles.css"
```

---

## Implementation Strategy

### MVP First (US2 + US1)

1. Phase 1 (T001, T002) puis Phase 2 (stockage et types).
2. Phase 3 : jeu de départ chargé et testé.
3. Phase 4 : lecture back puis page front.
4. **S'arrêter et valider** : `quickstart.md` §2 et §3. C'est le MVP démontrable (critère « la page affiche tout le garde-manger »).

### Incremental Delivery

1. Fondations → US2 (données testées) → US1 (page visible) → US3 (lecture seule verrouillée) → Polish.
2. Chaque étape reste démontrable (curl côté back, page côté front) et aucune ne casse la précédente.

---

## Notes

- Aucun commit sans accord explicite de l'utilisatrice (CLAUDE.md) ; commits en français, format Conventional Commits.
- Aucune dépendance n'est à installer ; si un besoin apparaît, demander d'abord.
- Les tests vérifient les 4 états de la page par un faux service d'état ; aucun LLM n'est concerné par cette feature.
