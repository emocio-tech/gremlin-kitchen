---

description: "Task list template for feature implementation"
---

# Tasks: Squelette technique et lancement local

**Input**: Design documents from `/specs/001-technical-skeleton/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/health-check.md, quickstart.md

**Tests**: Chaque User Story exige au moins un test automatisé passant (FR-009) ; les tâches de test
sont donc incluses, écrites avant l'implémentation correspondante.

**Organization**: Tâches regroupées par user story pour permettre une implémentation et une
validation indépendantes de chacune.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Peut s'exécuter en parallèle (fichiers différents, pas de dépendance)
- **[Story]**: User story concernée (US1, US2, US3)
- Chemins de fichiers exacts dans chaque description

## Path Conventions

Application web à deux projets séparés à la racine du dépôt : `backend/` (Spring Boot/Maven) et
`frontend/` (Angular CLI), conformément à plan.md (Project Structure).

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Initialisation des deux projets

- [ ] T001 Générer le squelette Spring Boot dans `backend/` (Java 25, Maven avec wrapper `mvnw`/`mvnw.cmd`, groupe `com.gremlinkitchen.backend`, classe `backend/src/main/java/com/gremlinkitchen/backend/BackendApplication.java`) via Spring Initializr/CLI, per plan.md (Project Structure, Primary Dependencies)
- [ ] T002 [P] Ajouter les dépendances `spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-actuator` et le pilote H2 dans `backend/pom.xml`, version Spring Boot 4.1.x (research.md, "Versions et outillage backend")
- [ ] T003 [P] Générer le squelette Angular 22 dans `frontend/` (`ng new frontend --standalone --routing`, composants standalone, zoneless/OnPush par défaut, Vitest conservé) via Angular CLI, per research.md ("Versions et outillage frontend")
- [ ] T004 [P] Ajouter `backend/data/` au `.gitignore` racine (fichier H2 local à ne pas versionner, FR-011)

**Checkpoint**: Les deux projets s'initialisent et se construisent (build par défaut du générateur) avant toute configuration métier.

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Configuration transverse requise par toutes les user stories

**⚠️ CRITICAL**: Aucune tâche de user story ne démarre avant la fin de cette phase

- [ ] T005 Configurer `backend/src/main/resources/application.properties` pour H2 en mode fichier (`jdbc:h2:file:./backend/data/gremlin-kitchen`, `spring.jpa.hibernate.ddl-auto=update`), per research.md ("Base de données embarquée")
- [ ] T006 [P] Créer la structure de dossiers `frontend/src/app/core/`, `frontend/src/app/shared/` et `frontend/src/app/features/` conformément à CLAUDE.md (découpage core/shared/features)
- [ ] T007 [P] Configurer `frontend/src/app/app.routes.ts` avec une route racine chargeant `features/home` en lazy loading (`loadComponent`), per plan.md (Project Structure) et CLAUDE.md ("Lazy loading")

**Checkpoint**: Fondation prête — l'implémentation des user stories peut commencer.

---

## Phase 3: User Story 1 - Lancer l'application en local et voir qu'elle fonctionne (Priority: P1) 🎯 MVP

**Goal**: Le développeur démarre serveur et interface séparément, ouvre l'interface dans son
navigateur et voit l'état du serveur (disponible, indisponible, vérification en cours).

**Independent Test**: Depuis un clone propre, suivre `quickstart.md` §1-3 : démarrer le backend,
démarrer le frontend, constater l'affichage « serveur disponible », puis arrêter le backend et
constater le passage à « indisponible » en moins de 5 s.

### Tests for User Story 1

> **NOTE: écrire ces tests d'abord, vérifier qu'ils ÉCHOUENT avant l'implémentation**

- [ ] T008 [P] [US1] Test `returnsUpWhenServerIsHealthy` (200, `{"status":"UP"}`) dans `backend/src/test/java/com/gremlinkitchen/backend/health/HealthControllerTest.java`, per contracts/health-check.md ("Réponse — succès")
- [ ] T009 [P] [US1] Tests du composant `HomeComponent` pour les trois états affichés (`checking`, `up`, `down`) dans `frontend/src/app/features/home/home.component.spec.ts`, per data-model.md (`healthState`)

### Implementation for User Story 1

- [ ] T010 [US1] Implémenter `HealthController` exposant `GET /api/health` (200 `{"status":"UP"}` quand opérationnel, 503 `{"status":"DOWN"}` sinon) dans `backend/src/main/java/com/gremlinkitchen/backend/health/HealthController.java`, citant data-model.md (`Statut du serveur.status`) et déléguant à l'état Actuator sans exposer son format verbeux, per contracts/health-check.md (dépend de T001, T002, T005)
- [ ] T011 [US1] Implémenter `HealthService` (`providedIn: 'root'`) exposant un signal en lecture seule `healthState` à trois valeurs (`checking`, `up`, `down`), appelant `GET /api/health` via `HttpClient` avec un timeout de 3 s basculant sur `down` en cas d'absence de réponse, dans `frontend/src/app/core/health/health.service.ts`, citant data-model.md (`Statut du serveur.healthState`), per research.md ("Gestion de l'état...") (dépend de T006, T007)
- [ ] T012 [US1] Implémenter `HomeComponent` (composant « dumb », `features/home/`) affichant la page d'accueil Gremlin Kitchen et l'état exposé par `HealthService` (vérification en cours / disponible / indisponible) dans `frontend/src/app/features/home/home.component.ts` et `home.component.html` (dépend de T011)
- [ ] T013 [US1] Vérifier que l'interface reste affichée sans plantage ni écran vide quand le serveur est arrêté (FR-005), par relecture du template `home.component.html` et du traitement d'erreur HTTP dans `health.service.ts` (dépend de T011, T012)

**Checkpoint**: User Story 1 fonctionnelle et testable de façon indépendante (SC-001, SC-006).

---

## Phase 4: User Story 2 - Construire, tester et lancer via des commandes documentées (Priority: P2)

**Goal**: Un développeur ou un agent trouve dans la documentation les commandes de build, de
lancement, de test et de test seul pour chaque partie, et elles réussissent.

**Independent Test**: Suivre uniquement `quickstart.md` §4-6 (build, suite de tests complète, test
seul) sur un clone propre et obtenir un succès à chaque étape.

### Implementation for User Story 2

- [ ] T014 [P] [US2] Documenter dans `CLAUDE.md` (section "État du dépôt") les commandes de build (`./mvnw clean package`, `ng build`), de lancement (`./mvnw spring-boot:run`, `ng serve`), de test (`./mvnw test`, `ng test --watch=false`) et de test seul (`./mvnw test -Dtest=NomClasse#nomTest`, `npx vitest run chemin/vers/le.spec.ts`), per FR-013 et plan.md (Technical Context, Testing)
- [ ] T015 [P] [US2] Documenter dans le `README.md` racine les prérequis (Java 25, Maven wrapper, Node.js 24 LTS, Angular CLI 22) et la procédure de lancement par partie, per FR-007 et quickstart.md (Prérequis)
- [ ] T016 [US2] Vérifier sur un clone propre que les commandes de build des deux parties (`./mvnw clean package`, `ng build`) réussissent sans accès réseau externe (FR-010, SC-003) (dépend de T001-T013)
- [ ] T017 [US2] Vérifier que la suite de tests complète de chaque partie passe (`./mvnw test`, `ng test --watch=false`) puis qu'un test seul s'exécute isolément avec succès (`./mvnw test -Dtest=HealthControllerTest#returnsUpWhenServerIsHealthy`, `npx vitest run frontend/src/app/features/home/home.component.spec.ts`) (SC-004) (dépend de T008, T009, T016)

