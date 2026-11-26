# Implementation Plan: Socle front et navigation pour le jalon 48h

**Branch**: `010-front-foundation` | **Date**: 2026-11-25 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/010-front-foundation/spec.md`

## Summary

Poser le socle front commun aux features 007, 008 et 009, sans fonctionnalité métier : une coque (en-tête + navigation Garde-manger / Profil / Recettes, chaque destination chargée à la demande, page introuvable, erreur de chargement de destination), une adresse d'API unique par environnement (jeton `API_BASE_URL` alimenté par `environments/`), une gestion partagée du chargement et des erreurs (`createApiCall`, classement et messages d'erreur dans `core/api/`, deux composants dans `shared/`), et la migration du panneau de génération de 005 vers la destination « Recettes », qui relit elle-même le garde-manger à chaque ouverture. Le contrat 1.0.0 et le back ne changent pas. Décisions détaillées : [research.md](research.md).

## Technical Context

**Language/Version**: TypeScript ~6.0, Angular 22.3 (composants autonomes, signals, `OnPush`), Node.js 24 LTS

**Primary Dependencies**: `@angular/router`, `@angular/common/http`, `rxjs` ~7.8 (déjà présents) ; aucune dépendance ajoutée

**Storage**: N/A (aucune persistance)

**Testing**: Vitest via `ng test --watch=false` (builder `@angular/build:unit-test`), `HttpTestingController`, `provideRouter`

**Target Platform**: navigateur de bureau et mobile (≥ 320 px), exécution locale (`ng serve`)

**Project Type**: application web (front Angular seul touché ; back et `contract/` inchangés)

**Performance Goals**: aucun objectif chiffré ; chaque destination est un chunk chargé au premier accès

**Constraints**: zéro changement de comportement visible du garde-manger, de la santé et de 005 ; aucun test supprimé ni affaibli ; aucun lint outillé ; budgets de build existants (initial 500 kB / 1 MB, style de composant 4 kB / 8 kB) ; textes visibles en français, identifiants en anglais

**Scale/Scope**: 3 destinations + santé + introuvable ; ~10 nouveaux fichiers source, 3 services d'API modifiés pour l'URL, 1 page migrée

Aucun `NEEDS CLARIFICATION` restant.

## Constitution Check

*GATE: évalué avant la Phase 0 et réévalué après la Phase 1.*

| Principe | Verdict | Justification |
|---|---|---|
| I. Tranches verticales | **Dérogation justifiée** | Couche préparatoire sans valeur utilisateur directe ; dérogation écrite dans la section Assumptions de la spec (dernière entrée), comme l'exige la Governance. Le jalon 48h reste vertical via 010 + 006 + 007 + 008 + 009. Le front de 010 reste démontrable seul (navigation, génération depuis Recettes). |
| II. LLM derrière une interface | N/A | Aucun appel au LLM côté front ; aucun test n'appelle un LLM. |
| III. Réponses LLM non fiables / allergènes | Conforme | Le front ne se fie pas au corps reçu : réponse non conforme → message générique (FR-016, déjà vrai pour 005). Aucun contrôle d'allergène ici (spec 009). |
| IV. Tests et SDD | Conforme | Chaque FR/SC est mappé à un test (tableau ci-dessous) ; workflow spec-kit suivi ; tests existants conservés. |
| V. Code propre et conventions | Conforme | Voir « Structure Decision » : `core/` / `shared/` / `features/<feature>/` respectés ; composants dumb ; état par services à signals (privé, lecture seule) ; identifiants anglais. |
| Contraintes techniques | Conforme | Local uniquement, rien de commité côté secrets (aucun secret : adresse locale seulement). |

Aucune violation hors dérogation I → pas d'entrée dans Complexity Tracking.

**Réévaluation après Phase 1** : inchangée. Deux points d'attention pour la revue, relevés lors de la conception : (a) `core/contract/recipe.models.ts` importe déjà `Unit` depuis `features/pantry/` (antérieur à cette feature, non traité ici) ; (b) la feature `recipes` ne doit pas importer `features/pantry/` : le type minimal du garde-manger y est déclaré localement (research D7).

## Project Structure

### Documentation (this feature)

```text
specs/010-front-foundation/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── ui-contracts.md
└── tasks.md             # produit par /speckit-tasks (non créé ici)
```

### Source Code (repository root)

Seul `frontend/` change (back et `contract/` inchangés). Nouveaux fichiers marqués `+`, modifiés `~`.

```text
frontend/
├── angular.json                                  ~ fileReplacements (config production)
└── src/
    ├── environments/                             + (prévu par CLAUDE.md)
    │   ├── environment.ts                        + apiBaseUrl: 'http://localhost:8080'
    │   └── environment.production.ts             +
    └── app/
        ├── app.routes.ts                         ~ route parente Shell + enfants lazy
        ├── app.config.ts                         ~ withNavigationErrorHandler
        ├── app.routes.spec.ts                    ~ adapté (+ profile, recipes, introuvable)
        ├── core/
        │   ├── config/
        │   │   ├── api-base-url.ts               + jeton API_BASE_URL
        │   │   └── api-base-url.spec.ts          +
        │   ├── api/
        │   │   ├── api-error.ts                  + ApiError, toApiError
        │   │   ├── api-error-messages.ts         + messages français communs, messageFor
        │   │   ├── api-call.ts                   + createApiCall
        │   │   └── *.spec.ts                     + un spec par fichier
        │   ├── layout/
        │   │   ├── destinations.ts               + DESTINATIONS
        │   │   ├── navigation-error.service.ts   + (+ spec)
        │   │   └── shell/shell.component.{ts,html,css,spec.ts}   +
        │   └── health/health-api.service.ts      ~ URL via API_BASE_URL
        ├── shared/
        │   ├── loading-indicator/loading-indicator.component.{ts,html,spec.ts}   +
        │   └── error-message/error-message.component.{ts,html,spec.ts}           +
        └── features/
            ├── pantry/
            │   ├── pages/pantry/pantry.component.*      ~ panneau de génération retiré
            │   ├── services/pantry-api/…                ~ URL via API_BASE_URL
            │   └── services/pantry-state/…              ~ adopte createApiCall
            ├── recipes/
            │   ├── recipes.routes.ts                    +
            │   ├── pages/recipes/recipes.component.{ts,html,css,spec.ts}   +  panneau + garde-manger
            │   ├── services/recipes-pantry/recipes-pantry.service.{ts,spec.ts}   +
            │   └── services/recipe-generation-api/…     ~ URL via API_BASE_URL
            ├── profile/pages/profile/profile.component.{ts,html,spec.ts}    +
            └── not-found/pages/not-found/not-found.component.{ts,html,spec.ts}   +
