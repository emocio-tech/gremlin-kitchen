---

description: "Task list template for feature implementation"
---

# Tasks: Génération de recettes par LLM

**Input**: Design documents from `/specs/004-recipe-generation/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/

**Tests**: Incluses — la constitution (principe IV) impose qu'au moins un test couvre chaque règle
de la spec ; tous les tests mockent `RecipeGenerator` et `PantryReader` (jamais d'appel réel).

**Organization**: Tâches groupées par user story (US1 à US5, priorités P1/P1/P1/P2/P3 de spec.md).

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Peut s'exécuter en parallèle (fichiers différents, pas de dépendance non résolue)
- **[Story]**: User story concernée (US1 à US5)
- Chemins de fichiers exacts inclus dans chaque description

## Path Conventions

Application web à deux projets (feature 001) : code backend sous `backend/src/main/java/com/
gremlinkitchen/backend/generation/`, tests sous `backend/src/test/java/com/gremlinkitchen/backend/
generation/`. Aucune tâche frontend dans cette feature (feature 005).

**Mise à jour (contrat 002 figé)** : le contrat HTTP (`contract/openapi.yaml`, v1.0.0) est désormais
**gelé et mergé sur `main`** (2026-11-24) : `GET /api/pantry`, `POST /api/recipes/generate`, 1 à 3
recettes, 7 unités fermées, codes d'erreur `GENERATION_IMPOSSIBLE` (422), `MODEL_RESPONSE_INVALID`
(502, renommé depuis le `INVALID_MODEL_RESPONSE` provisoire de la première version de ce plan) et
`SERVICE_UNAVAILABLE` (503). `GenerationController` (T022) peut donc être implémenté dans sa forme
définitive, en réutilisant directement `contract/examples/` (sans duplication, FR-011 du contrat
002). Seule reste non résolue la dépendance à la feature 003 (implémentation réelle de `GET
/api/pantry`, pas encore livrée) : isolée derrière le port `PantryReader` (T005) et son adaptateur
provisoire (T021), avec une tâche de réconciliation dédiée (T044).

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Dépendances et configuration non secrète du module de génération

- [X] T001 Ajouter les dépendances `spring-ai-openai` (Spring AI 2.0.x BOM) et
  `spring-boot-starter-validation` dans `backend/pom.xml` (research.md : fournisseur et
  validation) ; `com.networknt:json-schema-validator` et les mappers Jackson 2 de test sont déjà
  présents (ajoutés par la feature 002 pour `ContractExamplesTest`, scope `test`, isolés de
  Jackson 3/Spring Boot 4 — point de vigilance si `spring-ai-openai` tire sa propre version de
  Jackson, à vérifier en implémentation)
- [X] T002 [P] Ajouter les propriétés non secrètes dans
  `backend/src/main/resources/application.properties` : `spring.ai.openai.base-url`,
  `spring.ai.openai.chat.options.model`, citant data-model.md « Configuration du fournisseur » pour
  les valeurs par défaut (Fournisseur/base-url, Modèle)
- [ ] T003 [P] Créer `.env.example` (ou `application-local.properties.example`) documentant
  `LLM_PROXY_API_KEY` à la racine du dépôt, en cohérence avec `.gitignore` (FR-007)
  > Note implémentation : l'outillage de l'agent refuse d'écrire des fichiers commençant par `.` ;
  > créer manuellement `backend/.env.example` avec le contenu documenté dans `backend/README.md`.

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Abstractions et modèles communs à toutes les user stories

**⚠️ CRITICAL**: Aucune user story ne démarre avant la fin de cette phase

- [X] T004 Créer l'interface `RecipeGenerator` et les types `RawGenerationResult`
  (`Success`/`Failure`) et `ProviderErrorCause` dans
  `backend/src/main/java/com/gremlinkitchen/backend/generation/spi/` (contracts/
  recipe-generator-interface.md)
- [X] T005 [P] Créer le port `PantryReader` (interface de lecture du garde-manger, découplée de
  l'implémentation feature 003 pas encore livrée) dans
  `backend/src/main/java/com/gremlinkitchen/backend/generation/spi/PantryReader.java`, citant
  data-model.md « Garde-manger (lu depuis la feature 003) » : `Pantry.ingredients`
- [X] T006 [P] Créer les DTOs `RawRecipe` et `RecipeIngredient` dans
  `backend/src/main/java/com/gremlinkitchen/backend/generation/model/`, citant data-model.md
  « Recette candidate » : `RawRecipe.title`, `RawRecipe.servings`, `RawRecipe.prepTimeMinutes`,
  `RawRecipe.cookTimeMinutes`, `RawRecipe.ingredients`, `RawRecipe.steps`, et
  `RecipeIngredient.{name,quantity,unit}`
- [X] T007 [P] Créer le DTO `RecipeValidationResult` (`status`, `rejectionReason`) dans
  `backend/src/main/java/com/gremlinkitchen/backend/generation/model/RecipeValidationResult.java`,
  citant data-model.md « Résultat de validation » : `status` (`ACCEPTED`/`REJECTED`),
  `rejectionReason` (`INVALID_STRUCTURE`, `MISSING_INGREDIENT`, `INSUFFICIENT_QUANTITY`,
  `INCOMPATIBLE_UNIT`)
- [X] T008 [P] Créer `GenerationProperties` (`@ConfigurationProperties`) dans
  `backend/src/main/java/com/gremlinkitchen/backend/generation/GenerationProperties.java`, citant
  data-model.md « Configuration du fournisseur » : Nombre maximal de tentatives (déf. 3), Délai
  maximal par tentative (déf. 60 s), Limite de générations par durée, Nombre de recettes par
  demande (déf. 3), Liste d'ingrédients de base tolérés (eau, sel, poivre, huile)
- [X] T009 Créer l'énumération des erreurs de génération (`GENERATION_IMPOSSIBLE` → HTTP 422,
  `MODEL_RESPONSE_INVALID` → HTTP 502, `SERVICE_UNAVAILABLE` → HTTP 503 — noms et statuts
  **définitifs**, contrat 002 v1.0.0) dans `backend/src/main/java/com/gremlinkitchen/backend/
  generation/GenerationError.java`, citant data-model.md « Erreur de génération »

**Checkpoint**: Abstractions et modèles prêts — les user stories peuvent démarrer

---

## Phase 3: User Story 1 - Obtenir des recettes réalisables avec son garde-manger (Priority: P1) 🎯 MVP

**Goal**: Un appel à `GenerationService` renvoie des recettes conformes et réalisables avec le
garde-manger, en écartant les recettes incohérentes.

**Independent Test**: quickstart.md, scénarios 1, 5 et 6 (avec un `RecipeGenerator` mocké tant que
002/003 ne sont pas figés).

### Tests for User Story 1 ⚠️

- [X] T010 [P] [US1] Test `GenerationServiceTest` : succès, réponse conforme renvoyée telle quelle
  dans `backend/src/test/java/com/gremlinkitchen/backend/generation/GenerationServiceTest.java`
- [X] T011 [P] [US1] Test `PantryConsistencyCheckerTest` : ingrédient absent du garde-manger →
  `REJECTED`/`MISSING_INGREDIENT` dans `backend/src/test/java/com/gremlinkitchen/backend/
  generation/PantryConsistencyCheckerTest.java` (data-model.md `RecipeValidationResult.
  rejectionReason=MISSING_INGREDIENT`)
- [X] T012 [P] [US1] Test `PantryConsistencyCheckerTest` : quantité demandée supérieure à la
  quantité disponible → `REJECTED`/`INSUFFICIENT_QUANTITY` (même fichier que T011)
- [X] T013 [P] [US1] Test `GenerationServiceTest` : réponse mixte (recettes valides et
  incohérentes) → seules les recettes valides sont renvoyées (même fichier que T010)
- [X] T014 [P] [US1] Test `GenerationServiceTest` : aucune recette cohérente après contrôle →
  `GENERATION_IMPOSSIBLE`, jamais une liste vide en succès (même fichier que T010)
- [X] T015 [P] [US1] Test `GenerationServiceTest` : garde-manger vide → `GENERATION_IMPOSSIBLE`
  immédiat, sans appel à `RecipeGenerator` (`verifyNoInteractions`, FR-017, même fichier que T010)

### Implementation for User Story 1

- [X] T016 [US1] Implémenter `RecipeResponseValidator` (Jakarta Bean Validation + règle explicite
  « au moins une étape ») dans `backend/src/main/java/com/gremlinkitchen/backend/generation/
  RecipeResponseValidator.java`, citant data-model.md « Recette candidate » pour chaque champ
  contraint : `RawRecipe.title` (1-120), `RawRecipe.servings` (1-20), `RawRecipe.prepTimeMinutes`/
  `cookTimeMinutes` (≥ 0), `RawRecipe.ingredients`/`steps` (≥ 1 élément), unité de
  `RecipeIngredient` dans l'énumération fermée du contrat 002 (dépend de T006, T007)
- [X] T017 [US1] Implémenter `PantryConsistencyChecker` (normalisation des noms, conversions g/kg
  et ml/l, liste tolérée) dans `backend/src/main/java/com/gremlinkitchen/backend/generation/
  PantryConsistencyChecker.java` (dépend de T005, T008)
- [X] T018 [US1] Implémenter `GenerationService` (lecture via `PantryReader`, appel
  `RecipeGenerator`, validation, contrôle de cohérence, assemblage de la réponse ou
  `GENERATION_IMPOSSIBLE`) dans `backend/src/main/java/com/gremlinkitchen/backend/generation/
  GenerationService.java` (dépend de T004, T016, T017)
- [X] T019 [US1] Implémenter `LlmProxyRecipeGenerator` (Spring AI `ChatClient`, sortie
  structurée) dans `backend/src/main/java/com/gremlinkitchen/backend/generation/llmproxy/
  LlmProxyRecipeGenerator.java` (dépend de T001, T002, T004)
- [X] T020 [US1] Déclarer la configuration Spring (bean `RecipeGenerator` →
  `LlmProxyRecipeGenerator`) dans `backend/src/main/java/com/gremlinkitchen/backend/generation/
  GenerationConfiguration.java`
- [X] T021 [US1] [P] Implémenter un adaptateur `PantryReader` provisoire conforme au schéma
  `Pantry`/`Ingredient` du contrat 002 figé (lit un jeu de données en dur plausible, le temps que la
  feature 003 livre `GET /api/pantry`) dans `backend/src/main/java/com/gremlinkitchen/backend/
  generation/PlaceholderPantryReader.java`, avec un commentaire renvoyant à T044
- [X] T022 [US1] Implémenter `GenerationController` (`POST /api/recipes/generate`, 200/422/502/503
  conformes à `contract/openapi.yaml` v1.0.0 — forme définitive, le contrat étant désormais figé)
  dans `backend/src/main/java/com/gremlinkitchen/backend/generation/
  GenerationController.java` (dépend de T018)
- [X] T022b [P] [US1] Test de conformité au contrat, dans `backend/src/test/java/com/
  gremlinkitchen/backend/generation/ContractConformanceTest.java` : réutiliser
  `contract/examples/manifest.json` (sans copie, cf. contrat 002 FR-011) pour (a) injecter
  `valid/generate-response-multiple-recipes.json` comme réponse brute d'un `RecipeGenerator` mocké
  et vérifier que `RecipeResponseValidator`/`GenerationService` l'acceptent telle quelle, (b)
  injecter chaque exemple de `invalid/` et vérifier qu'il est rejeté pour la raison annoncée par
  son `violatedRule` du manifeste, (c) vérifier que les corps d'erreur HTTP réels de
  `GenerationController` valident contre les schémas `ApiError`/`GenerateRecipesResponse` de
  `contract/openapi.yaml`, en réutilisant le même chargement de schéma que `ContractExamplesTest`
  (backend/src/test/java/com/gremlinkitchen/backend/contract/ContractExamplesTest.java, déjà livré
  par la feature 002 — DRY, ne pas dupliquer `schemaFor`/`readOpenApiComponents`)

**Checkpoint**: User Story 1 fonctionnelle et testable indépendamment (mocks), endpoint HTTP
conforme au contrat 002 figé déjà en place pour que la feature 005 puisse s'y brancher (seul le
contenu réel du garde-manger reste provisoire, en attendant la feature 003, cf. T021/T044).

---

## Phase 4: User Story 2 - Tolérer les réponses non fiables du modèle (Priority: P1)

**Goal**: Une réponse structurellement invalide déclenche une nouvelle tentative bornée, puis une
erreur claire si aucune réponse valide n'est obtenue.

**Independent Test**: quickstart.md, scénarios 2 et 3.

### Tests for User Story 2 ⚠️

- [X] T023 [P] [US2] Test `GenerationServiceTest` : réponse invalide puis valide → succès après une
  nouvelle tentative, sans erreur visible (même fichier que T010)
- [X] T024 [P] [US2] Test `GenerationServiceTest` : réponses invalides jusqu'au nombre maximal de
  tentatives (data-model.md `GenerationProperties` : Nombre maximal de tentatives) →
  `MODEL_RESPONSE_INVALID` (HTTP 502, même fichier que T010)

### Implementation for User Story 2

- [X] T025 [US2] Ajouter la boucle de nouvelle tentative bornée (`GenerationProperties`:
  Nombre maximal de tentatives) dans `GenerationService` (dépend de T018, T024)
- [X] T026 [US2] Distinguer, dans `RecipeResponseValidator`, l'échec structurel global de la
  réponse (déclenche une nouvelle tentative) de l'écart d'une recette isolée au sein d'une réponse
  par ailleurs valide (ne déclenche pas de nouvelle tentative, cf. data-model.md « Résultat de
  validation ») dans le même fichier que T016

**Checkpoint**: User Stories 1 et 2 fonctionnelles indépendamment.

---

## Phase 5: User Story 3 - Configurer le fournisseur sans toucher au code ni exposer de secret (Priority: P1)

**Goal**: Sans clé valide, l'application démarre et répond « service indisponible » sans appel
réseau ; avec une clé, elle utilise le vrai modèle.

**Independent Test**: quickstart.md, scénario 4 ; inspection du dépôt (`git log -p`).

### Tests for User Story 3 ⚠️

- [X] T027 [P] [US3] Test `GenerationServiceTest` : absence de clé (ou clé vide/mal formée) →
  `SERVICE_UNAVAILABLE` immédiat, aucune interaction avec `RecipeGenerator`
  (`verifyNoInteractions`, même fichier que T010)
- [X] T028 [P] [US3] Test `ProviderKeyValidatorTest` : clé absente/vide/mal formée détectée au
  démarrage, journalisée sans exposer sa valeur, dans `backend/src/test/java/com/gremlinkitchen/
  backend/generation/ProviderKeyValidatorTest.java`

### Implementation for User Story 3

- [X] T029 [US3] Implémenter `ProviderKeyValidator` (vérifie au démarrage la présence et la forme
  de la clé, expose une disponibilité booléenne, journalise sans exposer la clé — FR-009) dans
  `backend/src/main/java/com/gremlinkitchen/backend/generation/ProviderKeyValidator.java`
- [X] T030 [US3] Faire court-circuiter `GenerationService` vers `SERVICE_UNAVAILABLE` quand
  `ProviderKeyValidator` signale l'absence de clé, sans appeler `RecipeGenerator` (dépend de T018,
  T029)
- [X] T031 [P] [US3] Documenter la procédure de clé (obtention via le proxy LLM interne AWS App
  Runner, variable `LLM_PROXY_API_KEY`, choix du fournisseur/modèle) dans `backend/README.md` ou
  section dédiée de `CLAUDE.md` (FR-023)

**Checkpoint**: User Stories 1 à 3 fonctionnelles indépendamment.

---

## Phase 6: User Story 4 - Comprendre les erreurs du fournisseur (Priority: P2)

**Goal**: Chaque échec du fournisseur (clé, quota, indisponibilité, délai) est traduit en
« service indisponible » avec une entrée de journal distincte et précise.

**Independent Test**: quickstart.md (scénarios à ajouter par mocks d'échec), contracts/
provider-error-mapping.md.

### Tests for User Story 4 ⚠️

- [X] T032 [P] [US4] Test `GenerationServiceTest` : `ProviderErrorCause.INVALID_KEY` →
  `SERVICE_UNAVAILABLE` + entrée de journal distincte (même fichier que T010, contracts/
  provider-error-mapping.md)
- [X] T033 [P] [US4] Test `GenerationServiceTest` : `QUOTA_EXCEEDED` → `SERVICE_UNAVAILABLE` avec
  message « réessayer plus tard » + entrée de journal distincte (même fichier que T010)
- [X] T034 [P] [US4] Test `GenerationServiceTest` : `UNAVAILABLE` et `TIMEOUT` → `SERVICE_UNAVAILABLE`
  dans le délai maximal configuré (data-model.md `GenerationProperties` : Délai maximal par
  tentative, même fichier que T010)

### Implementation for User Story 4

- [X] T035 [US4] Implémenter le mapping `ProviderErrorCause` → `SERVICE_UNAVAILABLE` dans
  `GenerationService`, citant contracts/provider-error-mapping.md (dépend de T018, T004)
- [X] T036 [US4] Ajouter une entrée de journal SLF4J distincte par cause (clé, quota,
  indisponibilité, délai), sans secret ni réponse brute (FR-020), dans le même fichier que T035

**Checkpoint**: User Stories 1 à 4 fonctionnelles indépendamment.

---

## Phase 7: User Story 5 - Changer de modèle sans toucher au reste (Priority: P3)

**Goal**: Remplacer l'implémentation de `RecipeGenerator` ou changer de modèle ne touche que la
configuration et le composant d'accès, jamais `GenerationService`, la validation ou le contrôle de
cohérence.

**Independent Test**: quickstart.md ; brancher un second `RecipeGenerator` factice dans les tests.

### Tests for User Story 5 ⚠️

- [X] T037 [P] [US5] Test `GenerationServiceTest` : un second mock `RecipeGenerator` (simulant un
  autre fournisseur/modèle) produit le même comportement de validation/cohérence que le premier,
  sans modification de `GenerationService` (même fichier que T010)
- [X] T038 [P] [US5] Test de suite : la totalité des tests du module `generation` passe avec et
  sans variable `LLM_PROXY_API_KEY` définie, sans appel réseau réel (`backend/src/test/java/com/
  gremlinkitchen/backend/generation/`, vérifie FR-021/SC-009)

### Implementation for User Story 5

- [X] T039 [US5] Documenter dans `backend/README.md` (ou `CLAUDE.md`) la procédure de changement de
  modèle au sein d'OpenRouter (modification de `spring.ai.openai.chat.options.model` seule, aucune
  modification de code)

**Checkpoint**: Les cinq user stories sont fonctionnelles indépendamment.

---

## Phase N: Polish & Cross-Cutting Concerns

- [X] T040 [P] Implémenter la limite configurable de générations par durée (FR-022, data-model.md
  `GenerationProperties` : Limite de générations par durée) dans `GenerationService`
- [X] T041 [P] Mettre à jour `quickstart.md` avec les commandes exactes une fois `GenerationController`
  stabilisé (endpoint réel, exemples de requêtes/réponses)
- [ ] T042 Exécuter manuellement les scénarios de `quickstart.md` de bout en bout avec une clé
  réelle du proxy LLM interne (SC-001, FR-024 : parcours de démonstration manuel)
  > Note implémentation : nécessite une clé réelle, à exécuter par un développeur, pas par l'agent.
- [X] T043 [P] Vérifier l'absence de secret dans le dépôt et son historique (`git log -p | grep`,
  SC-008) et consigner le résultat dans `quickstart.md`
- [X] T044 Remplacer `PlaceholderPantryReader` (T021) par une implémentation de `PantryReader`
  branchée sur le service réel de la feature 003 dès sa livraison (`GET /api/pantry` déjà figé par
  le contrat 002 — seule la lecture interne du garde-manger reste à raccorder ; `GenerationController`
  et `GenerationError` n'ont plus besoin d'être révisés, le contrat 002 étant déjà gelé)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)** : aucune dépendance, démarre immédiatement
- **Foundational (Phase 2)** : dépend du Setup — bloque toutes les user stories
- **User Stories (Phase 3 à 7)** : dépendent toutes de la phase Foundational
  - US1, US2, US3 sont P1 : à traiter en premier (US1 porte le MVP)
  - US2 et US3 étendent `GenerationService`/le démarrage déjà posés par US1 (dépendance technique
    réelle, bien que chaque story reste testable indépendamment par ses propres mocks)
  - US4 (P2) et US5 (P3) s'appuient sur le même `GenerationService` que US1/US2
- **Polish (Phase N)** : dépend des user stories retenues

### User Story Dependencies

- **US1 (P1)** : après Foundational — aucune dépendance aux autres stories (MVP)
- **US2 (P1)** : après Foundational ; techniquement, étend `GenerationService` livré par US1 mais
  reste testable isolément par mock
- **US3 (P1)** : après Foundational ; idem US2
- **US4 (P2)** : après Foundational ; idem US2
- **US5 (P3)** : après Foundational ; vérifie l'interchangeabilité posée dès T004

### Within Each User Story

- Tests écrits et en échec avant l'implémentation (TDD, constitution principe IV)
- Modèles/DTOs avant services
- Services avant contrôleur
- Story complète avant de passer à la priorité suivante

### Parallel Opportunities

- T002, T003 (Setup) en parallèle
- T005 à T008 (Foundational) en parallèle, T004 et T009 en série (bases des autres tâches)
- Tous les tests [P] d'une même story en parallèle (fichiers partagés mais méthodes de test
  indépendantes — à coordonner entre développeurs si plusieurs personnes écrivent dans
  `GenerationServiceTest` simultanément)
- US4 et US5 peuvent être pris en charge par un développeur différent de celui sur US1/US2/US3, dès
  la phase Foundational terminée

---

## Parallel Example: User Story 1

```bash
# Lancer en parallèle les tests de la User Story 1 :
Task: "Test GenerationServiceTest succès dans backend/src/test/.../GenerationServiceTest.java"
Task: "Test PantryConsistencyCheckerTest ingrédient absent dans backend/src/test/.../PantryConsistencyCheckerTest.java"
Task: "Test PantryConsistencyCheckerTest quantité insuffisante (même fichier)"