**Checkpoint**: User Stories 1 et 2 fonctionnent de façon indépendante.

---

## Phase 5: User Story 3 - Travailler sans dépendance externe ni secret versionné (Priority: P3)

**Goal**: Démarrer, construire et tester l'application sans conteneur, sans service cloud, sans
base de données externe et sans secret versionné.

**Independent Test**: Sur un poste sans conteneur ni compte cloud, suivre `quickstart.md` §7 et
confirmer l'absence de secret versionné.

### Implementation for User Story 3

- [ ] T018 [P] [US3] Confirmer que `.env.example` existe à la racine du dépôt et qu'il est référencé comme convention pour les secrets locaux futurs dans `CLAUDE.md`/`README.md`, per research.md ("Secrets et configuration locale")
- [ ] T019 [US3] Vérifier via `git ls-files | grep -iE '\.env$|secret|credentials'` qu'aucun secret n'est versionné (seul `.env.example` peut apparaître), per quickstart.md §7 (SC-005, FR-011) (dépend de T004, T018)
- [ ] T020 [US3] Confirmer que le lancement, le build et les tests des deux parties fonctionnent hors-ligne, sans conteneur ni service cloud (relecture de `application.properties`, `pom.xml`, `package.json` pour écarter toute dépendance réseau externe), per FR-010 (dépend de T016, T017)

