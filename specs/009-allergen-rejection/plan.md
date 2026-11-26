# Implementation Plan: Rejet des recettes contenant un allergène déclaré

**Branch**: `009-allergen-rejection` | **Date**: 2026-11-26 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/009-allergen-rejection/spec.md`

## Summary

Livrer le critère de sortie du jalon 48h : une allergie déclarée n'apparaît jamais dans les recettes
proposées. Approche :

- **Profil** : nouvelle ressource `/api/profile` (GET/PUT, déjà gelée dans le contrat 1.1.0), persistée
  en H2 dans une table distincte du garde-manger (elle survit aux redémarrages), allergènes
  normalisés avant mémorisation.
- **Contrôle côté back** : un `AllergenMatcher` (mots entiers, accents/casse/pluriel ignorés) piloté
  par une **table de correspondances explicite** (synonymes + exclusions) en ressource classpath ;
  `GenerationService` lit le profil (fail-closed → `SERVICE_UNAVAILABLE`), écarte du garde-manger les
  ingrédients allergènes, transmet les allergènes au LLM, puis rejette toute recette dont un
  ingrédient correspond. Rejet total → `GENERATION_IMPOSSIBLE` existant ; rejet partiel → liste réduite.
- **Avis** : `GenerationOutcome.Success` porte une liste d'avis → `notices` dans la réponse (champ déjà
  au contrat).
- **Front** : écran Profil (saisie des allergènes) dans la feature `profile` + affichage des avis
  sur l'écran Recettes.
- **Aucune modification du contrat** : tout est déjà dans `contract/openapi.yaml` 1.1.0.

## Technical Context

**Language/Version**: Java 25 / Spring Boot 4.1.x (Maven) ; Angular 22 / TypeScript, Node.js 24 LTS.

**Primary Dependencies**: Spring Web, Spring Data JPA, Spring AI (`ChatClient`, existant), Jakarta
Validation ; côté front HttpClient + signals. Aucune dépendance nouvelle.

**Storage**: H2 fichier existant (`./data/gremlin-kitchen`, `ddl-auto=update`). Nouvelle table
`profile_allergen` NON incluse dans le `DELETE` de `data.sql` (le profil survit aux redémarrages,
spec FR-001 / Assumptions).

**Testing**: JUnit 5 + AssertJ + Mockito (mock de `RecipeGenerator`, jamais de vrai LLM, FR-014) ;
`@WebMvcTest` + validation de schéma via `ContractSchemas` ; `@DataJpaTest`/`@SpringBootTest` pour la
persistance ; front Karma/Jasmine via `ng test --include=...`.

**Target Platform**: exécution locale uniquement.

**Project Type**: web-service + application Angular (tranche verticale back + front).

**Performance Goals**: contrôle d'allergène négligeable devant l'appel LLM (quelques dizaines de
recettes × ingrédients × table de ~10 groupes).

**Constraints**: contrat gelé 1.1.0 (aucun nouveau code d'erreur, aucun nouveau champ) ; MVC par
couche (pas de package par feature) ; composants Angular « dumb » ; mocks de l'interface LLM.

**Scale/Scope**: une utilisatrice, ≤ 20 allergènes (contrat), ≤ 3 recettes par réponse, ≤ 5 avis.

## Constitution Check

*GATE: passe avant Phase 0 ; re-vérifiée après Phase 1.*

- **I. Tranches verticales** : OK — back (profil, contrôle) + front (écran profil, avis) livrés
  ensemble, démontrable en < 2 min (SC-006). Contrat inchangé.
- **II. LLM derrière une interface** : OK — `RecipeGenerator` étendu (paramètre allergènes), tests par
  mocks, aucun appel réel.
- **III. Sécurité alimentaire côté back** : OK — c'est l'objet de la feature ; le prompt n'est jamais
  le seul garde-fou ; fail-closed si profil illisible.
- **IV. Tests / SDD** : OK — chaque FR/SC a au moins un test ; table testée cas par cas.
- **V. Code propre** : OK — identifiants en anglais, MVC par couche, front features/services à signals.

Aucune violation → pas de Complexity Tracking.

**Re-check post-design** : inchangé, OK (voir data-model.md, contracts/).

## Project Structure

### Documentation (this feature)

```text
specs/009-allergen-rejection/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── README.md                 # aucun changement de contrat ; correspondance FR ↔ contrat 1.1.0
│   └── allergen-table-format.md  # format de la table de correspondances (artefact interne)
└── tasks.md                      # produit par /speckit-tasks
```

### Source Code (repository root)

```text
backend/src/main/java/com/gremlinkitchen/backend/
├── controller/
│   ├── ProfileController.java            # GET/PUT /api/profile (nouveau)
│   ├── PantryExceptionHandler.java       # étendu : 400 INVALID_REQUEST du profil
│   └── GenerationController.java         # inchangé côté flux ; DTO réponse étendu
├── service/
│   ├── ProfileService.java               # lecture/remplacement, normalisation, validation
│   ├── InvalidProfileException.java      # → 400 INVALID_REQUEST
│   ├── ProfileUnreadableException.java   # lecture impossible → fail-closed
│   ├── AllergenTable.java                # charge et expose la table (synonymes, exclusions)
│   ├── AllergenMatcher.java              # correspondance mots entiers + exclusions
│   ├── AllergenGuard.java                # pantry filtré, recettes rejetées, avis (orchestre matcher)
│   ├── GenerationService.java            # étendu : profil, garde, avis, fail-closed
│   ├── RecipeGenerator.java              # étendu : allergènes en paramètre
│   ├── LlmProxyRecipeGenerator.java      # étendu : consigne « éviter ces allergènes »
│   ├── IngredientNameNormalizer.java     # étendu : jetons + pluriel (réutilisé, pas dupliqué)
│   └── GenerationConfiguration.java      # câblage des nouveaux beans
├── repository/
│   └── ProfileRepository.java
├── model/
│   ├── Profile.java                      # entité (ligne unique, collection d'allergènes)
│   └── GenerationOutcome.java            # Success porte aussi les avis
└── dto/
    ├── ProfileDto.java                   # contrat Profile
    └── GenerateRecipesResponse.java      # + notices (facultatif)

