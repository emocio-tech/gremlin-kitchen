# Implementation Plan: Contrat d'échange entre l'interface et le serveur

**Branch**: `features/002-api-contract` | **Date**: 2026-11-24 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/002-api-contract/spec.md`

## Summary

Figer, avant tout code des features 003/004/005, le contrat d'échange back/front du MVP1 : lecture du garde-manger, demande de génération, réponse de recettes, format d'erreur. Approche retenue : **OpenAPI 3.1 écrit à la main (contract-first)**, dont les schémas sont du JSON Schema 2020-12, avec **exemples valides/invalides en fichiers JSON partagés**, un **manifeste** qui associe chaque exemple à son verdict attendu et à la règle violée, un **CHANGELOG** de contrat versionné, et **Swagger UI** comme outil de lecture facultatif. Un test de conformité par côté (Java, TypeScript) rejoue le manifeste contre les schémas. Détails des choix : [research.md](research.md).

## Technical Context

**Language/Version**: Aucun code applicatif ; livrables en YAML/JSON/Markdown. Les tests de conformité seront écrits en Java (JUnit, côté back) et TypeScript (côté front) lors de l'implémentation, une fois la feature 001 livrée.

**Primary Dependencies**: OpenAPI 3.1 / JSON Schema 2020-12 ; Swagger UI (lecture seule, hors build). Bibliothèques de validation à choisir à l'implémentation : une bibliothèque JSON Schema 2020-12 côté Java, une côté TypeScript (voir research.md §6).

**Storage**: Fichiers versionnés dans le dépôt (`contract/`).

**Testing**: Test de conformité des exemples (manifeste → schémas) dans chaque partie ; voir [quickstart.md](quickstart.md).

**Target Platform**: Poste de développeur, exécution locale, sans réseau pour les tests.

**Project Type**: Application web (Angular + Spring Boot) ; cette feature ne produit que le contrat partagé.

**Performance Goals**: N/A.

**Constraints**: Aucune dépendance au réseau pour valider le contrat ; aucun secret ; contrat indépendant du modèle de langage ; aucune donnée hors périmètre MVP1 (FR-016).

**Scale/Scope**: 2 opérations HTTP (+ la santé, déjà définie par la feature 001), 5 schémas métier, 1 schéma d'erreur à 3 codes, au moins 1 exemple valide par échange et au moins 8 exemples invalides.

## Constitution Check

*GATE: passe avant la Phase 0, réévalué après la Phase 1.*

| Principe | Verdict | Justification |
|---|---|---|
| I. Tranches verticales ; contrat figé au début du jalon 24h, changements explicites | OK | Cette feature est exactement ce gel ; CHANGELOG et règle de gel (FR-013/014). |
| II. LLM derrière une interface, stub dans les tests | OK | Le contrat décrit ce que le serveur renvoie à l'interface, pas l'appel au LLM ; il est indépendant du modèle. Les exemples alimentent le stub (feature 004). |
| III. Réponses LLM non fiables, allergènes côté back | OK | Le schéma de recette sert de référence de validation de la réponse du LLM ; les allergènes sont hors MVP1 (FR-016). |
| IV. Spec-driven, chaque règle couverte par un test | OK | Manifeste d'exemples + test de conformité par côté ; correspondance règle → test dans [data-model.md](data-model.md). |
| V. Code propre, identifiants en anglais, documentation en français | OK | Champs JSON, codes d'erreur et noms de fichiers en anglais ; documents en français. |
| Contraintes techniques (local, pas de secret) | OK | Aucun service externe ; Swagger UI est un outil de lecture hors build. |

**Re-évaluation après la Phase 1** : aucune violation, aucune entrée dans Complexity Tracking.

## Project Structure

### Documentation (this feature)

```text
specs/002-api-contract/
├── plan.md              # Ce fichier
├── research.md          # Phase 0 : décisions et alternatives
├── data-model.md        # Phase 1 : entités, champs, règles de validation, règle → test
├── quickstart.md        # Phase 1 : scénarios de validation de bout en bout
├── contracts/           # Phase 1 : brouillon du contrat (openapi.yaml)
└── tasks.md             # Phase 2 (/speckit-tasks, non créé ici)
```

### Source Code (repository root)

Livrables de l'implémentation (le dossier `contract/` est la source de vérité unique ; le brouillon de `specs/002-api-contract/contracts/` y est publié tel quel à l'implémentation, puis n'est plus maintenu) :

```text
contract/
├── README.md                 # Mode d'emploi, règle de gel, lecture avec Swagger UI
├── CHANGELOG.md              # Version du contrat + historique (FR-013)
├── openapi.yaml              # Opérations, schémas, erreurs
├── index.html                # Page Swagger UI (lecture seule, facultative)
└── examples/
    ├── manifest.json         # Pour chaque exemple : schéma, verdict attendu, règle violée
    ├── valid/                # pantry-valid.json, generate-request-valid.json, generate-response-multiple-recipes.json
    └── invalid/              # un fichier par cas de la User Story 2
```

Les tests de conformité vivent dans chaque partie (`backend/…`, `frontend/…`) et lisent `contract/examples/` sans le copier ; leur emplacement exact dépend de la structure créée par la feature 001.

**Structure Decision**: dossier `contract/` à la racine, neutre vis-à-vis du back et du front, choisi par l'équipe. Les exemples sont lus en place par les tests des deux côtés (FR-011, User Story 2 scénario 4).

## Complexity Tracking

Aucune violation de la constitution à justifier.
