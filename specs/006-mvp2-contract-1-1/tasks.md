---

description: "Task list template for feature implementation"
---

# Tasks: Gel du contrat back/front en version 1.1.0 (jalon 48h)

**Input**: Design documents from `/specs/006-mvp2-contract-1-1/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/openapi-additions.yaml, quickstart.md

**Tests**: Aucun test automatisé n'est écrit par cette feature (pas de code applicatif). Les
"tests" de chaque story sont les suites de conformité déjà existantes (`ContractExamplesTest`,
`contract-examples.spec.ts`), exécutées sur les exemples ajoutés — voir Phase 7 (US6) et
quickstart.md.

**Organization**: Les tâches sont regroupées par user story (spec.md). **Particularité de cette
feature** : toutes les stories éditent quatre fichiers partagés
(`contract/openapi.yaml`, `contract/CHANGELOG.md`, `contract/README.md`,
`contract/examples/manifest.json`). Les tâches qui éditent un de ces fichiers MUST s'exécuter dans
l'ordre des identifiants ci-dessous (même entre deux stories différentes), pour éviter des
modifications concurrentes du même fichier. Seules les tâches marquées `[P]` qui créent des
fichiers d'exemples distincts sont réellement parallélisables.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Peut s'exécuter en parallèle (fichier différent, sans dépendance non résolue)
- **[Story]**: Rattachement à une user story de spec.md (US1 à US6)
- Chemins de fichiers exacts inclus dans chaque description

## Path Conventions

Projet de contrat seul (pas de `src/`/`tests/` propre à cette feature) : tous les chemins sont sous
`contract/` à la racine du dépôt, plus les artefacts de la feature sous
`specs/006-mvp2-contract-1-1/`.

---

## Phase 1: Setup

**Purpose**: Confirmer l'état de départ avant toute modification.

- [ ] T001 Relire l'état courant de `contract/openapi.yaml` (version 1.0.0), `contract/CHANGELOG.md`, `contract/README.md` et `contract/examples/manifest.json` (15 exemples : 7 valides, 8 invalides) pour confirmer le point de départ avant tout ajout 1.1.0.

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Éléments bloquants partagés par plusieurs stories — la règle de gel du projet exige
que l'entrée de CHANGELOG précède toute autre modification (FR-001), et le code d'erreur
`INVALID_REQUEST` est réutilisé par trois stories différentes.

**⚠️ CRITICAL**: Aucune story ne démarre avant la fin de cette phase.

- [ ] T002 Ajouter l'entrée brouillon `## 1.1.0 : Gel du contrat 1.1.0 (jalon 48h)` dans `contract/CHANGELOG.md`, selon le modèle d'entrée déjà présent (motif, nature « compatible », impacts interface/serveur), statut « en relecture, non gelée » (FR-001). Dépend de : T001.
- [ ] T003 Faire passer `info.version` à `"1.1.0"` dans `contract/openapi.yaml` et mettre à jour `info.description` pour mentionner le jalon 48h (FR-002). Dépend de : T002.
- [ ] T004 Ajouter `INVALID_REQUEST` à l'énumération `ApiError.code` dans `contract/openapi.yaml` (data-model.md `ApiError.code`), code partagé par le CRUD (US2, FR-008), le profil (US3, FR-012) et l'autocomplétion (US5, FR-016). Dépend de : T003.

**Checkpoint**: Version 1.1.0 déclarée, entrée de CHANGELOG amorcée, code d'erreur partagé disponible.

---

## Phase 3: User Story 2 - Contrat du CRUD du garde-manger (Priority: P1)

**Goal**: Définir la création, la modification et la suppression d'un ingrédient du garde-manger,
identifié par un `id` technique, avec leurs erreurs (400/404/409).

**Independent Test**: Valider avec les exemples du contrat qu'une création/modification/suppression
valides sont acceptées, que les demandes invalides sont refusées pour la règle indiquée, et que
chaque erreur est conforme (spec.md US2).