**Checkpoint**: Les trois user stories fonctionnent de façon indépendante.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Validation finale transverse

- [ ] T021 Exécuter intégralement `quickstart.md` de bout en bout sur un clone propre et confirmer chaque résultat attendu (SC-001 à SC-006) (dépend de T001-T020)
- [ ] T022 [P] Relire `CLAUDE.md` et `README.md` pour confirmer que FR-013 est satisfait (commandes de build, lint si outillé, test documentées) (dépend de T014, T015)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: Aucune dépendance — démarre immédiatement
- **Foundational (Phase 2)**: Dépend de Setup — BLOQUE toutes les user stories
- **User Story 1 (Phase 3)**: Dépend de Foundational — aucune dépendance aux autres stories
- **User Story 2 (Phase 4)**: Dépend de Foundational ; T016-T017 dépendent de l'implémentation US1 (T001-T013) car ils valident build/tests des composants déjà écrits
- **User Story 3 (Phase 5)**: Dépend de Foundational ; T020 dépend de T016-T017 (US2)
- **Polish (Phase 6)**: Dépend de toutes les user stories précédentes

### User Story Dependencies

- **User Story 1 (P1)**: Indépendante après Foundational — MVP
- **User Story 2 (P2)**: Documentation (T014-T015) indépendante ; vérifications (T016-T017) nécessitent que US1 soit implémentée pour avoir quelque chose à construire/tester
- **User Story 3 (P3)**: Vérifications (T018-T020) nécessitent que US1/US2 soient en place pour confirmer l'absence de dépendance externe et de secret sur l'ensemble du squelette

### Parallel Opportunities

- T002, T003, T004 en parallèle après T001
- T006, T007 en parallèle (Foundational)
- T008, T009 en parallèle (tests US1, fichiers différents)
- T014, T015, T018 en parallèle (documentation, fichiers différents)
- T022 en parallèle avec T021 une fois T014-T015 terminés

---

## Parallel Example: User Story 1

```bash
# Lancer les deux tests de User Story 1 en parallèle (fichiers différents) :
Task: "Test returnsUpWhenServerIsHealthy dans backend/src/test/java/.../HealthControllerTest.java"
Task: "Tests des trois états dans frontend/src/app/features/home/home.component.spec.ts"
```

---

## Implementation Strategy

### MVP First (User Story 1 uniquement)

1. Compléter Phase 1 : Setup
2. Compléter Phase 2 : Foundational (CRITIQUE — bloque toutes les stories)
3. Compléter Phase 3 : User Story 1
4. **STOP et VALIDER** : exécuter `quickstart.md` §1-3 de façon indépendante
5. Démonstration possible dès cette étape (premier jalon 24h)

### Incremental Delivery

1. Setup + Foundational → fondation prête
2. User Story 1 → valider indépendamment → démo (MVP)
3. User Story 2 → valider indépendamment (build/tests documentés et fiables)
4. User Story 3 → valider indépendamment (hors-ligne, aucun secret)
5. Polish → validation transverse finale (`quickstart.md` complet)

## Notes

- [P] = fichiers différents, pas de dépendance
- [Story] = traçabilité vers la user story du spec
- Écrire les tests avant l'implémentation (T008/T009 avant T010/T012) et vérifier qu'ils échouent d'abord
- Pas de commit sans permission explicite de l'utilisateur (CLAUDE.md, "Gestion de versions")
