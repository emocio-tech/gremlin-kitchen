# Implementation Plan: Gel du contrat back/front en version 1.1.0 (jalon 48h)

**Branch**: `006-mvp2-contract-1-1` | **Date**: 2026-11-25 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/006-mvp2-contract-1-1/spec.md`

**Note**: This template is filled in by the `/speckit-plan` command; its definition describes the execution workflow.

## Summary

Geler le contrat back/front en version 1.1.0 (ajouts compatibles, MINOR) pour le jalon 48h : CRUD
du garde-manger (avec identifiant `id` facultatif), ressource `Profile` mémorisée côté serveur
(allergènes), champ `craving` dans la génération, avis facultatifs (`notices`) dans la réponse de
génération, et suggestions d'autocomplétion d'ingrédients. L'approche technique consiste à écrire
d'abord l'entrée `1.1.0` de `contract/CHANGELOG.md`, puis à reporter les ajouts de schéma détaillés
dans `contracts/openapi-additions.yaml` (ce dossier) vers `contract/openapi.yaml`, à déclarer les
nouveaux exemples dans `contract/examples/manifest.json`, et à mettre à jour `contract/README.md` —
sans toucher au code backend/frontend, validé ensuite par les deux suites de conformité existantes
(`ContractExamplesTest`, `contract-examples.spec.ts`).

## Technical Context

**Language/Version**: N/A (aucun code applicatif) — contrat au format OpenAPI 3.1.0 et exemples
JSON (UTF-8). Les suites qui le valident restent Java 25 / Spring Boot 4.1.x côté backend et
Angular 22 / TypeScript côté frontend, inchangées par cette feature.

**Primary Dependencies**: `contract/openapi.yaml` (OpenAPI 3.1, schémas JSON Schema via
`components/schemas`), `contract/examples/manifest.json` (déclaration des exemples).

**Storage**: N/A (cette spec ne définit que la forme des échanges, pas la persistance — features
007/008).

**Testing**: Suites de conformité existantes, non modifiées dans leur code, seulement nourries de
nouveaux exemples : `ContractExamplesTest` (backend, `./mvnw test -Dtest=ContractExamplesTest`) et
`contract-examples.spec.ts` (frontend, `ng test --watch=false
--include=src/app/core/contract/contract-examples.spec.ts`).

**Target Platform**: N/A — document de contrat consommé par le backend et le frontend du jalon 48h
(features 007, 008, 009), exécutés en local uniquement.

**Project Type**: Contrat/documentation (artefacts sous `contract/` uniquement ; pas de structure
`src/`/`tests/` propre à cette feature).

**Performance Goals**: N/A.

**Constraints**: Tous les ajouts MUST être compatibles (MINOR, FR-003) ; l'entrée de CHANGELOG MUST
précéder tout code qui en dépend (FR-001) ; les limites de longueur MUST être exprimées en points
de code Unicode (FR-011, FR-012, FR-019, FR-020).

**Scale/Scope**: 4 blocs fonctionnels (CRUD garde-manger, profil/allergènes, envie du moment,
autocomplétion) + avis de génération ; environ 20 à 25 nouveaux exemples valides/invalides en plus
des 15 exemples 1.0.0 existants (FR-019).

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

- **I. Tranches verticales démontrables** — Déviation documentée et déjà justifiée par écrit dans
  `spec.md` (section Assumptions, dernier point) : cette spec est une couche préparatoire
  (contrat seul), sans valeur utilisateur directe isolément. Le jalon 48h reste vertical dans son
  ensemble (specs 010, 006, 007, 008, 009). Le contrat MUST rester figé au début du jalon
  (ici : son évolution 1.1.0 est gelée avant le code qui en dépend, FR-001/FR-007) → **PASS avec
  dérogation déjà actée**, reportée en Complexity Tracking pour traçabilité.
- **II. LLM derrière une interface** — Sans objet : aucune implémentation d'appel LLM dans cette
  feature ; `GenerateRecipesRequest`/`Response` ne changent que de forme d'échange. → **PASS (non
  concerné)**.
- **III. Réponses LLM non fiables, sécurité alimentaire côté back** — Le contrat formalise la
  garantie (FR-013 : aucune recette en succès ne contient un allergène du profil) sans l'implémenter
  ; la vérification réelle reste côté serveur (feature 008), conformément au principe. → **PASS**.
- **IV. Tests et spec-driven development** — Chaque règle nouvelle MUST être couverte par au moins
  un exemple validé par les deux suites de conformité existantes (FR-018 à FR-020) ; pas de
  nouveau code de test à écrire, seulement des fixtures et des entrées de manifeste. → **PASS**.
- **V. Code propre et conventions** — Identifiants de champs en anglais camelCase (`craving`,
  `allergens`, `notices`, `id`), documentation et CHANGELOG en français, conformes aux conventions
  déjà en place dans `contract/`. → **PASS**.
- **Contraintes techniques / Workflow** — Aucun secret, aucune dépendance nouvelle, exécution
  locale inchangée ; pas de commit sans permission explicite de l'utilisateur. → **PASS**.

Aucune violation non justifiée : la seule dérogation (principe I) est déjà motivée par écrit dans
`spec.md`, reprise ci-dessous en Complexity Tracking par traçabilité.

## Project Structure

### Documentation (this feature)

```text
specs/006-mvp2-contract-1-1/
├── plan.md                        # This file (/speckit-plan command output)
├── research.md                    # Phase 0 output (/speckit-plan command)
├── data-model.md                  # Phase 1 output (/speckit-plan command)
├── quickstart.md                  # Phase 1 output (/speckit-plan command)
├── contracts/
│   └── openapi-additions.yaml     # Phase 1 output : brouillon des ajouts à fusionner dans contract/openapi.yaml
├── checklists/                    # existant (spec-kit)
└── tasks.md                       # Phase 2 output (/speckit-tasks command - NOT created by /speckit-plan)
```

### Source Code (repository root)

Cette feature ne crée ni ne modifie aucun code sous `backend/src` ou `frontend/src` : elle modifie
uniquement les artefacts de contrat, à la racine du dépôt.

```text
contract/
├── openapi.yaml           # MODIFIÉ : info.version → 1.1.0, nouveaux schémas/endpoints (voir contracts/openapi-additions.yaml)
├── CHANGELOG.md            # MODIFIÉ : nouvelle entrée 1.1.0 (en premier, avant tout le reste)
├── README.md               # MODIFIÉ : nouveaux échanges, champs, erreurs, cas limites, périmètre 48h du profil
└── examples/
    ├── manifest.json       # MODIFIÉ : nouvelles entrées référençant les fichiers ci-dessous
    ├── valid/               # AJOUTS : nouveaux fichiers d'exemples valides (CRUD, profil, envie, suggestions, notices)
    └── invalid/             # AJOUTS : nouveaux fichiers d'exemples invalides (une violation de règle par fichier)