```

**Structure Decision** : organisation front imposée par CLAUDE.md. La coque (unique, transverse, chargée une fois) est dans `core/layout/` ; les deux briques réutilisables sans logique métier sont dans `shared/` ; chaque écran routable est une page de sa feature (`profile`, `not-found`, `recipes`, `pantry`, `home` pour la santé). Les composants restent dumb, les appels HTTP et l'état vivent dans des services. La feature `recipes` lit le garde-manger par son propre service, sans importer `features/pantry/` (FR-026). La règle « un package par couche » du back ne s'applique pas (back non touché).

## Correspondance exigences → composants → tests

| Exigences | Composants | Tests |
|---|---|---|
| FR-001, FR-002, FR-008 | `ShellComponent`, `DESTINATIONS` | `shell.component.spec.ts` : trois liens, `aria-current` sur la destination courante, libellés |
| FR-003, FR-004, FR-007 | `app.routes.ts` | `app.routes.spec.ts` : enfants en `loadComponent`/`loadChildren`, redirection racine, `health` conservée ; rechargement : quickstart §2 |
| FR-005, FR-021 | `ProfileComponent`, `RecipesComponent` | `profile.component.spec.ts`, `recipes.component.spec.ts` |
| FR-006 | `NotFoundComponent`, route `**` | `not-found.component.spec.ts` (lien vers `/pantry`) |
| FR-009 | `NavigationErrorService`, `ShellComponent` | `navigation-error.service.spec.ts`, `shell.component.spec.ts` (chargement qui échoue + « Réessayer ») |
| FR-010, FR-011, FR-012 | `API_BASE_URL`, trois services d'API | `api-base-url.spec.ts` ; specs des 3 services avec adresse surchargée ; vérification `grep` (quickstart §4) |
| FR-013, FR-015 | `createApiCall`, `LoadingIndicator`, `ErrorMessage` | `api-call.spec.ts`, specs des deux composants |
| FR-014, FR-016, FR-018 | `toApiError`, `api-error-messages.ts` | `api-error.spec.ts` : code du contrat, injoignable, délai dépassé, code inconnu, corps non conforme |
| FR-017 | `PantryStateService`, `PantryComponent` | specs garde-manger existants inchangés (statuts et textes identiques) |
| FR-019, FR-020, FR-026 | `RecipesComponent`, `RecipesPantryService`, `PantryComponent` | `recipes.component.spec.ts` (tests de génération déplacés ; bouton désactivé si vide/indisponible ; relecture à chaque ouverture), `recipes-pantry.service.spec.ts`, `pantry.component*.spec.ts` (plus de panneau) |
| FR-022 | tous | suite complète `ng test --watch=false` |
| FR-023 | arborescence | revue + quickstart (aucun import entre features) |
| FR-024, FR-025 | textes, `contract/` | revue ; `git diff --stat -- contract backend` doit être vide |
| SC-008, SC-009 | CSS de la coque | quickstart §2 et §3 (vérification manuelle, aucun outil e2e dans le dépôt) |

## Risques et points ouverts

- **Tests existants à ajuster (admis par FR-022)** : trois specs importent des constantes `*_URL` ; elles deviennent `*_PATH` (URL complète = adresse par défaut + chemin, donc mêmes requêtes attendues). `pantry.component.spec.ts` contient les tests de génération de 005 : ils migrent vers `recipes.component.spec.ts` sans modification d'assertions. À journaliser dans `tasks.md` pour prouver qu'aucun test n'est affaibli.
- **`withNavigationErrorHandler`** (research D6) : comportement à confirmer en Angular 22 ; repli prévu (événements `NavigationError`).
- **Écart README du contrat** (research D3) : `contract/README.md` dit que l'interface « affiche `message` ». Le front ne l'affiche pas. Pas de modification ici (FR-025) ; à reporter à la spec 006.
- **Page `health`** : conserve son `<h1>Gremlin Kitchen`, qui double le nom de l'en-tête de la coque. Laissé tel quel (non-régression) ; à trancher avec l'équipe si cela gêne.

## Complexity Tracking

Aucune violation de la constitution à justifier (la dérogation au principe I est documentée dans la spec).
