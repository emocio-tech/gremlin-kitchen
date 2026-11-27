# Implementation Plan: Avis sur une envie partiellement irréalisable

**Branch**: `015-craving-missing-ingredient-notice` | **Date**: 2026-11-26 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/015-craving-missing-ingredient-notice/spec.md`

## Summary

Quand l'envie du moment (spec 008) évoque un ingrédient que le garde-manger ne contient pas, et que la génération produit tout de même des recettes réalisables sans lui, l'utilisatrice reçoit un avis qui le nomme, en plus des recettes. Le modèle est invité à signaler, dans sa réponse structurée déjà utilisée pour les recettes, le ou les noms d'ingrédients de l'envie qu'il n'a pas pu utiliser ; le serveur **ne lui fait jamais confiance telle quelle** : chaque nom est revérifié par rapprochement avec le contenu réel du garde-manger avant de devenir un avis (principe III de la constitution, comme le contrôle de cohérence des recettes). Le canal d'affichage est le champ `notices` du contrat, **déjà gelé en 1.1.0** et jusqu'ici inutilisé : aucune modification de contrat. Détails et alternatives : [research.md](research.md).

## Technical Context

**Language/Version**: back Java 25 / Spring Boot 4.1.3 / Spring AI 2.0.3 ; front TypeScript ~6.0 / Angular 22.3 (signals, `OnPush`), Node.js 24 LTS

**Primary Dependencies**: aucune ajoutée, aucune des deux côtés.

**Storage**: N/A : ni l'envie ni les noms rapportés ne sont persistés ni journalisés (FR-008, cohérent avec spec 008 FR-012)

**Testing**: back JUnit 5 + Mockito + `@WebMvcTest` (mocks de `RecipeGenerator`, jamais de vrai LLM) ; front Vitest via `ng test --watch=false`

**Target Platform**: exécution locale (`./mvnw spring-boot:run`, `ng serve`)

**Project Type**: application web (back + front touchés ; `contract/` inchangé)

**Performance Goals**: aucun objectif chiffré

**Constraints**: contrat gelé, aucune entrée de `CHANGELOG.md` nécessaire (réutilisation d'un champ déjà prévu, research D3) ; comportement sans envie strictement inchangé (research D6) ; aucun nouveau package back ; aucune nouvelle feature front ; textes visibles en français, identifiants en anglais

**Scale/Scope**: 6 fichiers back modifiés (aucun nouveau fichier de production, 1 nouvelle classe de test) ; 4 fichiers front modifiés

Aucun `NEEDS CLARIFICATION` restant.

## Constitution Check

*GATE: évalué avant la Phase 0 et réévalué après la Phase 1.*

| Principe | Verdict | Justification |
|---|---|---|
| I. Tranches verticales | Conforme | Une seule feature livre back + front : saisir une envie avec un ingrédient absent, générer, lire l'avis et les recettes (quickstart §3). Contrat déjà gelé, non modifié. |
| II. LLM derrière une interface | Conforme | Le signalement passe par la même interface `RecipeGenerator.generate(PantryResponse, Craving)`, inchangée dans sa signature ; seule sa réponse structurée (`RawGenerationResult.Success`) gagne un champ. Les tests simulent l'interface (`@Mock RecipeGenerator`), jamais de vrai appel. |
| III. Réponses LLM non fiables | Conforme | C'est le cœur de cette feature (research D1) : aucun nom rapporté par le modèle n'est affiché sans revérification serveur contre le garde-manger réel, exactement comme le contrôle de cohérence des recettes. |
| IV. Tests et SDD | Conforme | Chaque FR/SC est mappé à un test (section « Couverture des exigences »). |
| V. Code propre et conventions | Conforme | Voir « Structure Decision » : aucun package ajouté, composants front « dumb » inchangés dans leur rôle, état dans le service à signals existant. |
| Contraintes techniques | Conforme | Local uniquement ; aucun secret ; aucun changement de `contract/`. |

Aucune violation → pas d'entrée dans Complexity Tracking.

**Réévaluation après Phase 1** : inchangée. Point d'attention pour la revue : la spec 009 (allergènes, non livrée) prévoyait de construire elle-même l'affichage générique du champ `notices` (US5, FR-015/FR-017) ; cette feature le construit en premier et la 009 devra le réutiliser au lieu de le recréer (voir « Coordination »).

## Project Structure

### Documentation (this feature)

```text
specs/015-craving-missing-ingredient-notice/
├── plan.md               # This file (/speckit-plan command output)
├── research.md           # Phase 0 output (/speckit-plan command)
├── data-model.md         # Phase 1 output (/speckit-plan command)
├── quickstart.md         # Phase 1 output (/speckit-plan command)
└── tasks.md              # Phase 2 output (/speckit-tasks command - NOT created by /speckit-plan)
```

Pas de `contracts/` : aucune interface n'est ajoutée ou modifiée (le champ `notices` du contrat HTTP existe déjà ; voir research D3).

### Source Code (repository root)

`contract/` inchangé. Nouveaux fichiers `+`, modifiés `~`.

```text
backend/src/main/java/com/gremlinkitchen/backend/
├── controller/
│   └── GenerationController.java        ~ transmet success.notices() à GenerateRecipesResponse
├── dto/
│   └── GenerateRecipesResponse.java     ~ + champ notices (omis si vide : forme 1.0.0 inchangée)
├── model/
│   ├── RawGenerationResult.java         ~ Success + unavailableCravingIngredients (null-safe, comme recipes)
│   └── GenerationOutcome.java           ~ Success + notices (jamais sur Failure)
└── service/
    ├── RecipePromptBuilder.java          ~ système : instruction de signalement (recipes + unavailableCravingIngredients)
    ├── LlmProxyRecipeGenerator.java       ~ GeneratedRecipes + unavailableCravingIngredients, transmis au résultat brut
    ├── PantryConsistencyChecker.java      ~ + méthode publique isAvailable(String, PantryResponse) (présence seule, réutilise normalize()/findInPantry existants)
    └── GenerationService.java            ~ acceptConsistentRecipes calcule les avis : filtre de longueur, déduplication (IngredientNameNormalizer.key), vérification de présence (PantryConsistencyChecker.isAvailable), mise en forme, limite à 5 ; rien si pas d'envie ou pas de recette retenue

