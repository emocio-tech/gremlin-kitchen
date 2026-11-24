# Implementation Plan: Génération de recettes par LLM

**Branch**: `004-recipe-generation` | **Date**: 2026-11-24 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/004-recipe-generation/spec.md`

## Summary

Sur demande de génération (`POST /api/recipes/generate`, contrat feature 002 — **figé en v1.0.0 le
2026-11-24**, mergé sur `main` — sans paramètre au MVP1), le serveur lit le garde-manger (`GET
/api/pantry`, feature 003, pas encore implémentée), interroge Nova Lite via le proxy LLM interne
(AWS App Runner, `https://g3jnmn4dyf.eu-west-3.awsapprunner.com/v1`) derrière une
interface `RecipeGenerator` dédiée (Spring AI 2.0.x / `spring-ai-openai`, configuré hors AWS SDK),
valide structurellement chaque recette candidate (Jakarta Bean Validation, contraintes du contrat :
1 à 3 recettes, titre 1-120 caractères, couverts 1-20, 7 unités fermées), relance jusqu'à 3
tentatives en cas de réponse invalide, écarte toute recette incohérente avec le garde-manger
(ingrédient absent, quantité insuffisante, unité incompatible), traduit les erreurs du fournisseur
en `SERVICE_UNAVAILABLE` (503), et renvoie à l'interface une liste de recettes conformes au contrat
ou l'une des trois erreurs figées (`GENERATION_IMPOSSIBLE` 422, `MODEL_RESPONSE_INVALID` 502,
`SERVICE_UNAVAILABLE` 503) — sans jamais appeler le vrai fournisseur dans les tests automatisés
(mocks de l'interface).

## Technical Context

**Language/Version**: Java 25 (LTS), identique au squelette (feature 001).

**Primary Dependencies**: Spring Boot 4.1.x (`spring-boot-starter-web`, déjà en place) ;
`spring-ai-openai` (Spring AI 2.0.x, compatible Spring Boot 4.0/4.1) configuré avec le `base-url`
du proxy LLM interne (`https://g3jnmn4dyf.eu-west-3.awsapprunner.com/v1`) et le modèle `nova-lite` ;
`spring-boot-starter-validation` (Jakarta Bean Validation) pour la validation structurelle des
recettes candidates. Pas de bibliothèque de retry dédiée (boucle bornée explicite, cf. research.md).

**Storage**: Aucune nouvelle persistance (N/A) ; lecture seule du garde-manger déjà stocké en H2 par
la feature 003. Aucune recette n'est persistée (réponse éphémère).

**Testing**: JUnit 5 + Mockito (`spring-boot-starter-test`, déjà en place) ; tous les tests mockent
l'interface `RecipeGenerator`, aucun appel réseau réel vers le proxy LLM, avec ou sans clé configurée
(principe II de la constitution, FR-021).

**Target Platform**: Poste de développement local (identique à la feature 001) ; appel sortant HTTP
vers `g3jnmn4dyf.eu-west-3.awsapprunner.com` uniquement lors d'une utilisation réelle (hors tests).

**Project Type**: Application web (backend uniquement pour cette feature ; l'écran consommateur est
la feature 005).

**Performance Goals**: Délai maximal de 60 s par tentative (configurable), jusqu'à 3 tentatives
(délai total pire cas ~180 s, acceptable pour un MVP à usage local et unique) ; SC-002 : au moins
8 générations réussies sur 10 avec le vrai modèle.

**Constraints**: Aucun appel réseau réel dans les tests (constitution, principe II) ; clé jamais
versionnée ni journalée (FR-007, FR-009) ; aucune donnée personnelle transmise au modèle (seul le
garde-manger) ; limite configurable de générations par durée pour protéger le budget (FR-022).

**Scale/Scope**: Un seul utilisateur, un seul garde-manger (feature 003) ; 3 recettes par demande
par défaut (configurable) ; aucune préférence ni demande libre au MVP1 (US hors périmètre, cf.
Assumptions du spec).

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principe | Évaluation |
|---|---|
| I. Tranches verticales démontrables | **Conforme.** Cette feature livre une tranche complète côté serveur (endpoint de génération, LLM réel, validation, cohérence) démontrable indépendamment (quickstart.md), s'intégrant à la tranche visible de la feature 005. Le contrat back/front (feature 002) est désormais **figé en v1.0.0** (`contract/openapi.yaml`, mergé sur `main` le 2026-11-24) ; cette feature le consomme tel quel, sans le redéfinir. |
| II. LLM derrière une interface (NON-NEGOTIABLE) | **Conforme par construction.** L'interface `RecipeGenerator` (contracts/recipe-generator-interface.md) isole tout appel au modèle ; une seule implémentation réelle (proxy LLM interne/Spring AI), des mocks dans les tests (aucun stub applicatif, conformément à l'amendement constitution v2.0.0). Aucune API de catalogue de recettes utilisée (FR-018). |
| III. Réponses LLM non fiables, sécurité alimentaire côté back | **Conforme par construction.** Validation structurelle systématique avant usage (FR-010), nouvelle tentative bornée (FR-011/FR-012), contrôle de cohérence garde-manger indépendant du LLM (FR-013/FR-014). Le contrôle des allergènes déclarés relève du jalon 48h (hors périmètre ici, spec Assumptions) ; rien dans ce plan n'empêche son ajout ultérieur. |
| IV. Tests et spec-driven development | **Conforme.** Chaque FR de la spec est prévue couverte par au moins un test (tasks.md, à générer par `/speckit-tasks`) ; validation de structure, retry, cohérence et erreurs fournisseur sont chacun testables par mock, sans dépendance à un service externe réel. |
| V. Code propre et conventions | **Conforme.** Package dédié `generation` (back, Java, Clean Code/Effective Java) ; aucun impact frontend dans cette feature (feature 005). Identifiants en anglais, documentation en français. |

