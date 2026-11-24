# Implementation Plan: Squelette technique et lancement local

**Branch**: `001-technical-skeleton` | **Date**: 2026-11-24 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/001-technical-skeleton/spec.md`

## Summary

Mettre en place le squelette exécutable de Gremlin Kitchen : un projet Spring Boot (serveur,
base H2 embarquée, vérification de santé) et un projet Angular (page d'accueil affichant l'état
du serveur), chacun lançable, buildable et testable en local via une commande documentée par
partie, sans conteneur ni service externe. Aucune fonctionnalité métier (garde-manger, recettes)
n'est implémentée ici : seule l'ossature technique et le contrat de santé minimal (`GET /api/health`)
sont livrés, pour que les features suivantes du MVP1 s'y branchent sans réorganisation.

## Technical Context

**Language/Version**: Java 25 (LTS) pour le serveur ; TypeScript 5.x / Angular 22 (composants
standalone, signals, zoneless par défaut, détection de changement OnPush par défaut) pour
l'interface.

**Primary Dependencies**: Spring Boot 4.1.x (`spring-boot-starter-web`, `spring-boot-starter-data-jpa`,
`spring-boot-starter-actuator` pour la vérification de santé), pilote H2 ; Angular CLI 22,
`HttpClient` Angular (pas de librairie HTTP tierce).

**Storage**: H2, mode fichier embarqué (`jdbc:h2:file:./data/gremlin-kitchen`), aucune installation
ni serveur externe requis. Aucune donnée métier dans cette feature (voir Key Entities du spec :
seul l'état de disponibilité est restitué, non persisté).

**Testing**: Backend — JUnit 5 + `spring-boot-starter-test` (Mockito, AssertJ), exécuté par Maven
(`mvn test`, `mvn test -Dtest=NomDeLaClasse#nomDuTest` pour un test seul). Frontend — Vitest
(défaut `ng new` depuis Angular 21, conservé en Angular 22), exécuté par Angular CLI (`ng test`
pour la suite complète) ; un test seul se lance via Vitest directement (`npx vitest run
chemin/vers/le.spec.ts`), l'intégration CLI de ce filtrage étant encore jeune côté Angular 22.

**Target Platform**: Poste de développement local (Windows en priorité, sans exclure macOS/Linux),
Node.js 24 LTS pour l'outillage frontend ; navigateur moderne pour l'interface. Aucun déploiement,
conteneur ni service cloud.

**Project Type**: Application web (frontend + backend séparés), tranche verticale du squelette
technique.

**Performance Goals**: Aucune exigence de charge à ce stade (squelette, pas de trafic réel) ; la
seule contrainte temporelle vient des critères de succès du spec : page d'accueil utilisable en
moins de 15 min après un clone propre (SC-001), bascule « indisponible » en moins de 5 s quand le
serveur est arrêté (SC-006).

**Constraints**: Fonctionnement 100 % hors-ligne (build, lancement, tests) ; aucun secret versionné ;
aucun conteneur, déploiement ni service cloud ; une procédure documentée par partie (pas de script
unique démarrant les deux parties) ; architecture frontend conforme à CLAUDE.md (`core/` / `shared/`
/ `features/`, lazy loading, services à signals).

**Scale/Scope**: Un seul développeur à la fois sur un poste ; une seule page d'accueil ; un seul
endpoint de santé ; pas d'authentification, pas de compte. Portée volontairement minimale (squelette
uniquement), dimensionnée pour que les features 002+ s'y greffent sans réorganisation (FR-012).

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principe | Évaluation |
|---|---|
| I. Tranches verticales démontrables | **Conforme.** Cette feature livre par elle-même une tranche verticale complète (serveur + interface démontrables ensemble), premier jalon 24h. Aucun contrat back/front métier n'est figé ici au-delà de la vérification de santé ; le contrat détaillé (garde-manger, recettes) reste explicitement hors périmètre (spec, Assumptions) et sera traité en feature 002. |
| II. LLM derrière une interface (NON-NEGOTIABLE) | **Non applicable.** Aucun appel LLM dans ce squelette ; aucune recette générée. Rien à concevoir ici ; le principe s'appliquera à partir de la feature de génération de recettes. |
| III. Réponses LLM non fiables, sécurité allergènes | **Non applicable.** Aucune recette ni allergène traité dans cette feature. |
| IV. Tests et spec-driven development | **Conforme.** Chaque exigence fonctionnelle (FR-001 à FR-013) est couverte par au moins un test automatisé prévu dans `tasks.md` (santé backend, affichage d'état frontend) ; le workflow spec → plan → tasks → implement est suivi. |
| V. Code propre et conventions | **Conforme.** Identifiants en anglais, documentation/commits en français. Back : Clean Code + Effective Java. Front : structure `core/` (health service global) / `features/home/` (page d'accueil), état en signals, composants de rendu uniquement. |

Aucune violation : la section Complexity Tracking reste vide.

**Post-Phase 1 re-check** : le design (contrat `GET /api/health`, service `core/health/` en
signals, H2 en mode fichier) ne modifie aucune des évaluations ci-dessus ; aucune nouvelle
violation introduite.

## Project Structure

### Documentation (this feature)

```text
specs/001-technical-skeleton/
├── plan.md              # This file (/speckit-plan command output)
├── research.md          # Phase 0 output (/speckit-plan command)
├── data-model.md        # Phase 1 output (/speckit-plan command)
├── quickstart.md        # Phase 1 output (/speckit-plan command)
├── contracts/           # Phase 1 output (/speckit-plan command)
│   └── health-check.md
└── tasks.md             # Phase 2 output (/speckit-tasks command - NOT created by /speckit-plan)
```

### Source Code (repository root)

```text
backend/
├── pom.xml
├── src/
│   ├── main/
│   │   ├── java/com/gremlinkitchen/backend/
│   │   │   ├── BackendApplication.java
│   │   │   └── health/
│   │   │       └── HealthController.java
│   │   └── resources/
│   │       └── application.properties
│   └── test/
│       └── java/com/gremlinkitchen/backend/
│           └── health/
│               └── HealthControllerTest.java
└── data/                 # fichier H2 local, ignoré par git

frontend/
├── angular.json
├── package.json
├── src/
│   └── app/
│       ├── core/
│       │   └── health/
│       │       └── health.service.ts
│       ├── shared/        # vide pour l'instant, réservé aux composants partagés futurs
│       ├── features/
│       │   └── home/
│       │       ├── home.component.ts
│       │       ├── home.component.html
│       │       └── home.component.spec.ts
│       └── app.routes.ts
└── (fichiers générés par `ng new`, config standard Angular CLI)
```

**Structure Decision**: Application web à deux projets séparés au niveau racine du dépôt,
`backend/` (Spring Boot/Maven) et `frontend/` (Angular CLI), chacun avec sa propre procédure de
build/lancement/test (cf. FR-006, FR-008 et Assumptions du spec : pas de commande unique démarrant
les deux parties). Le backend isole la vérification de santé dans un package `health/` dédié ; le
frontend isole l'état « santé serveur » dans un service `core/health/` partagé (appelé par la seule
feature `features/home/` à ce stade), conformément au découpage `core/` / `shared/` / `features/`
de CLAUDE.md — les futures features (garde-manger, recettes) s'ajouteront comme nouveaux dossiers
sous `features/` sans toucher à cette ossature.

## Complexity Tracking

*Aucune violation de la Constitution Check : section sans objet.*