backend/src/test/java/com/gremlinkitchen/backend/
├── controller/
│   └── GenerationControllerContractTest.java     ~ une réponse sans avis reste identique à l'exemple 1.0.0 (notices omis)
├── service/
│   ├── RecipePromptBuilderTest.java               ~ le prompt système mentionne le champ de signalement
│   ├── LlmProxyRecipeGeneratorTest.java            ~ unavailableCravingIngredients transmis tel quel au résultat brut
│   ├── PantryConsistencyCheckerTest.java           ~ isAvailable : présent/absent, casse/accents/pluriel
│   └── GenerationServiceCravingNoticeTest.java    + cas de cette spec (voir couverture des exigences)

frontend/src/app/
├── core/contract/
│   └── recipe.models.ts                            ~ GenerateRecipesResponse.notices facultatif
└── features/recipes/
    ├── components/recipe-generation-panel/         ~ + entrée notices (dumb), affichées telles quelles, sans bloquer les recettes
    ├── pages/recipes/                              ~ relie notices depuis l'état vers le panneau
    └── services/
        ├── recipe-generation-api/                  ~ generate() retourne { recipes, notices }
        └── recipe-generation-state/                ~ + signal notices (lecture seule), remis à [] à chaque nouvel appel
```

**Structure Decision** : back en MVC par couche partagée (`controller/`, `dto/`, `model/`, `service/`), aucun package dédié à la feature. Front : tout reste dans `features/recipes/` (état et appel HTTP dans `services/`, rendu dans `components/`, câblage dans `pages/`) ; `recipe.models.ts` reste le seul fichier de `core/` touché. Aucun import entre features.

## Couverture des exigences

| Exigence | Où c'est garanti | Test |
|---|---|---|
| FR-001, FR-002 | `GenerationService.acceptConsistentRecipes` → avis calculé seulement sur succès | `GenerationServiceCravingNoticeTest` (ingrédient absent → avis + recettes affichées) |
| FR-003 | vérification de présence (`PantryConsistencyChecker.isAvailable`) avant tout avis | `GenerationServiceCravingNoticeTest` (nom rapporté mais réellement présent → aucun avis) |
| FR-004 | `IngredientNameNormalizer.key` (dédup) + `PantryConsistencyChecker.normalize`/`findInPantry` (présence) | `PantryConsistencyCheckerTest.isAvailable`, `GenerationServiceCravingNoticeTest` (variantes casse/accents/pluriel non signalées à tort) |
| FR-005 | avis calculés uniquement dans la branche succès ; `Failure` n'en porte jamais (research D5) | `GenerationServiceCravingNoticeTest` (aucune recette cohérente → message impossible seul) |
| FR-006 | `PantryConsistencyChecker` inchangé pour les recettes elles-mêmes | hérité des tests existants (spec 004/008), non modifiés |
| FR-007 | aucune logique de substitution ajoutée | revue de code (absence de code, rien à tester positivement) |
| FR-008 | aucun `LOGGER.*` touchant l'envie ou les noms rapportés | extension du test `OutputCaptureExtension` existant (spec 008) à ce nouveau chemin |
| FR-009 | bouton « générer sans envie » et champ d'envie inchangés par cette spec | tests existants de la spec 008, non modifiés |

## Coordination avec les autres features du jalon 48h

- **Spec 009 (allergènes, non livrée)** prévoit (US5, FR-015/FR-017) le même affichage générique du champ `notices` « tel que reçu, sans reformulation », pour ses propres avis (ingrédient du garde-manger ignoré pour cause d'allergène, allergène non couvert par la table de correspondances). Cette feature construit cette tuyauterie en premier (DTO `notices`, signal front, composant d'affichage) : quand la spec 009 sera implémentée, son plan devra **réutiliser** `GenerateRecipesResponse.notices`, le signal `notices` de `RecipeGenerationStateService` et l'entrée `notices` du panneau, au lieu de les recréer ; elle n'ajoute que sa propre source de messages côté `GenerationService` (une liste supplémentaire fusionnée avec celle de cette feature, dans l'ordre de production).
- **Spec 008 (déjà fusionnée)** : `RecipePromptBuilder`, `Craving`, `RecipeGenerator.generate(PantryResponse, Craving)` et le panneau de génération sont la base de cette feature ; aucune de leurs signatures publiques n'est modifiée par cette spec (seul le contenu interne de `GeneratedRecipes` et de `GenerationOutcome.Success` change).
- **Spec 007 (déjà fusionnée)** : `IngredientNameNormalizer` (déjà `public` depuis la revue de la 007) est réutilisé tel quel pour la déduplication ; aucune modification de cette classe.