backend/src/main/resources/
└── allergen-table.txt                    # table de correspondances (voir contracts/)

backend/src/test/java/com/gremlinkitchen/backend/
├── controller/  ProfileControllerContractTest, GenerationControllerContractTest (notices)
├── service/     AllergenTableTest, AllergenMatcherTest, AllergenGuardTest, ProfileServiceTest,
│                GenerationServiceAllergenTest, LlmProxyRecipeGeneratorPromptTest
├── repository/  ProfilePersistenceTest (survit au redémarrage)
└── model/       (si besoin) 

frontend/src/app/
├── core/contract/recipe.models.ts        # + notices ; + profile.models.ts
└── features/
    ├── profile/
    │   ├── pages/profile/                # page : injecte l'état, relie les composants
    │   ├── components/allergen-editor/   # dumb : saisie/retrait, entrées/sorties
    │   └── services/                     # profile-api.service, profile-state.service
    └── recipes/
        ├── components/generation-notices/   # dumb : liste d'avis
        ├── components/recipe-generation-panel/ # étendu : reçoit notices
        └── services/                        # recipe-generation-api/state : portent {recipes, notices}
```

**Structure Decision**: web application (backend + frontend). Le back respecte l'architecture MVC par
couche partagée (aucun package dédié à la feature) ; le front place le profil dans la feature
`profile` existante (coque vide actuelle) et les avis dans la feature `recipes`, sans import
croisé entre features.

## Points d'attention

- **Base de la branche (vérifiée le 2026-11-26)** : `009-allergen-rejection` est rebasée sur
  `origin/main` (356d14a, qui contient 010, le contrat 1.1.0/006 et la spec 012) et porte en plus
  les commits de la 007 (garde-manger modifiable). Le rebase n'a changé ni le code back/front
  ni `spec.md` de la 009 : seule la spec 012 (documents uniquement) est arrivée, donc l'état du
  code décrit dans `research.md` reste exact.
- **Spec 008 (envie libre)** : toujours non fusionnée (branche `origin/008-free-text-craving`, code
  `craving` absent ici) mais elle touche les mêmes signatures (`RecipeGenerator.generate`,
  `GenerationService.generate`, prompt). Le paramètre ajouté ici est un objet
  (`GenerationContext` : allergènes, plus tard envie) plutôt qu'une liste de paramètres.
  Quelle que soit la feature qui atterrit en second, elle devra fusionner ce contexte ;
  à confirmer avant `/speckit-tasks`.
- **Spec 012 (cohérence ingrédients/étapes)** : spec seule, code non écrit ; elle changera la
  forme du résultat de l'interface LLM (`RawRecipe` avec identifiants d'association) et le
  prompt. Le filtre allergène de la 009 reste sur les ingrédients de la recette finale et ne
  dépend pas de cette association ; la 012 déclare explicitement ne pas modifier le contrôle
  d'allergènes. Prévoir un point de fusion dans `acceptConsistentRecipes`.
- **Spec 013 (serveur MCP garde-manger/allergènes)** : branche `origin/013-mcp-pantry-allergens`
  (spec et plan seulement), démarrée après la 007 ; elle réutilisera les règles du profil de la
  009 (normalisation, limites). Les règles doivent donc vivre dans `ProfileService` (une seule
  source de vérité), pas dans `ProfileController`.
