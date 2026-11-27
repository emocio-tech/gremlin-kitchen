---

description: "Task list for the rejected recipe corrector feature"
---

# Tasks: Correcteur de recettes rejetées

**Input**: Design documents from `/specs/016-rejected-recipe-corrector/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/recipe-corrector-interface.md, quickstart.md

**Tests**: inclus : la constitution (IV) exige un test par règle de la spec, avec `RecipeCorrector` mocké (FR-014). Les cas CT1 à CT13 viennent de `docs/sdd/016-rejected-recipe-corrector/spec-by-analyst.md`.

**Organization**: tâches groupées par user story (US1 à US3 de spec.md).

## Format: `[ID] [P?] [Story] Description`

- **[P]** : parallélisable (fichiers différents, sans dépendance sur une tâche inachevée)
- Chemins : racine back `backend/src/main/java/com/gremlinkitchen/backend/` abrégée `B/` ; tests `backend/src/test/java/com/gremlinkitchen/backend/` abrégée `T/`
- Architecture MVC par couche : aucune classe hors `controller/`, `service/`, `repository/`, `model/`, `dto/`

## Phase 1: Setup

**Purpose**: configuration du second modèle

- [X] T001 Ajouter le champ `correctorModel` (défaut `claude-haiku-4-5-20251001`, surchargeable) à `GenerationProperties` dans `B/service/GenerationProperties.java`, selon `data-model.md` (`GenerationProperties.correctorModel`) et research R3 ; adapter `T/service/GenerationPropertiesTest.java`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: types et contrôles qui conservent le rejet ; BLOQUE toutes les user stories

- [X] T002 [P] Ajouter `ALLERGEN` à `RejectionReason` et faire conserver la recette et la valeur fautive par `RecipeValidationResult.rejected` dans `B/model/RecipeValidationResult.java`, selon `data-model.md` (`RejectionReason`, `RecipeValidationResult`) ; adapter les tests existants qui supposent `recipe == null`
- [X] T003 [P] Créer le record `RejectedRecipe` dans `B/model/RejectedRecipe.java`, selon `data-model.md` (`RejectedRecipe.recipe`, `RejectedRecipe.reason`, `RejectedRecipe.offendingValue`)
- [X] T004 [P] Créer le type scellé `RawCorrectionResult` (Success / Failure) dans `B/model/RawCorrectionResult.java`, calqué sur `RawGenerationResult`, selon `data-model.md` (`RawCorrectionResult`)
- [X] T005 [P] Créer l'interface `RecipeCorrector` dans `B/service/RecipeCorrector.java`, selon `contracts/recipe-corrector-interface.md`
- [X] T006 Écrire d'abord les tests puis exposer l'allergène trouvé par `AllergenGuard` dans `B/service/AllergenGuard.java` (test dans `T/service/AllergenGuardTest.java`), l'ingrédient fautif par `PantryConsistencyChecker` dans `B/service/PantryConsistencyChecker.java` (test dans `T/service/PantryConsistencyCheckerTest.java`) et la conservation de la recette rejetée par `RecipeResponseValidator` dans `B/service/RecipeResponseValidator.java` (test dans `T/service/RecipeResponseValidatorTest.java`) (dépend de T002) ; CT1

**Checkpoint**: un rejet porte recette, raison et valeur fautive.

---

## Phase 3: User Story 1 - Récupérer des recettes rejetées grâce au correcteur (Priority: P1) 🎯 MVP

**Goal**: les recettes rejetées sont envoyées au correcteur, revalidées, puis proposées après les valides d'origine.

**Independent Test**: `GenerationServiceCorrectorTest` avec `RecipeCorrector` mocké (voir T007).

### Tests for User Story 1 (écrire d'abord, doivent échouer)

- [X] T007 [P] [US1] Tests de `GenerationService` pour CT2 (le mock reçoit recette, raison, valeur fautive, garde-manger, allergènes), CT5 (revalidation complète des corrigées, dont allergène), CT13 (originales valides d'abord, plafond `recipesPerRequest`) dans `T/service/GenerationServiceCorrectorTest.java`
- [X] T008 [P] [US1] Tests du prompt du correcteur pour CT12 (modifications minimales, même recette) dans `T/service/RecipePromptBuilderTest.java`
- [X] T009 [P] [US1] Tests de `LlmProxyRecipeCorrector` (ChatClient mocké, modèle surchargé par appel, parsing du JSON, JSON illisible = `Failure`) dans `T/service/LlmProxyRecipeCorrectorTest.java` ; CT3 (modèle configurable, distinct du générateur)

### Implementation for User Story 1

- [X] T010 [US1] Ajouter le prompt système et le prompt utilisateur du correcteur dans `B/service/RecipePromptBuilder.java` (recettes rejetées, raisons, valeurs fautives, garde-manger, allergènes ; instruction de modifications minimales, D11, D13)
- [X] T011 [US1] Créer `LlmProxyRecipeCorrector` dans `B/service/LlmProxyRecipeCorrector.java` (réutilise le `ChatClient.Builder` et `GenerationProperties.correctorModel`, surcharge du modèle par appel, research R2) (dépend de T001, T004, T005, T010)
- [X] T012 [US1] Déclarer le bean `RecipeCorrector` dans `B/service/GenerationConfiguration.java` et la clé du modèle dans `backend/src/main/resources/application.properties` (clé non secrète) (dépend de T011)
- [X] T013 [US1] Ajouter l'étape de correction à `B/service/GenerationService.java` : après la boucle `maxAttempts` inchangée (research R1), conserver les rejets en `RejectedRecipe`, appeler `RecipeCorrector`, revalider chaque recette corrigée par tous les contrôles, composer la réponse (originales valides puis corrigées, limite `recipesPerRequest`) ; 9e argument du constructeur (dépend de T006, T012)
- [X] T014 [US1] Adapter l'appel du constructeur à 9 arguments dans `T/service/GenerationServiceTest.java`, `T/service/GenerationServiceAllergenTest.java`, `T/service/GenerationServiceProfileUnreadableTest.java` et les classes `GenerationService*Craving*Test` concernées (dépend de T013)

**Checkpoint**: US1 fonctionnelle et testable seule.

---

## Phase 4: User Story 2 - Aucune régression quand le correcteur n'est pas utile ou échoue (Priority: P2)

**Goal**: le correcteur n'est appelé que si nécessaire, une seule fois, sans plafond supplémentaire, avec dégradation en cas d'échec.

**Independent Test**: `GenerationServiceCorrectorTest` (cas CT4, CT6 à CT9).

### Tests for User Story 2

- [X] T015 [US2] Tests pour CT4 (appelé seulement si rejet et moins de `recipesPerRequest` valides, jamais sinon), CT6 (échec : recettes valides d'origine, ou `GENERATION_IMPOSSIBLE` s'il n'y en a aucune, aucun nouveau code d'erreur), CT7 (corrigée encore invalide : écartée, sans nouvel appel), CT8 (un seul appel), CT9 (une demande = une génération pour le plafond) dans `T/service/GenerationServiceCorrectorTest.java` (même fichier que T007, donc après T007)

### Implementation for User Story 2

- [X] T016 [US2] Ajouter à `B/service/GenerationService.java` la condition de déclenchement (D3), le plafond d'un seul appel (D6), la dégradation sur `RawCorrectionResult.Failure` (D7) et la non-consommation de plafond supplémentaire (D9) (dépend de T013, T015)

**Checkpoint**: US1 et US2 passent.

---

## Phase 5: User Story 3 - Contrat inchangé et traçabilité sans fuite de données (Priority: P3)

**Goal**: réponse conforme au contrat 1.1.0 et logs sans contenu de recette ni d'envie.

**Independent Test**: test de contrôleur de contrat existant et test de log dédié.

### Tests for User Story 3

- [X] T017 [P] [US3] Test CT10 : la réponse d'une demande avec correction n'a ni avis ni champ de correction, dans `T/controller/GenerationControllerContractTest.java` ; vérifier `./mvnw test -Dtest=ContractExamplesTest` inchangé
- [X] T018 [P] [US3] Test CT11 : le log du correcteur contient modèle, nombre de recettes envoyées, raisons, nombre récupéré, cause technique en cas d'échec, et aucun contenu de recette ni d'envie, dans `T/service/GenerationServiceCorrectorLoggingTest.java`

### Implementation for User Story 3

- [X] T019 [US3] Ajouter le log INFO (résultat) et WARN (échec) dans `B/service/GenerationService.java`, selon D14 et research R5 (dépend de T016, T018)

**Checkpoint**: les trois stories sont fonctionnelles.

---

## Phase 6: Polish & Cross-Cutting Concerns

- [X] T020 Lancer la suite complète `./mvnw test` depuis `backend/` et corriger toute régression (SC-002)
- [X] T021 Vérifier qu'aucune classe n'est hors `controller/`, `service/`, `repository/`, `model/`, `dto/` (règle impérative du CLAUDE.md) et que `contract/` est inchangé
- [X] T022 Dérouler `quickstart.md` ; marquer « non vérifié » la validation manuelle contre le vrai proxy si elle n'est pas faite (validation automatique faite ; validation manuelle contre le vrai proxy NON vérifiée)

---

## Dependencies & Execution Order

- Setup (T001) puis Foundational (T002 à T006) bloquent les stories.
- US1 (T007 à T014) avant US2 (T015, T016) car ils modifient `GenerationService` et `GenerationServiceCorrectorTest` : pas de [P] entre eux.
- US3 (T017 à T019) après US2 sur `GenerationService.java`.
- Polish en dernier.

### Parallel Opportunities

- T002, T003, T004, T005 ensemble (fichiers différents).
- T007, T008, T009 ensemble (tests dans des fichiers différents).
- T017 et T018 ensemble.

## Implementation Strategy

### MVP First (User Story 1)

1. T001 à T006 (fondations).
2. US1 (T007 à T014), puis STOP et valider avec `./mvnw test -Dtest=GenerationServiceCorrectorTest`.
3. Ajouter US2 puis US3, chaque étape rejouant la suite complète.

## Notes

- Aucun commit sans demande explicite de l'utilisatrice (CLAUDE.md).
- Tests rouges avant l'implémentation ; aucun appel au vrai LLM.
- Choix du modèle par appel : à confirmer à l'implémentation sur l'API `ChatClient` de Spring AI 2.0.3.