```

**Structure Decision** : tout le travail de cette feature vit sous `contract/`, conformément à
l'organisation déjà en place (pas de nouveau dossier, pas de package back/front créé). Les suites
de test qui valident ces exemples (`backend/.../ContractExamplesTest`,
`frontend/.../contract-examples.spec.ts`) existent déjà (features 001/002) et ne sont pas touchées
par cette feature, seulement exécutées pour validation (quickstart.md).

## Complexity Tracking

> **Fill ONLY if Constitution Check has violations that must be justified**

| Violation | Why Needed | Simpler Alternative Rejected Because |
|-----------|------------|-------------------------------------|
| Principe I (tranches verticales) : cette spec ne livre qu'une couche de contrat, sans valeur utilisateur directe isolément. | Le gel du contrat doit précéder tout code qui en dépend (règle du projet, cf. CLAUDE.md et principe I lui-même) ; les trois développeurs doivent pouvoir implémenter interface et serveur en parallèle à partir d'un contrat déjà stable. | Fusionner le contrat dans une des specs verticales (007/008/009) romprait le gel transversal : chaque spec verticale devrait alors répéter et resynchroniser les mêmes décisions de schéma, avec un risque de divergence entre interface et serveur. Le jalon 48h reste vertical dans son ensemble (010 + 006 + 007 + 008 + 009), seule cette spec 006 est horizontale — déjà justifié par écrit dans `spec.md` (Assumptions). |