- [ ] T005 [US2] Ajouter les schémas `IngredientCreateRequest` et `IngredientUpdateRequest`, et ajouter le champ facultatif `id` au schéma `Ingredient` existant, dans `contract/openapi.yaml` (data-model.md `Ingredient.id`, `IngredientCreateRequest.name`/`quantity`/`unit`, `IngredientUpdateRequest.name`/`quantity`/`unit`). Dépend de : T004.
- [ ] T006 [US2] Ajouter les chemins `POST /api/pantry/ingredients`, `PUT /api/pantry/ingredients/{id}` et `DELETE /api/pantry/ingredients/{id}` dans `contract/openapi.yaml`, référençant les schémas de T005 et les réponses d'erreur 400/404/409, selon `specs/006-mvp2-contract-1-1/contracts/openapi-additions.yaml`. Dépend de : T005.
- [ ] T007 [US2] Ajouter `INGREDIENT_NOT_FOUND` et `INGREDIENT_ALREADY_EXISTS` à l'énumération `ApiError.code` dans `contract/openapi.yaml` (data-model.md `ApiError.code`), et fixer la règle d'unicité FR-010 dans la description du schéma `Ingredient`. Dépend de : T006.
- [ ] T008 [P] [US2] Créer les exemples valides `contract/examples/valid/ingredient-create-request-valid.json`, `contract/examples/valid/ingredient-update-request-valid.json` et `contract/examples/valid/ingredient-with-id.json` (FR-019).
- [ ] T009 [P] [US2] Créer les exemples invalides `contract/examples/invalid/ingredient-create-empty-name.json`, `contract/examples/invalid/ingredient-create-non-positive-quantity.json` et `contract/examples/invalid/ingredient-create-unknown-unit.json`, chacun citant la règle violée de data-model.md `IngredientCreateRequest` (FR-008, FR-019).
- [ ] T010 [P] [US2] Créer les exemples d'erreur `contract/examples/valid/error-ingredient-not-found.json`, `contract/examples/valid/error-ingredient-already-exists.json` et `contract/examples/valid/error-invalid-request.json` (FR-008, FR-019).
- [ ] T011 [US2] Déclarer les fichiers de T008 à T010 dans `contract/examples/manifest.json` (champs `file`, `schema`, `valid`, `violatedRule`). Dépend de : T007, T008, T009, T010.
- [ ] T012 [US2] Documenter le CRUD du garde-manger (endpoints, champ `id`, règle d'unicité FR-010, erreurs) dans `contract/README.md`. Dépend de : T011.

**Checkpoint**: CRUD du garde-manger spécifié, exemplifié et documenté — vérifiable indépendamment (spec.md US2).

---

## Phase 4: User Story 3 - Profil mémorisé et déclaration d'allergènes (Priority: P1)

**Goal**: Définir la ressource `Profile` (allergènes au 48h), lue et remplacée en bloc.

**Independent Test**: Valider qu'un profil valide et un profil vide sont acceptés, qu'un profil
invalide est refusé pour la règle indiquée, et valider la forme de la réponse de lecture (spec.md US3).

- [ ] T013 [US3] Ajouter le schéma `Profile` et les chemins `GET /api/profile` / `PUT /api/profile` dans `contract/openapi.yaml` (data-model.md `Profile.allergens`), en réutilisant le code d'erreur partagé `INVALID_REQUEST` (T004), selon `specs/006-mvp2-contract-1-1/contracts/openapi-additions.yaml`. Dépend de : T012.
- [ ] T014 [P] [US3] Créer les exemples valides `contract/examples/valid/profile-valid-with-allergens.json` et `contract/examples/valid/profile-empty.json` (FR-019).
- [ ] T015 [P] [US3] Créer l'exemple invalide `contract/examples/invalid/profile-too-many-allergens.json`, citant la règle violée de data-model.md `Profile.allergens` (`maxItems`/`maxLength`) (FR-012, FR-019).
- [ ] T016 [P] [US3] Créer l'exemple de lecture `contract/examples/valid/profile-read-response.json` (profil jamais renseigné ⇒ liste vide) (FR-019, Acceptance Scenario 1 de US3).
- [ ] T017 [US3] Déclarer les fichiers de T014 à T016 dans `contract/examples/manifest.json`. Dépend de : T013, T014, T015, T016.
- [ ] T018 [US3] Documenter la ressource profil (champ `allergens`, remplacement complet sans fusion, limites FR-012, périmètre 48h vs 72h) dans `contract/README.md`. Dépend de : T017.

**Checkpoint**: Profil et allergènes spécifiés, exemplifiés et documentés — vérifiable indépendamment (spec.md US3).

---

## Phase 5: User Story 4 - Envie du moment et garantie sur les allergènes (Priority: P1)

**Goal**: Porter l'envie du moment (`craving`) dans la demande de génération, les avis facultatifs
(`notices`) dans la réponse, et documenter la garantie de non-présence d'un allergène.

**Independent Test**: Valider qu'un corps vide et un corps avec envie seule sont acceptés, qu'une
envie invalide est refusée pour la règle indiquée, et que la garantie sur les allergènes est
énoncée dans le contrat (spec.md US4).

- [ ] T019 [US4] Ajouter le champ `craving` à `GenerateRecipesRequest` et le champ `notices` à `GenerateRecipesResponse` dans `contract/openapi.yaml` (data-model.md `GenerateRecipesRequest.craving`, `GenerateRecipesResponse.notices`), et documenter la garantie d'exclusion des allergènes (FR-013, FR-014) dans la description du chemin `POST /api/recipes/generate`. Dépend de : T018.
- [ ] T020 [P] [US4] Créer les exemples valides `contract/examples/valid/generate-request-with-craving.json`, `contract/examples/valid/generate-request-craving-emoji-boundary.json` (longueur à la limite comptée en points de code Unicode, avec un émoji composite) et `contract/examples/valid/generate-response-with-notice.json` (FR-019).
- [ ] T021 [P] [US4] Créer l'exemple invalide `contract/examples/invalid/generate-request-craving-too-long.json`, citant data-model.md `GenerateRecipesRequest.craving` (`maxLength: 200`) (FR-011, FR-019).
- [ ] T022 [US4] Déclarer les fichiers de T020 à T021 dans `contract/examples/manifest.json`. Dépend de : T019, T020, T021.
- [ ] T023 [US4] Documenter `craving`, `notices` et la garantie sur les allergènes (FR-013, FR-014) dans `contract/README.md`. Dépend de : T022.

**Checkpoint**: Envie du moment et garantie allergènes spécifiées, exemplifiées et documentées — vérifiable indépendamment (spec.md US4).

---

## Phase 6: User Story 5 - Autocomplétion des ingrédients (Priority: P2)

**Goal**: Définir la demande de suggestions d'ingrédients à partir d'une saisie partielle.

**Independent Test**: Valider qu'une réponse de suggestions non vide et une réponse vide sont
conformes, et qu'une saisie absente ou trop longue est refusée (spec.md US5).

- [ ] T024 [US5] Ajouter le schéma `IngredientSuggestions` et le chemin `GET /api/pantry/ingredients/suggestions` dans `contract/openapi.yaml` (data-model.md `IngredientSuggestions.suggestions`, paramètre `query`), en réutilisant le code d'erreur partagé `INVALID_REQUEST` (T004), selon `specs/006-mvp2-contract-1-1/contracts/openapi-additions.yaml`. Dépend de : T023.
- [ ] T025 [P] [US5] Créer les exemples valides `contract/examples/valid/suggestions-non-empty.json` et `contract/examples/valid/suggestions-empty.json` (FR-019).
- [ ] T026 [P] [US5] Créer l'exemple invalide `contract/examples/invalid/suggestions-query-missing.json`, citant data-model.md `query` (`minLength: 1`) (FR-016, FR-019).
- [ ] T027 [US5] Déclarer les fichiers de T025 à T026 dans `contract/examples/manifest.json`. Dépend de : T024, T025, T026.
- [ ] T028 [US5] Documenter l'autocomplétion (endpoint, limite de suggestions FR-015, saisie hors suggestions toujours permise FR-016/FR-017) dans `contract/README.md`. Dépend de : T027.

**Checkpoint**: Autocomplétion spécifiée, exemplifiée et documentée — vérifiable indépendamment (spec.md US5).

---

## Phase 7: User Story 6 - Exemples et conformité du contrat 1.1.0 (Priority: P1)

**Goal**: Vérifier que les deux suites de conformité existantes valident l'intégralité du manifeste
1.1.0, sans régression sur les exemples 1.0.0.

**Independent Test**: Lancer les deux tests de conformité existants et vérifier qu'ils passent avec
les exemples ajoutés (spec.md US6).

- [ ] T029 [US6] Lancer la suite de conformité backend (`./mvnw test -Dtest=ContractExamplesTest`, depuis `backend/`) et confirmer que chaque entrée du manifeste (15 exemples 1.0.0 + ceux ajoutés en T011/T017/T022/T027) correspond à son `valid`/`violatedRule` déclaré (FR-020). Dépend de : T028.
- [ ] T030 [US6] Lancer la suite de conformité frontend (`ng test --watch=false --include=src/app/core/contract/contract-examples.spec.ts`, depuis `frontend/`) et confirmer un résultat identique à T029 pour chaque exemple (FR-020, SC-003). Dépend de : T029.
- [ ] T031 [US6] Vérifier que les 15 exemples 1.0.0 préexistants (`contract/examples/valid/*.json`, `contract/examples/invalid/*.json` déjà présents avant cette feature) restent inchangés et passent toujours (SC-002). Dépend de : T030.

**Checkpoint**: Conformité 1.1.0 prouvée sur les deux suites, sans régression 1.0.0 — vérifiable indépendamment (spec.md US6).

---

## Phase 8: User Story 1 (finalisation) - Gel du contrat 1.1.0

**Goal**: Geler formellement le contrat 1.1.0 une fois tout le périmètre 48h rédigé et vérifié.

**Independent Test**: Vérifier que `contract/CHANGELOG.md` porte une entrée `1.1.0` conforme et
gelée, que la version courante est 1.1.0 partout, et qu'un client 1.0.0 continue de fonctionner
(spec.md US1).

> **Note d'ordonnancement** : contrairement aux autres stories, ces tâches dépendent de
> l'achèvement de TOUTES les autres stories (T005 à T031) — c'est une exigence du processus de gel
> du projet (le CHANGELOG ne peut être marqué « gelé » qu'une fois le périmètre complet relu), pas
> une dépendance technique.

- [ ] T032 [US1] Compléter l'entrée `1.1.0` de `contract/CHANGELOG.md` (motif détaillé, impacts interface/serveur pour les quatre blocs CRUD/profil/envie/autocomplétion) et la marquer « gelée » avec la date et la mention de la relecture des trois développeurs (FR-001, FR-002). Dépend de : T005–T031.
- [ ] T033 [US1] Vérifier qu'un client 1.0.0 continue de fonctionner sans modification : rejouer `contract/examples/valid/pantry-valid.json` et `contract/examples/valid/generate-request-valid.json` contre le schéma 1.1.0 de `contract/openapi.yaml`, et confirmer que `contract/README.md` annonce la même version 1.1.0 partout (FR-003, FR-004, SC-006). Dépend de : T032.

**Checkpoint**: Contrat 1.1.0 gelé — vérifiable indépendamment (spec.md US1).

---

## Phase 9: Polish & Cross-Cutting Concerns

**Purpose**: Finitions transverses, après le gel.

- [ ] T034 [P] Documenter dans `contract/README.md` le comportement des champs inconnus (ignorés, FR-004) et les cas limites de spec.md (nouveau code d'erreur inconnu traité comme générique par un client 1.0.0, etc.).
- [ ] T035 Exécuter de bout en bout `specs/006-mvp2-contract-1-1/quickstart.md` (toutes les étapes) comme vérification finale avant de considérer la feature terminée. Dépend de : T033, T034.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)** : aucune dépendance.
- **Foundational (Phase 2)** : dépend de Setup — bloque toutes les user stories.
- **US2 (Phase 3)**, **US3 (Phase 4)**, **US4 (Phase 5)**, **US5 (Phase 6)** : dépendent de
  Foundational. **Particularité** : bien qu'organisées par story, ces quatre phases MUST s'exécuter
  dans l'ordre des IDs (T005 → T028) car elles éditent les mêmes fichiers partagés
  (`contract/openapi.yaml`, `contract/examples/manifest.json`, `contract/README.md`) — une story ne
  peut pas démarrer ses tâches qui éditent un de ces fichiers avant que la story précédente ait
  fini les siennes. Les tâches `[P]` (création de fichiers d'exemples distincts) sont les seules
  réellement parallélisables, et seulement à l'intérieur d'une même story.
- **US6 (Phase 7)** : dépend de US2+US3+US4+US5 (T005–T028), puisque sa validation porte sur les
  exemples que ces stories ont ajoutés.
- **US1 finalisation (Phase 8)** : dépend de US2+US3+US4+US5+US6 (T005–T031) — exception au
  découpage par priorité : bien que US1 soit P1, son dernier mot (le gel) ne peut venir qu'après que
  tout le périmètre 48h est rédigé et vérifié.
- **Polish (Phase 9)** : dépend de Phase 8.

### Parallel Opportunities

- Setup et Foundational n'ont pas de tâches `[P]` (chaque tâche modifie un fichier déjà modifié par
  la précédente).
- Dans chaque story (US2 à US5), les tâches de création de fichiers d'exemples (`[P]`) peuvent être
  confiées à des agents différents en parallèle, tant qu'elles ne sont pas suivies par la tâche de
  déclaration dans `manifest.json` de la même story avant que toutes ses tâches `[P]` soient
  terminées.

---

## Parallel Example: User Story 2

```bash
# Une fois T007 terminée, lancer en parallèle les créations de fichiers d'exemples :
Task: "Créer contract/examples/valid/ingredient-create-request-valid.json, ingredient-update-request-valid.json, ingredient-with-id.json (T008)"
Task: "Créer contract/examples/invalid/ingredient-create-empty-name.json, ingredient-create-non-positive-quantity.json, ingredient-create-unknown-unit.json (T009)"
Task: "Créer contract/examples/valid/error-ingredient-not-found.json, error-ingredient-already-exists.json, error-invalid-request.json (T010)"
# Puis, une fois les trois terminées, T011 les déclare toutes dans manifest.json.
```

---

## Implementation Strategy

### MVP First

La feature n'a de valeur démontrable qu'une fois au moins un bloc de contenu rédigé et son gel
process respecté : le scope MVP minimal est **Foundational (Phase 2) + US2 (Phase 3, CRUD)**, qui
peut déjà être revu et validé par les trois développeurs avant d'ajouter les blocs suivants.

### Incremental Delivery

1. Setup + Foundational → entrée CHANGELOG amorcée, version 1.1.0 déclarée.
2. US2 (CRUD) → premier bloc de contenu complet et vérifiable.
3. US3 (profil/allergènes) → deuxième bloc, complète le critère de sortie du jalon 48h.
4. US4 (envie + garantie) → troisième bloc.
5. US5 (autocomplétion, P2) → bloc complémentaire, non bloquant pour le CRUD.
6. US6 (conformité) → preuve que l'ensemble passe les deux suites existantes sans régression.
7. US1 (finalisation) → gel formel du contrat 1.1.0.
8. Polish → documentation des cas limites transverses et validation finale via quickstart.md.

---

## Notes

- Aucun code applicatif n'est modifié par cette feature : toutes les tâches portent sur
  `contract/` et les artefacts de `specs/006-mvp2-contract-1-1/`.
- Chaque champ contraint (`maxLength`, `maxItems`, `minLength`, champ facultatif) est cité par sa
  référence `data-model.md` exacte (`Entity.field`) dans au moins une tâche implémentante — ne pas
  dupliquer les valeurs dans ce fichier si `data-model.md` change.
- Committer après chaque tâche ou groupe logique (avec permission explicite de l'utilisateur,
  règle du projet).