Aucune violation : la section Complexity Tracking reste vide.

**Post-Phase 1 re-check** : le design (interface `RecipeGenerator`, mapping d'erreurs fournisseur,
modèle de données en mémoire) ne modifie aucune des évaluations ci-dessus ; aucune nouvelle
violation introduite. Le choix proxy LLM interne/Spring AI reste une implémentation interchangeable
derrière l'interface, conforme au principe II.

## Project Structure

### Documentation (this feature)

```text
specs/004-recipe-generation/
├── plan.md              # This file (/speckit-plan command output)
├── research.md          # Phase 0 output (/speckit-plan command)
├── data-model.md        # Phase 1 output (/speckit-plan command)
├── quickstart.md        # Phase 1 output (/speckit-plan command)
├── contracts/           # Phase 1 output (/speckit-plan command)
│   ├── recipe-generator-interface.md
│   └── provider-error-mapping.md
└── tasks.md             # Phase 2 output (/speckit-tasks command - NOT created by /speckit-plan)
```

### Source Code (repository root)

```text
backend/
├── src/
│   ├── main/
│   │   ├── java/com/gremlinkitchen/backend/
│   │   │   ├── generation/
│   │   │   │   ├── spi/
│   │   │   │   │   ├── RecipeGenerator.java
│   │   │   │   │   ├── RawGenerationResult.java
│   │   │   │   │   └── ProviderErrorCause.java
│   │   │   │   ├── llmproxy/
│   │   │   │   │   └── LlmProxyRecipeGenerator.java
│   │   │   │   ├── GenerationService.java        # orchestration : pantry → generate → validate → consistency → map errors
│   │   │   │   ├── RecipeResponseValidator.java  # validation structurelle (Bean Validation + règles explicites)
│   │   │   │   ├── PantryConsistencyChecker.java # ingrédient absent / quantité insuffisante / unité incompatible
│   │   │   │   ├── GenerationController.java     # endpoint HTTP conforme au contrat feature 002
│   │   │   │   └── GenerationProperties.java     # @ConfigurationProperties (fournisseur, tentatives, délai, limite)
│   │   │   └── pantry/                            # propriété de la feature 003, consommée en lecture seule ici
│   │   └── resources/
│   │       └── application.properties             # valeurs non secrètes (base-url, modèle, limites)
│   └── test/
│       └── java/com/gremlinkitchen/backend/generation/
│           ├── GenerationServiceTest.java          # mocks RecipeGenerator (retry, cohérence, erreurs)
│           ├── RecipeResponseValidatorTest.java
│           └── PantryConsistencyCheckerTest.java
└── (configuration locale de la clé : fichier non versionné, cf. .gitignore)
```

**Structure Decision**: Nouveau package `backend/.../generation/` dans le projet Spring Boot
existant (feature 001), sans nouveau projet ni module. L'interface `RecipeGenerator` et son
implémentation réelle sont isolées dans des sous-packages dédiés (`spi/`, `llmproxy/`) pour que
le `GenerationService` (orchestration, validation, cohérence) ne dépende que de l'abstraction,
conformément au principe II. Le package `pantry/` de la feature 003 est consommé en lecture seule,
non modifié par cette feature. Aucune modification du frontend (feature 005 s'y connecte via le
contrat HTTP, non redéfini ici).

## Complexity Tracking

*Aucune violation de la Constitution Check : section sans objet.*
