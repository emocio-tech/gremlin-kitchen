---

description: "Liste des tâches de la feature 002 : contrat d'échange interface / serveur"
---

# Tasks: Contrat d'échange entre l'interface et le serveur

**Input**: documents de conception dans `specs/002-api-contract/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/openapi.yaml](contracts/openapi.yaml), [quickstart.md](quickstart.md)

**Tests**: demandés par la constitution (principe IV : chaque règle d'une spec est couverte par au moins un test). Les tests de conformité sont écrits **avant** la finalisation des exemples qu'ils valident, et rejouent le manifeste de `contract/examples/`.

**Organization**: tâches groupées par user story. Le livrable principal est le dossier `contract/` à la racine ; les chemins `backend/` et `frontend/` ci-dessous sont **indicatifs** : leur emplacement exact dépend de la structure créée par la feature 001 (non livrée) et doit être confirmé avant de commencer les tâches concernées.

## Format: `[ID] [P?] [Story] Description`

- **[P]** : parallélisable (fichiers différents, pas de dépendance)
- **[Story]** : user story concernée (US1, US2, US3)

## Phase 1: Setup

**Purpose**: créer l'emplacement partagé du contrat

- [ ] T001 Créer l'arborescence `contract/`, `contract/examples/valid/` et `contract/examples/invalid/` à la racine du dépôt (voir « Source Code » dans plan.md)

---

## Phase 2: Foundational (bloque toutes les user stories)

**Purpose**: publier le schéma normatif dont dépendent le README, les exemples et les tests

**⚠️ CRITICAL**: aucune user story ne peut commencer avant la fin de cette phase

- [ ] T002 Publier `contract/openapi.yaml` à partir du brouillon `specs/002-api-contract/contracts/openapi.yaml`, puis relire les champs contraints contre `data-model.md` (`PantryIngredient.name`, `PantryIngredient.quantity`, `PantryIngredient.unit`, `RecipeIngredient.name`, `RecipeIngredient.quantity`, `RecipeIngredient.unit`, `Recipe.title`, `Recipe.servings`, `Recipe.prepTimeMinutes`, `Recipe.cookTimeMinutes`, `Recipe.ingredients`, `Recipe.steps`, `GenerateRecipesResponse.recipes`, `ApiError.code`, `ApiError.message`) ; `info.version` = 1.0.0. Cette tâche marque l'entrée dans l'état « contrat en cours de gel »

**Checkpoint**: le schéma normatif existe ; les user stories peuvent démarrer

---

## Phase 3: User Story 1 - Développer l'interface et le serveur en parallèle (Priority: P1) 🎯 MVP

**Goal**: un développeur trouve, sans ambiguïté, la forme de la lecture du garde-manger, de la demande de génération, d'une recette et des erreurs, avec un exemple valide pour chaque échange.

**Independent Test**: faire relire `contract/README.md` et `contract/openapi.yaml` par un développeur qui n'a pas participé à la rédaction ; il produit une requête et une réponse conformes pour chaque échange sans poser de question (quickstart, scénario 3).

### Implementation for User Story 1

- [ ] T003 [P] [US1] Créer `contract/examples/valid/pantry-valid.json` et `contract/examples/valid/pantry-empty.json` (schéma Pantry ; le second illustre la liste vide, pas une erreur)
- [ ] T004 [P] [US1] Créer `contract/examples/valid/generate-request-valid.json` (corps `{}` du MVP1)
- [ ] T005 [P] [US1] Créer `contract/examples/valid/generate-response-multiple-recipes.json` : 3 recettes complètes, accents dans les noms et étapes, un champ inconnu ignoré par le client (data-model.md `GenerateRecipesResponse.recipes`, `Recipe.*`)
- [ ] T006 [P] [US1] Créer `contract/examples/valid/error-generation-impossible.json`, `error-model-response-invalid.json` et `error-service-unavailable.json` (data-model.md `ApiError.code`, `ApiError.message`, avec les codes et messages types du tableau d'erreurs)
- [ ] T007 [US1] Rédiger `contract/README.md` en français : les 3 échanges avec un exemple chacun, champs et caractère obligatoire/facultatif, énumération des unités, tableau des trois erreurs (code, HTTP, déclencheur, comportement de l'interface), section « cas limites » (garde-manger vide, zéro recette exploitable, recette invalide écartée, champ inconnu ignoré, quantités non numériques hors MVP1 prévues au jalon 72h), périmètre MVP1 et mode d'extension par champs facultatifs (FR-015, FR-016) ; renvoie vers les exemples sans les recopier
- [ ] T008 [P] [US1] Créer `contract/index.html` (Swagger UI en lecture seule, chargeant `openapi.yaml`) et documenter dans `contract/README.md` la commande `npx http-server contract -p 8090` ; facultatif, hors build et hors tests (research.md §2)

**Checkpoint**: la User Story 1 est utilisable seule : un développeur peut coder son côté à partir du contrat et des exemples valides

---

## Phase 4: User Story 2 - Vérifier la conformité avec des exemples valides et invalides (Priority: P1)

**Goal**: les exemples valides sont acceptés et les exemples invalides refusés, pour la raison documentée, par une vérification mécanique côté Java et côté TypeScript, sur les mêmes fichiers.

**Independent Test**: lancer le test de conformité de chaque côté ; 100 % des exemples valides acceptés, 100 % des invalides refusés pour la règle indiquée au manifeste (quickstart, scénario 2).

### Tests for User Story 2 ⚠️ (à écrire avant de figer le manifeste, doivent échouer tant que les exemples invalides manquent)

> **Prérequis** : la structure back/front de la feature 001 existe ; confirmer les chemins réels avant de commencer. Choisir à ce moment les bibliothèques JSON Schema 2020-12 de chaque côté et figer leur version (research.md §6).

- [ ] T009 [P] [US2] Écrire le test de conformité Java `backend/src/test/java/.../ContractExamplesTest.java` : lit `contract/examples/manifest.json`, valide chaque exemple contre le schéma de `contract/openapi.yaml`, compare au verdict attendu et à `violatedRule` ; ne copie aucun exemple
- [ ] T010 [P] [US2] Écrire le test de conformité TypeScript `frontend/src/.../contract-examples.spec.ts` : mêmes règles que T009, mêmes fichiers lus en place
- [ ] T011 [P] [US2] Ajouter dans chaque test (T009, T010) une vérification de complétude : au moins 1 exemple valide par échange, au moins 8 exemples invalides, chaque invalide a une `violatedRule` non vide, chaque fichier de `examples/` apparaît au manifeste (SC-003, FR-010)

### Implementation for User Story 2

- [ ] T012 [P] [US2] Créer les exemples invalides de structure dans `contract/examples/invalid/` : `recipe-missing-required-field.json` (`Recipe.title` absent), `recipe-wrong-type.json` (`Recipe.servings` non entier), `recipe-empty-steps.json` (`Recipe.steps` vide), `not-json.txt` (corps non JSON)
- [ ] T013 [P] [US2] Créer les exemples invalides de valeurs dans `contract/examples/invalid/` : `ingredient-quantity-negative.json`, `ingredient-quantity-zero.json` (`RecipeIngredient.quantity`), `ingredient-unknown-unit.json` (`RecipeIngredient.unit`), `error-unknown-code.json` (`ApiError.code`)
- [ ] T014 [US2] Créer `contract/examples/manifest.json` : pour chaque fichier de `valid/` et `invalid/`, `{ "file", "schema", "valid", "violatedRule" }` selon le tableau « Jeu d'exemples » de data-model.md (dépend de T003–T006, T012, T013)
- [ ] T015 [US2] Exécuter les tests T009 et T010 ; corriger exemples, manifeste ou schéma jusqu'à ce que tout passe des deux côtés avec le même verdict ; vérifier qu'aucun exemple n'est dupliqué hors de `contract/examples/`
- [ ] T016 [US2] Mentionner dans `contract/README.md` la commande pour lancer le test de conformité de chaque côté (dont un test seul), reprise de la documentation de la feature 001

**Checkpoint**: les User Stories 1 et 2 fonctionnent ; le contrat est vérifiable mécaniquement

---

## Phase 5: User Story 3 - Faire évoluer le contrat de façon explicite (Priority: P2)

**Goal**: après le gel, chaque modification est consignée dans le contrat avec date, motif, nature et parties impactées, avant toute modification du code.

**Independent Test**: simuler l'ajout d'un champ facultatif en suivant la règle ; l'historique permet de retrouver quoi, quand, pourquoi et qui est concerné (quickstart, scénario 4).

### Implementation for User Story 3

- [ ] T017 [US3] Créer `contract/CHANGELOG.md` : modèle d'entrée (version, date, motif, nature compatible / non compatible, parties impactées et adaptation attendue de chacune), règle de versionnement (un changement non compatible incrémente le MAJOR), et première entrée « 1.0.0 : gel du contrat MVP1 » (FR-013)
- [ ] T018 [US3] Ajouter dans `contract/README.md` la règle de gel : toute modification passe d'abord par une entrée de `contract/CHANGELOG.md`, avant toute modification du code concerné (FR-014) ; indiquer le numéro de version courant et le lien vers l'historique
- [ ] T019 [US3] Dérouler le scénario 4 du quickstart (entrée 1.1.0 fictive, vérification de lisibilité de l'historique), puis annuler la simulation

**Checkpoint**: les trois user stories sont fonctionnelles

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: validation finale et gel

- [ ] T020 Dérouler `quickstart.md` en entier (scénarios 1 à 4) et consigner le résultat
- [ ] T021 Faire relire le contrat par 3 développeurs n'ayant pas rédigé le document (SC-001) et recueillir les blocages ; corriger `contract/README.md` ou `contract/openapi.yaml` si besoin
- [ ] T022 Recueillir l'approbation des trois développeurs avant le démarrage du code des features 003, 004 et 005 (SC-005), puis consigner la date de gel dans `contract/CHANGELOG.md`
- [ ] T023 [P] Ajouter à `CLAUDE.md` un renvoi vers `contract/` (source de vérité back/front, règle de gel, commande du test de conformité) et mettre à jour la ligne « Le contrat back/front doit être figé au début du jalon 24h »
- [ ] T024 Supprimer ou marquer comme obsolète le brouillon `specs/002-api-contract/contracts/openapi.yaml` (la source de vérité est désormais `contract/openapi.yaml`, voir plan.md)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)** : aucune dépendance.
- **Foundational (Phase 2)** : dépend de la Phase 1 ; bloque toutes les stories.
- **US1 (Phase 3)** : dépend de la Phase 2.
- **US2 (Phase 4)** : dépend de la Phase 2 ; les exemples valides (T003–T006) viennent de US1 ; les tâches de test (T009–T011) dépendent en plus de la feature 001.
- **US3 (Phase 5)** : dépend de la Phase 2 ; T018 touche `contract/README.md` créé en T007.
- **Polish (Phase 6)** : dépend de toutes les stories.

### Within Each Story

- Tests de conformité (T009–T011) avant le manifeste (T014) et l'exécution (T015).
- Exemples (T012, T013) avant le manifeste (T014).
- T007, T016 et T018 modifient le même fichier `contract/README.md` : séquentiels.

### Parallel Opportunities

- T003, T004, T005, T006 et T008 en parallèle (fichiers distincts).
- T009, T010 et T011 en parallèle (un fichier par côté, T011 réparti sur les deux : à faire après T009/T010 si les mêmes fichiers).
- T012 et T013 en parallèle.
- US1 et US3 peuvent avancer en parallèle après la Phase 2 (hors `README.md`).

## Parallel Example: User Story 2

```text
Task: "T009 test de conformité Java"            # backend
Task: "T010 test de conformité TypeScript"      # frontend
Task: "T012 exemples invalides de structure"    # contract/examples/invalid
Task: "T013 exemples invalides de valeurs"      # contract/examples/invalid
```

## Implementation Strategy

### MVP First (US1 seule)

1. Phases 1 et 2 : arborescence et `openapi.yaml`.
2. Phase 3 : README et exemples valides.
3. **STOP et valider** : relecture à froid (quickstart scénario 3). Les features 003/004/005 peuvent déjà démarrer en parallèle sur ce socle, avant la fin de la vérification mécanique si l'équipe l'accepte.

### Incremental Delivery

1. US1 : contrat lisible, exemples valides.
2. US2 : vérification mécanique des deux côtés (dépend de la feature 001).
3. US3 : historique et règle de gel.
4. Polish : relecture, approbation, gel (T022).

## Notes

- Le contrat reste indépendant du modèle de langage ; ne rien y mettre de propre à Nova Lite.
- Aucun commit sans la permission explicite de l'utilisateur ; messages de commit en français au format conventionnel.
- La tâche T002 reprend des **propositions** du plan (chemins, statuts HTTP, bornes) : les valider avec l'équipe avant T022.
