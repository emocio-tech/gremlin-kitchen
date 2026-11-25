# Implementation Plan: Écran de génération de recettes

**Branch**: `005-recipe-screen` | **Date**: 2026-11-24 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/005-recipe-screen/spec.md`

## Summary

Sur la page principale, sous le garde-manger, un bouton « Générer des recettes » appelle `POST /api/recipes/generate` (contrat feature 002). L'écran affiche un indicateur de chargement, désactive le bouton pendant l'attente, puis rend la liste de cartes de recettes ou un message d'erreur propre à la cause (`GENERATION_IMPOSSIBLE`, `MODEL_RESPONSE_INVALID`, `SERVICE_UNAVAILABLE`). Frontend uniquement : aucune modification du back ni du contrat.

Approche technique : une feature Angular `features/recipes/` (sous-dossiers `components/`, `services/`) suivant l'architecture de CLAUDE.md : un service d'appel HTTP, un service d'état à signals (machine à états `idle | loading | success | error`), des composants de rendu « dumb » (panneau de génération, carte de recette). La page `HomeComponent` relie l'état au panneau et lui transmet l'état du garde-manger (feature 003) par `input()`, ce qui découple 005 de 003.

## Technical Context

**Language/Version**: TypeScript, Angular 22, Node.js 24 LTS

**Primary Dependencies**: Angular (`HttpClient`, signals, control flow `@if/@for/@switch`), RxJS ; aucune nouvelle dépendance

**Storage**: N/A (aucune persistance : un rechargement efface la liste)

**Testing**: Vitest via `ng test --watch=false` ; `HttpTestingController` pour mocker le back (pas de vrai serveur, pas de vrai LLM) ; exemples de `contract/examples/valid/` réutilisés comme fixtures

**Target Platform**: Navigateur desktop et mobile, exécution locale (`ng serve`, back sur `http://localhost:8080`)

**Project Type**: Application web (partie frontend uniquement)

**Performance Goals**: indicateur de chargement visible < 1 s après le clic (SC-002) ; un seul appel pour un double clic (SC-004)

**Constraints**: textes en français ; accessibilité clavier + lecteur d'écran (FR-011) ; aucun détail technique affiché ; tolérance à une réponse non conforme (FR-010)

**Scale/Scope**: 1 page, 1 bouton, 1 à 3 recettes par réponse

Aucun point « NEEDS CLARIFICATION » : les choix laissés au plan par la spec sont tranchés dans [research.md](research.md).

## Constitution Check

*GATE: passe avant Phase 0, revérifiée après Phase 1.*

| Principe | Évaluation |
|---|---|
| I. Tranches verticales | OK : l'écran complète le parcours démontrable du MVP1 (garde-manger → clic → recettes), cf. SC-007. |
| II. LLM derrière une interface | OK : le front ne touche jamais le LLM ; il appelle le back. Les tests mockent le back HTTP, aucun LLM réel. |
| III. Réponses LLM non fiables / allergènes côté back | OK : le front n'a aucune logique de validation métier (FR-009). Il vérifie seulement la forme de la réponse pour ne pas planter (FR-010). |
| IV. Tests et SDD | OK : chaque FR/SC est couvert par un test (cf. [quickstart.md](quickstart.md)). |
| V. Code propre et conventions | OK : identifiants en anglais, feature autonome lazy-loadée, composants de rendu, logique et HTTP dans les services, état en signals privés exposés en lecture seule. |

Contraintes techniques : pas de Docker/AWS, aucun secret. Aucune violation → pas de Complexity Tracking.

**Re-check post-design** : inchangé, toujours conforme.

## Project Structure

### Documentation (this feature)

```text
specs/005-recipe-screen/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── ui-contract.md
└── tasks.md             # produit par /speckit-tasks (non créé ici)
```

### Source Code (repository root)

```text
frontend/src/app/
├── core/
│   └── contract/
│       └── recipe.models.ts              # types TS Recipe, Ingredient, ApiError… (miroir du contrat)
├── features/
│   ├── home/
│   │   └── pages/
│   │       └── home/                                   # page routable existante, déplacée ici (route '' inchangée)
│   │           ├── home.component.{ts,html}            # modifié : injecte l'état de génération, relie les composants
│   │           └── home.component.spec.ts
│   └── recipes/
│       ├── components/                                 # composants « dumb » (inputs/outputs, aucun service)
│       │   ├── recipe-generation-panel/                # bouton, indicateur, erreur, liste
│       │   │   ├── recipe-generation-panel.component.{ts,html}
│       │   │   └── recipe-generation-panel.component.spec.ts
│       │   └── recipe-card/                            # rendu d'une recette
│       │       ├── recipe-card.component.{ts,html}
│       │       └── recipe-card.component.spec.ts
│       └── services/
│           ├── recipe-generation-api/                  # POST /api/recipes/generate + mapping d'erreurs
│           │   ├── recipe-generation-api.service.ts
│           │   └── recipe-generation-api.service.spec.ts
│           ├── recipe-generation-state/                # signals : status, recipes, error ; generate()
│           │   ├── recipe-generation-state.service.ts
│           │   └── recipe-generation-state.service.spec.ts
│           └── recipe-error-messages/                  # code d'erreur → message français
│               ├── recipe-error-messages.ts
│               └── recipe-error-messages.spec.ts
```

**Structure Decision**: chaque feature est découpée en `pages/` (composants routables), `components/` (composants « dumb ») et `services/`, avec un sous-dossier par page, composant ou service. Aucun composant de `recipes` n'est routable : la feature n'a donc pas de `pages/`. `RecipeGenerationPanel` et `RecipeCard` sont purement présentationnels ; la page `home` injecte `RecipeGenerationStateService` (fourni dans les `providers` de la page, pas en `root`) et relie état, entrées et sortie `generateRequested` du panneau. Types partagés du contrat dans `core/contract/`. La page `home` existante est déplacée vers `features/home/pages/home/` pour appliquer la même convention (route et lazy loading mis à jour dans `app.routes.ts`).

## Complexity Tracking

Aucune violation à justifier.

> **Note d'implémentation (2026-11-25)** : la page principale étant `PantryComponent` (`features/pantry/pages/pantry/`), le panneau y est intégré ; `HomeComponent` (route `health`) n'est ni déplacé ni modifié. Timeout client porté à 200 s (> 3 tentatives × 60 s du back, feature 004).