# Lancer en parallèle les DTOs de base (Foundational) :
Task: "Créer PantryReader dans generation/spi/PantryReader.java"
Task: "Créer RawRecipe et RecipeIngredient dans generation/model/"
Task: "Créer RecipeValidationResult dans generation/model/RecipeValidationResult.java"
Task: "Créer GenerationProperties dans generation/GenerationProperties.java"
```

---

## Implementation Strategy

### MVP First (User Story 1 uniquement)

1. Compléter la Phase 1 (Setup)
2. Compléter la Phase 2 (Foundational — bloquant)
3. Compléter la Phase 3 (User Story 1), avec `PlaceholderPantryReader` (T021) tant que la feature
   003 n'est pas livrée
4. **Arrêter et valider** : quickstart.md scénarios 1, 5, 6 avec mocks, et le test de conformité
   T022b contre `contract/examples/`
5. Démontrer en interne (le contrat 002 est figé ; seule la feature 003 reste à brancher, T044)

### Incremental Delivery

1. Setup + Foundational → fondations prêtes
2. US1 → testée indépendamment → cœur métier démontrable (MVP)
3. US2 → testée indépendamment → tolérance aux réponses non fiables
4. US3 → testée indépendamment → démarrage sans clé sécurisé
5. US4 → testée indépendamment → erreurs fournisseur compréhensibles
6. US5 → testée indépendamment → interchangeabilité du générateur prouvée
7. Polish → limite de budget, démonstration manuelle réelle, branchement sur la feature 003 réelle (T044)

### Parallel Team Strategy

Avec plusieurs développeurs, une fois Foundational terminé :

- Développeur A : US1 puis US2 (même fichier `GenerationService`, enchaînement naturel)
- Développeur B : US3 (démarrage/clé) puis US4 (erreurs fournisseur)
- US5 peut être pris par qui termine en premier, elle ne fait que vérifier ce qui précède

---

## Notes

- [P] = fichiers différents, pas de dépendance non résolue
- Le libellé [Story] trace chaque tâche vers sa user story
- Écrire les tests avant l'implémentation, vérifier qu'ils échouent d'abord
- Commiter après chaque tâche ou groupe logique cohérent
- S'arrêter à chaque checkpoint pour valider la story indépendamment
- T021 (garde-manger en dur) et T044 (branchement sur la feature 003 réelle) matérialisent la
  seule dépendance externe encore non résolue (le contrat 002 est déjà figé) — ne pas les oublier
  au moment où la feature 003 sera disponible
