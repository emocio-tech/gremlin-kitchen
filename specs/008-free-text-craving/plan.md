# Implementation Plan: Envie du moment en texte libre

**Branch**: `008-free-text-craving` | **Date**: 2026-11-26 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/008-free-text-craving/spec.md`

## Summary

Permettre à l'utilisatrice d'orienter la génération avec une envie libre (« je veux un gâteau »), sans jamais affaiblir les contrôles serveur. Le contrat 1.1.0 (gelé, feature 006) porte déjà le champ `craving` (facultatif, `maxLength: 200` en points de code Unicode) : **aucune modification du contrat**. Côté back, `POST /api/recipes/generate` lit le corps (jusqu'ici ignoré), valide la longueur (400 `INVALID_REQUEST`), traite l'envie vide comme absente, et la transmet à l'interface `RecipeGenerator` ; un `RecipePromptBuilder` extrait de `LlmProxyRecipeGenerator` encadre toute donnée libre (envie, noms d'ingrédients) comme **valeur JSON échappée** et impose le français ; `PantryConsistencyChecker` est inchangé et s'applique à toutes les recettes. Côté front, le panneau de la page « Recettes » gagne un champ d'envie avec compteur en points de code, un message neutre de génération impossible et le bouton « Générer sans envie ». Décisions détaillées : [research.md](research.md).

## Technical Context

**Language/Version**: back Java 25 / Spring Boot 4.1.3 / Spring AI 2.0.3 ; front TypeScript ~6.0 / Angular 22.3 (signals, `OnPush`), Node.js 24 LTS

**Primary Dependencies**: aucune ajoutée. Back : `com.fasterxml.jackson.core.io.JsonStringEncoder` (déjà sur le classpath via `jackson-databind` compile) pour l'échappement des données du prompt. Front : aucune.

**Storage**: N/A : l'envie n'est ni persistée ni journalisée (FR-012)

**Testing**: back JUnit 5 + Mockito + `@WebMvcTest` + `OutputCaptureExtension` (mocks de `RecipeGenerator`, jamais de vrai LLM) ; front Vitest via `ng test --watch=false` + `HttpTestingController`

**Target Platform**: exécution locale (`./mvnw spring-boot:run`, `ng serve`)

**Project Type**: application web (back + front touchés ; `contract/` inchangé)

**Performance Goals**: aucun objectif chiffré ; le coût du modèle est borné par la limite de 200 points de code

**Constraints**: contrat gelé (règle de gel : aucun changement d'`openapi.yaml`) ; comportement sans envie strictement identique au MVP1 côté réponse HTTP ; aucun nouveau package back (cinq couches existantes + `errors/` existant) ; aucune nouvelle feature front ; textes visibles en français, identifiants en anglais

**Scale/Scope**: 3 nouveaux fichiers back (+1 classe de prompt), 5 modifiés ; 1 composant, 2 services, 1 fichier de messages et 1 fichier de modèles modifiés côté front

Aucun `NEEDS CLARIFICATION` restant (limite de longueur tranchée : voir research D1).

## Constitution Check

*GATE: évalué avant la Phase 0 et réévalué après la Phase 1.*

| Principe | Verdict | Justification |
|---|---|---|
| I. Tranches verticales | Conforme | Une seule feature livre back + front : saisir une envie, générer, lire les recettes (SC-007). Contrat déjà gelé, non modifié. |
| II. LLM derrière une interface | Conforme | L'envie passe par `RecipeGenerator.generate(pantry, craving)` ; les tests simulent l'interface (`@Mock RecipeGenerator`) ou `ChatClient` (`LlmProxyRecipeGeneratorTest`), jamais de vrai appel (FR-015). |
| III. Réponses LLM non fiables | Conforme | Validation structurelle, nouvelle tentative et contrôle de cohérence inchangés et appliqués à chaque recette ; l'envie n'atteint jamais `RecipeResponseValidator` ni `PantryConsistencyChecker` (FR-005). Données libres échappées dans le prompt (FR-008). Allergènes : contrôle porté par la spec 009, l'envie n'a aucune priorité (FR-011, test dépendant de 009). |
| IV. Tests et SDD | Conforme | Chaque FR/SC est mappé à un test (section « Couverture des exigences »). |
| V. Code propre et conventions | Conforme | Voir « Structure Decision » : MVC par couche (aucun package de feature), composants « dumb », état par service à signals, identifiants anglais. |
| Contraintes techniques | Conforme | Local uniquement ; aucun secret. |

Aucune violation → pas d'entrée dans Complexity Tracking.

**Réévaluation après Phase 1** : inchangée. Points d'attention pour la revue : (a) la signature de `RecipeGenerator` est partagée avec la spec 009 (allergènes), voir « Coordination » ; (b) `INVALID_REQUEST` est aussi ajouté par la spec 007 ; (c) `.specify/feature.json` pointait sur 010 : la sélection de la feature 008 passe par `SPECIFY_FEATURE_DIRECTORY`.

## Project Structure

### Documentation (this feature)

```text
specs/008-free-text-craving/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── craving-contracts.md
└── tasks.md             # produit par /speckit-tasks (non créé ici)
```

### Source Code (repository root)

`contract/` inchangé. Nouveaux fichiers `+`, modifiés `~`.

```text
backend/src/main/java/com/gremlinkitchen/backend/
├── controller/
│   └── GenerationController.java        ~ lit le corps (facultatif), 400 INVALID_REQUEST si corps illisible
├── dto/
│   └── GenerateRecipesRequest.java      + record (String craving), miroir du schéma du contrat
├── errors/
│   └── GenerationError.java             ~ + INVALID_REQUEST (400)
├── model/
│   └── Craving.java                     + valeur : normalisation (vide → absente), MAX_LENGTH, mesure en points de code
└── service/
    ├── GenerationService.java           ~ generate(String rawCraving) : valide d'abord, puis transmet à chaque tentative
    ├── RecipeGenerator.java             ~ generate(PantryResponse, Craving)
    ├── LlmProxyRecipeGenerator.java     ~ délègue la construction du prompt
    └── RecipePromptBuilder.java         + prompt système (français, données ≠ consignes) + prompt utilisateur (données échappées)

