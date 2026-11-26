---

description: "Liste des tâches : Avis sur une envie partiellement irréalisable"
---

# Tasks: Avis sur une envie partiellement irréalisable

**Input**: documents de conception de `/specs/015-craving-missing-ingredient-notice/` ([plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [quickstart.md](quickstart.md))

**Tests**: obligatoires (constitution IV) : écrits avant le code de chaque story, jamais d'appel au vrai LLM (mocks de `RecipeGenerator`).

**Organisation**: par user story. `contract/` n'est **pas** modifié (research D3 : réutilisation du champ `notices` déjà gelé en 1.1.0). Rappel : aucun commit sans permission explicite de l'utilisateur.

## Format: `[ID] [P?] [Story] Description`

- **[P]** : parallélisable (fichiers différents, aucune dépendance en cours)
- Chemins : back `backend/src/main/java/com/gremlinkitchen/backend/` (noté `B/`), tests back `backend/src/test/java/com/gremlinkitchen/backend/` (noté `BT/`), front `frontend/src/app/` (noté `F/`)

---

## Phase 1: Setup

- [X] T001 Vérifier la base saine avant de modifier : `./mvnw test` (depuis `backend/`) et `ng test --watch=false` (depuis `frontend/`) passent ; noter tout échec préexistant sans le corriger.

---

## Phase 2: Foundational (bloque toutes les stories)

**But** : plomberie commune (vérification de présence, champs de transport internes, champ de réponse exposé). Aucun comportement visible : tous les nouveaux champs restent vides tant que la Phase 3 n'est pas faite.

- [X] T002 [P] Écrire dans `BT/service/PantryConsistencyCheckerTest.java` les tests de la nouvelle méthode publique `isAvailable(String name, PantryResponse pantry)` : un nom présent exactement renvoie vrai ; des variantes de casse/accents/pluriel du même nom renvoient vrai (même rapprochement que les ingrédients de recette) ; un nom absent renvoie faux (data-model.md « Vérification et mise en forme », étape « Vérification de présence »).
- [X] T003 Implémenter `isAvailable` dans `B/service/PantryConsistencyChecker.java` en réutilisant les méthodes privées existantes `normalize()`/`findInPantry()` (aucune duplication de logique) jusqu'à faire passer T002.
- [X] T004 [P] Écrire dans `BT/service/LlmProxyRecipeGeneratorTest.java` un test : une `GeneratedRecipes` construite avec une liste non vide de `unavailableCravingIngredients` la transmet telle quelle dans `RawGenerationResult.Success.unavailableCravingIngredients()` ; une liste `null` donne une liste vide, comme pour `recipes` aujourd'hui (data-model.md « Réponse interne du modèle », champ `GeneratedRecipes.unavailableCravingIngredients`).
- [X] T005 Implémenter : ajouter `List<String> unavailableCravingIngredients` à l'enregistrement `GeneratedRecipes` de `B/service/LlmProxyRecipeGenerator.java` ; ajouter le même champ, null-safe comme `recipes`, à `Success` dans `B/model/RawGenerationResult.java` (data-model.md « Résultat brut ») ; faire transiter la valeur dans `LlmProxyRecipeGenerator.generate()` jusqu'à faire passer T004.
- [X] T006 [P] Écrire dans `BT/controller/GenerationControllerContractTest.java` un test : une réponse de succès sans avis sérialise un JSON **sans** la clé `notices` (identique octet pour octet à `contract/examples/valid/generate-response-multiple-recipes.json`), conformément à data-model.md « Réponse exposée ».
- [X] T007 Implémenter : ajouter `List<String> notices` à `B/dto/GenerateRecipesResponse.java` avec omission à la sérialisation quand vide (`@JsonInclude(NON_EMPTY)` ou équivalent) ; ajouter le même champ à `Success` dans `B/model/GenerationOutcome.java` (jamais sur `Failure`, data-model.md « Résultat de génération ») ; adapter `B/controller/GenerationController.java` pour transmettre `success.notices()` jusqu'à faire passer T006.
- [X] T008 [P] Dans `F/core/contract/recipe.models.ts`, ajouter `notices?: readonly string[]` à `GenerateRecipesResponse` (data-model.md « Réponse exposée »).

**Checkpoint** : `./mvnw test` et `ng test --watch=false` verts ; comportement HTTP et UI strictement inchangés (tous les nouveaux champs restent vides en pratique).

---

## Phase 3: User Story 1 - Être prévenue quand l'envie n'est pas respectée, sans perdre les recettes (P1) 🎯 MVP

**Goal**: quand l'envie mentionne un ingrédient confirmé absent du garde-manger et que la génération produit des recettes réalisables, un avis le nomme, affiché aux côtés des recettes.

**Independent Test**: avec un garde-manger sans poulet, un mock de `RecipeGenerator` renvoyant `unavailableCravingIngredients: ["poulet"]` et des recettes cohérentes sans poulet ; vérifier l'avis exact et l'affichage des recettes (quickstart §3 étape 2).

### Tests (écrire d'abord, vérifier qu'ils échouent)

- [X] T009 [P] [US1] Écrire dans `BT/service/RecipePromptBuilderTest.java` un test : le prompt système mentionne le champ de signalement `unavailableCravingIngredients` (research D1, D6).
- [X] T010 [P] [US1] Créer `BT/service/GenerationServiceCravingNoticeTest.java` (`@Mock RecipeGenerator`, `PantryReader`, `ProviderKeyValidator`, comme `GenerationServiceCravingTest`) avec les cas : un nom confirmé absent du garde-manger produit l'avis `L'ingrédient « poulet » mentionné dans votre envie n'est pas disponible dans votre garde-manger.` (data-model.md « Mise en forme ») ; deux noms rapportés ne différant que par casse/accents/pluriel produisent un seul avis (data-model.md « Déduplication ») ; un nom de plus de 100 points de code est ignoré (data-model.md « Filtrage par longueur ») ; plus de 5 noms distincts confirmés absents ne produisent que 5 avis (data-model.md « Troncature de sécurité »).
- [X] T011 [P] [US1] Dans `F/features/recipes/services/recipe-generation-api/recipe-generation-api.service.spec.ts` : `generate()` résout `{ recipes, notices }` ; un corps sans `notices` résout `notices: []` (data-model.md « État front », `RecipeGenerationApiService.generate()`).
- [X] T012 [P] [US1] Dans `F/features/recipes/services/recipe-generation-state/recipe-generation-state.service.spec.ts` : le signal `notices` se remplit après une génération réussie qui en porte, et repasse à `[]` au lancement d'une nouvelle génération et sur erreur (data-model.md « État front »).
- [X] T013 [P] [US1] Dans `F/features/recipes/components/recipe-generation-panel/recipe-generation-panel.component.spec.ts` : chaque avis de l'entrée `notices` est affiché tel quel, dans l'ordre reçu ; `notices` vide n'affiche rien ; les recettes restent affichées quand des avis sont présents (spec.md US1, scénario 1 ; edge cases).

### Implémentation

- [X] T014 [US1] Dans `B/service/RecipePromptBuilder.java`, ajouter au prompt système l'instruction de signalement : quand une envie est présente et nomme un ingrédient introuvable dans le garde-manger fourni, l'ajouter (nom court, jamais une phrase) au champ `unavailableCravingIngredients` ; laisser le champ vide sinon (research D1, D6) ; fait passer T009.
- [X] T015 [US1] Dans `B/service/GenerationService.java`, faire transiter `Craving` et la liste brute `unavailableCravingIngredients` jusqu'à `acceptConsistentRecipes` ; quand `craving.isPresent()` et qu'au moins une recette est retenue, calculer les avis : filtrer les noms > 100 points de code, dédupliquer par `IngredientNameNormalizer.key`, écarter ceux que `PantryConsistencyChecker.isAvailable` (T003) trouve réellement présents, mettre en forme chaque nom restant, limiter à 5 ; dépend de T003, T005, T007 ; fait passer T010.
- [X] T016 [US1] Dans `F/features/recipes/services/recipe-generation-api/recipe-generation-api.service.ts`, changer le type de retour de `generate()` en `Observable<{ recipes: readonly Recipe[]; notices: readonly string[] }>`, `notices` par défaut `[]` ; dépend de T008 ; fait passer T011.
- [X] T017 [US1] Dans `F/features/recipes/services/recipe-generation-state/recipe-generation-state.service.ts`, ajouter un signal privé `notices` (exposé en lecture seule), remis à `[]` au début de `generate()`/`generateWithoutCraving()` et sur échec, rempli depuis le résultat de l'appel API en cas de succès ; dépend de T016 ; fait passer T012.
- [X] T018 [US1] Dans `F/features/recipes/components/recipe-generation-panel/recipe-generation-panel.component.ts` et `.html`, ajouter une entrée `notices` (composant « dumb », aucune logique), affichée en complément des recettes, sans jamais bloquer leur rendu ; fait passer T013.
- [X] T019 [US1] Dans `F/features/recipes/pages/recipes/recipes.component.ts` et `.html`, relier `recipeGenerationState.notices()` à la nouvelle entrée `notices` du panneau.

**Checkpoint** : User Story 1 fonctionnelle et démontrable de bout en bout (quickstart §3 étape 2).

---

## Phase 4: User Story 2 - Ne pas confondre cet avis avec « génération impossible » (P2)

**Goal**: les deux messages ne coexistent jamais pour une même génération.

**Independent Test**: un mock renvoyant uniquement des recettes rejetées par le contrôle de cohérence, malgré un ingrédient d'envie signalé comme absent ; vérifier que seul le message « génération impossible » sort (spec.md US2).

### Tests (écrire d'abord, vérifier qu'ils échouent)

- [ ] T020 [P] [US2] Dans `BT/service/GenerationServiceCravingNoticeTest.java` (même fichier que T010, à enchaîner après lui), ajouter un cas : toutes les recettes rejetées malgré un ingrédient d'envie signalé absent → `GenerationOutcome.Failure(GENERATION_IMPOSSIBLE)`, sans aucun avis calculé (research D5).

### Implémentation

- [ ] T021 [US2] Vérifier que l'ordre du code de `B/service/GenerationService.java` (T015) place bien le calcul des avis strictement après la vérification que `consistentRecipes` n'est pas vide ; ajuster si nécessaire pour faire passer T020 (aucune régression attendue, le calcul est déjà conditionné par construction).

**Checkpoint** : les deux messages restent mutuellement exclusifs (spec.md SC-003).

---

## Phase 5: User Story 3 - Un ingrédient évoqué vaguement ne déclenche pas de faux avis (P3)

**Goal**: aucun avis quand l'envie ne désigne aucun ingrédient identifiable, ni quand le nom rapporté correspond en réalité à un ingrédient disponible sous une autre orthographe.

**Independent Test**: envie vague (aucun nom rapporté par le mock) → aucun avis ; nom rapporté différant seulement par casse/accents/pluriel d'un ingrédient réellement présent → aucun avis (spec.md US3).

### Tests (écrire d'abord, vérifier qu'ils échouent)

- [ ] T022 [P] [US3] Dans `BT/service/GenerationServiceCravingNoticeTest.java`, ajouter les cas : liste `unavailableCravingIngredients` vide (envie vague) → `notices` vide ; nom rapporté correspondant, après normalisation, à un ingrédient réellement présent au garde-manger → aucun avis pour ce nom (data-model.md « Vérification de présence », réutilise `isAvailable` testé en T002).

### Implémentation

- [ ] T023 [US3] Ajuster `B/service/GenerationService.java` si T022 révèle un cas non couvert par T015 (normalement aucun changement de code : la vérification de présence de T015 couvre déjà ce cas par construction).

**Checkpoint** : toutes les user stories passent indépendamment ; aucun faux positif observé.

---

## Phase 6: Polish & Cross-Cutting Concerns

- [ ] T024 Étendre le test `OutputCaptureExtension` existant (spec 008, dans `BT/service/GenerationServiceCravingTest.java` ou équivalent) à ce nouveau chemin : aucun nom rapporté par le modèle ni aucun avis composé n'apparaît dans les journaux (FR-008, research D7).
- [ ] T025 Exécuter le parcours de bout en bout de `quickstart.md` (§3) et noter le résultat.
- [ ] T026 Vérification d'architecture de `quickstart.md` (§4) : aucune classe ajoutée hors des cinq couches partagées, aucun fichier modifié sous `contract/`.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)** : aucune dépendance.
- **Foundational (Phase 2)** : dépend du Setup ; bloque toutes les user stories.
- **User Story 1 (Phase 3)** : dépend du Foundational ; porte l'implémentation complète du mécanisme.
- **User Story 2 (Phase 4)** et **User Story 3 (Phase 5)** : dépendent de la User Story 1 (elles testent des propriétés du même mécanisme, déjà implémenté en Phase 3, plutôt que d'ajouter du code nouveau) ; peuvent être menées en parallèle l'une de l'autre une fois la Phase 3 terminée.
- **Polish (Phase 6)** : dépend des Phases 3 à 5.

### Parallel Opportunities

- T002/T004/T006/T008 (Foundational, fichiers différents) peuvent être écrites en parallèle.
- T009/T010/T011/T012/T013 (tests de la User Story 1, fichiers différents) peuvent être écrites en parallèle.
- Les Phases 4 et 5 peuvent être menées en parallèle une fois la Phase 3 terminée.

---

## Implementation Strategy

### MVP First (User Story 1 seule)

1. Phase 1 (Setup) puis Phase 2 (Foundational, bloquante).
2. Phase 3 (User Story 1) : mécanisme complet, démontrable de bout en bout (quickstart §3 étape 2).
3. **S'arrêter et valider** indépendamment avant d'enchaîner.

### Livraison incrémentale

1. Setup + Foundational → base prête.
2. User Story 1 → valider indépendamment → l'avis et les recettes s'affichent ensemble (MVP).
3. User Story 2 → valider l'exclusivité avec « génération impossible ».
4. User Story 3 → valider l'absence de faux positif.
5. Polish → journaux, parcours manuel, architecture.
