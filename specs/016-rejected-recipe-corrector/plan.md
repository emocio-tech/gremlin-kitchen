# Implementation Plan: Correcteur de recettes rejetées

**Branch**: `016-rejected-recipe-corrector` | **Date**: 2026-11-27 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/016-rejected-recipe-corrector/spec.md`

## Summary

Ajouter, après la génération, une étape de correction : les recettes rejetées par les contrôles du back (structure, stock, allergène) sont conservées avec leur raison et envoyées une seule fois à un second LLM (le correcteur, `claude-haiku-4-5-20251001` configurable) derrière une nouvelle interface `RecipeCorrector`. Les recettes corrigées repassent par tous les contrôles existants. Le correcteur n'est appelé que s'il manque des recettes valides, et seulement après les relances existantes du générateur ; en cas d'échec, la demande se comporte comme aujourd'hui. Contrat d'API et front inchangés.

## Technical Context

**Language/Version**: Java 25, Spring Boot 4.1.3, Spring AI 2.0.3 (`backend/pom.xml`)

**Primary Dependencies**: `spring-ai-starter-model-openai` (proxy OpenAI-compatible déjà utilisé par `LlmProxyRecipeGenerator`)

**Storage**: N/A (aucune donnée persistée par cette feature)

**Testing**: JUnit 5 + Mockito, `./mvnw test` depuis `backend/` ; `RecipeCorrector` mocké, jamais le vrai LLM

**Target Platform**: exécution locale (constitution)

**Project Type**: web-service (backend Spring Boot ; frontend Angular non touché)

**Performance Goals**: aucun chiffré dans la spec ; un seul appel correcteur par demande (FR-007)

**Constraints**: architecture MVC par couche (pas de package par feature) ; contrat 1.1.0 inchangé ; allergènes contrôlés côté back ; aucun log de contenu de recette ni d'envie

**Scale/Scope**: une étape ajoutée au flux de `GenerationService`

## Constitution Check

*Constitution v2.0.0 (`.specify/memory/constitution.md`).*

- **I. Tranches verticales** : feature purement back, démontrable de bout en bout via `POST /api/recipes/generate`. OK.
- **II. LLM derrière une interface (NON-NEGOTIABLE)** : le correcteur passe par `RecipeCorrector`, mocké dans les tests, aucun appel réel. OK.
- **III. Réponses LLM non fiables** : la sortie du correcteur est parsée et revalidée par tous les contrôles (FR-005, FR-006) ; allergènes contrôlés côté back. OK.
- **IV. Tests et SDD** : chaque FR a au moins un test unitaire (CT1 à CT13 de la spec SDD) ; le parcours reste couvert par les tests de contrôleur existants. OK.
- **V. Code propre** : identifiants en anglais, MVC par couche, documentation en français. OK.

Aucune violation. Re-vérifié après la conception (Phase 1) : inchangé.

## Project Structure

### Documentation (this feature)

```text
specs/016-rejected-recipe-corrector/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── recipe-corrector-interface.md
└── tasks.md             # créé par /speckit-tasks
```

Trace SDD (spec et décisions validées) : `docs/sdd/016-rejected-recipe-corrector/`.

### Source Code (repository root)

Package racine `backend/src/main/java/com/gremlinkitchen/backend/`, couches partagées existantes uniquement.

```text
backend/src/main/java/com/gremlinkitchen/backend/
├── model/
│   ├── RecipeValidationResult.java     # modifié : conserve la recette rejetée et la valeur fautive ; RejectionReason + ALLERGEN
│   ├── RejectedRecipe.java             # nouveau : recette + raison + valeur fautive
│   └── RawCorrectionResult.java        # nouveau : Success(recipes) / Failure(cause, détail), calqué sur RawGenerationResult
├── service/
│   ├── RecipeCorrector.java            # nouveau : interface (contrat dans contracts/)
│   ├── LlmProxyRecipeCorrector.java    # nouveau : implémentation Spring AI, modèle surchargé par appel
│   ├── RecipePromptBuilder.java        # modifié : prompts système et utilisateur du correcteur
│   ├── AllergenGuard.java              # modifié : expose l'allergène trouvé, pas seulement un booléen
│   ├── PantryConsistencyChecker.java   # modifié : rejet avec l'ingrédient fautif
│   ├── RecipeResponseValidator.java    # modifié : rejet de structure conserve la recette
│   ├── GenerationProperties.java       # modifié : modèle du correcteur
│   ├── GenerationConfiguration.java    # modifié : bean RecipeCorrector
│   └── GenerationService.java          # modifié : étape de correction (9e collaborateur)
backend/src/main/resources/application.properties   # modifié : modèle du correcteur (clé non secrète)

backend/src/test/java/com/gremlinkitchen/backend/
├── service/   # service, prompt, parsing, garde-fous ; 3 classes existantes adaptées au nouveau constructeur
└── model/     # types
```

**Structure Decision** : web-service, backend seul. Architecture MVC par couche du CLAUDE.md respectée : aucun package de feature ; seules les classes qui traversent une frontière de package sont `public`.

## Complexity Tracking

Aucune violation de constitution à justifier.