backend/src/test/java/com/gremlinkitchen/backend/
├── controller/
│   ├── GenerationControllerContractTest.java   ~ generate(any())
│   └── GenerationControllerCravingTest.java    + exemples du contrat via MockMvc, 400, corps absent
├── model/
│   └── CravingTest.java                        + vide/espaces, points de code, bornes, cohérence avec le contrat
└── service/
    ├── GenerationServiceTest.java              ~ signature à deux arguments
    ├── GenerationServiceCravingTest.java       + cas US1 à US4, FR-005/010/012
    ├── LlmProxyRecipeGeneratorTest.java        ~ signature ; prompt capturé
    └── RecipePromptBuilderTest.java            + échappement, français, absence de mention sans envie

frontend/src/app/
├── core/contract/
│   └── recipe.models.ts                         ~ GenerateRecipesRequest, CRAVING_MAX_LENGTH, GenerationError += INVALID_REQUEST
└── features/recipes/
    ├── components/recipe-generation-panel/      ~ champ, compteur, bouton « Générer sans envie » (dumb)
    ├── pages/recipes/                           ~ relie le panneau au service d'état
    └── services/
        ├── recipe-error-messages/               ~ message neutre, message INVALID_REQUEST
        ├── recipe-generation-api/               ~ generate(craving?), 400 → INVALID_REQUEST
        └── recipe-generation-state/             ~ signals craving, compteur, « envoyée », generateWithoutCraving()
```

**Structure Decision** : back en MVC par couche partagée (`controller/`, `dto/`, `model/`, `service/`) ; `errors/` préexiste (4e constante d'enum seulement). Aucun package dédié à la feature. Front : tout reste dans `features/recipes/` (état et appels HTTP dans `services/`, rendu dans `components/`, câblage dans `pages/`) ; la constante de limite vit dans `core/contract/` avec les autres types du contrat. Aucun import entre features.

## Couverture des exigences

| Exigence | Où c'est garanti | Test |
|---|---|---|
| FR-001, FR-013 | champ dans le panneau ; l'envie reste après erreur (état) | `recipe-generation-panel.component.spec.ts`, `recipe-generation-state.service.spec.ts` |
| FR-002, FR-003, FR-014 | `GenerateRecipesRequest` facultatif, `Craving.of` | `CravingTest`, `GenerationControllerCravingTest` (corps `{}`, absent, espaces) |
| FR-004, FR-017 | `RecipePromptBuilder` | `RecipePromptBuilderTest`, `GenerationServiceCravingTest` (mock reçoit l'envie) |
| FR-005, FR-011 | `PantryConsistencyChecker` inchangé ; l'envie ne le traverse pas | `GenerationServiceCravingTest` (« ignore le garde-manger » + ingrédient absent → rejet) ; allergènes : test de la spec 009 |
| FR-006, SC-004 | `Craving.isTooLong`, 400 `INVALID_REQUEST` | `CravingTest` (200 accepté / 201 refusé, émoji composite), exemples `generate-request-craving-*` |
| FR-007 | compteur en points de code, bouton désactivé | `recipe-generation-state.service.spec.ts`, spec du panneau, spec de conformité (limite = contrat) |
| FR-008, FR-009, SC-006 | échappement JSON des données libres | `RecipePromptBuilderTest` (≥ 10 envies spéciales/injection), `GenerationControllerCravingTest` |
| FR-010, FR-016, SC-005 | 422 inchangé ; message neutre et bouton côté front | `GenerationServiceCravingTest`, specs du panneau et de l'état |
| FR-012 | aucune trace dans les journaux, aucune persistance | `GenerationServiceCravingTest` (`OutputCaptureExtension`) |
| FR-015 | mocks uniquement | tous les tests back |
| SC-001, SC-007 | manuel | [quickstart.md](quickstart.md) |

## Coordination avec les autres features du jalon 48h

- **Spec 009 (allergènes)** modifie aussi `RecipeGenerator.generate(...)` pour transmettre les allergènes. Quel que soit l'ordre de fusion, la seconde feature ajoute son paramètre à la signature de la première ; `RecipePromptBuilder` est le point unique où ajouter les allergènes, avec le même échappement (FR-008 : « allergènes du profil » sont des données).
- **Spec 007 (CRUD garde-manger)** ajoute aussi `INVALID_REQUEST` à `GenerationError` et à la classification d'erreurs front : la constante et le type sont strictement additifs, un conflit de fusion se résout en conservant les deux.
- **Spec 010** (déjà fusionnée) : `RecipesComponent` et les services de `features/recipes/` sont la base de cette feature ; les composants de `shared/` ne sont pas modifiés.
