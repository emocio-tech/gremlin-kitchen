---

description: "Liste de tâches de la feature 009 : rejet des recettes contenant un allergène déclaré"
---

# Tasks: Rejet des recettes contenant un allergène déclaré

**Input**: documents de conception de `/specs/009-allergen-rejection/` (plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md)

**Prerequisites**: plan.md, spec.md ; branche `009-allergen-rejection` (rebasée sur `origin/main`).

**Tests**: OBLIGATOIRES (constitution IV, spec FR-014 : chaque règle a un test ; aucun appel au vrai LLM, mocks de `RecipeGenerator`). Les tests d'une story sont écrits AVANT l'implémentation et doivent d'abord échouer.

**Organization**: par user story. Chemins back sous `backend/src/main/java/com/gremlinkitchen/backend/` (noté `B/`) et `backend/src/test/java/com/gremlinkitchen/backend/` (noté `BT/`) ; front sous `frontend/src/app/` (noté `F/`). Architecture MVC par couche : aucune classe hors `controller/ service/ repository/ model/ dto/`.

## Format: `[ID] [P?] [Story] Description`

- **[P]** : parallélisable (fichiers différents, aucune dépendance en cours)
- **[Story]** : US1 à US5 (spec.md)
- Citations de contraintes : `data-model.md` + `Entité.champ`

**Ordre des phases** : la dépendance fonctionnelle prime sur la priorité. US4 (profil) précède US1/US2 (contrôle) car ceux-ci lisent le profil ; ordre : Fondations → US4 → US1 → US2 → US3 → US5.

---

## Phase 1: Setup

- [X] T001 Vérifier la base verte avant de commencer : `./mvnw test` (depuis `backend/`) et `ng test --watch=false` (depuis `frontend/`), noter les éventuels échecs préexistants dans la description de PR
- [X] T002 Relire `contract/openapi.yaml` (`/api/profile`, `GenerateRecipesResponse.notices`, `ApiError.code`) et confirmer qu'aucune entrée `contract/CHANGELOG.md` n'est nécessaire (plan.md, contracts/README.md) ; sinon écrire l'entrée AVANT tout code

---

## Phase 2: Foundational (bloque toutes les stories)

**But** : normalisation par jetons, table de correspondances, matcher, contexte de génération.

- [X] T003 [P] Écrire les tests de jetons/pluriel dans `BT/service/IngredientNameNormalizerTest.java` (étendre l'existant) : accents, casse, `œ`, découpage sur tout caractère non alphanumérique, pluriel `s`/`x` retiré par jeton uniquement si le jeton fait ≥ 4 caractères, idempotence (normaliser deux fois = une fois), comportement de `key(name)` inchangé
- [X] T004 Étendre `B/service/IngredientNameNormalizer.java` : ajouter `tokens(name)` (jetons normalisés, pluriel retiré) en réutilisant `key` ; ne pas modifier le comportement existant (doublons du garde-manger, suggestions)
- [X] T005 [P] Écrire `BT/service/AllergenTableTest.java` : chargement de la ressource réelle `allergen-table.txt`, groupes attendus (arachide, lactose, gluten, œuf, fruits à coque, poisson, crustacés, soja, sésame), refus au démarrage d'un fichier mal formé (groupe sans `term`, `exclude` ne contenant aucun `term` du groupe) via fichiers de test dans `backend/src/test/resources/`, structure de l'`AllergenGroup` (`data-model.md` `AllergenGroup.declarationAliases`, `AllergenGroup.terms`, `AllergenGroup.exclusions`)
- [X] T006 Créer `backend/src/main/resources/allergen-table.txt` avec le contenu initial de `contracts/allergen-table-format.md` (format `[groupe]`, `alias:`, `term:`, `exclude:`)
- [X] T007 Créer `B/service/AllergenTable.java` (`data-model.md` `AllergenGroup.declarationAliases`, `AllergenGroup.terms`, `AllergenGroup.exclusions`) : parse la ressource, normalise via `IngredientNameNormalizer.tokens`, expose les groupes, lève une erreur de démarrage si mal formée ; bean câblé dans `B/service/GenerationConfiguration.java`
- [X] T008 [P] Créer `B/model/GenerationContext.java` (record, `data-model.md` `GenerationContext.allergens`, liste immuable, éventuellement vide, copie défensive – Effective Java items 17/50)
- [X] T009 Écrire `BT/service/AllergenMatcherTest.java` (cas de base : suite contiguë de jetons, mot entier « laitue » ≠ « lait », une exclusion annule le terme pour son groupe uniquement, allergène hors table = nom exact ; complété par T031-T033) puis créer `B/service/AllergenMatcher.java` : correspondance par suite contiguë de jetons, exclusion du même groupe qui couvre l'occurrence, groupe résolu par alias (research.md R3, R5), allergène hors table = nom exact comme seul terme (R4)

**Checkpoint** : matcher et table prêts, testés isolément.

---

## Phase 3: User Story 4 — Déclarer et modifier mes allergènes dans mon profil (P1)

**Goal** : profil unique mémorisé côté serveur (GET/PUT `/api/profile`), écran de saisie, persistance entre redémarrages.

**Independent Test** : PUT d'allergènes, redémarrage du contexte, GET renvoie la liste ; saisie invalide → 400 et profil inchangé ; écran Profil affiche et enregistre.

### Tests (écrire d'abord, doivent échouer)

- [X] T010 [P] [US4] `BT/service/ProfileServiceTest.java` : normalisation (casse, accents, pluriel), vides/blancs ignorés, doublons fusionnés dans l'ordre de première apparition, remplacement en bloc, liste vide acceptée, refus > 20 éléments et élément > 50 points de code Unicode avant nettoyage (un élément brut > 50 est refusé même si son `trim` tient en 50), élément non texte, profil mémorisé inchangé après refus (`data-model.md` `Profile.allergens`) ; lecture sans ligne → liste vide sans création
- [X] T011 [P] [US4] `BT/repository/ProfilePersistenceTest.java` (`@DataJpaTest` ou `@SpringBootTest`) : le profil survit à un rechargement du contexte et n'est pas touché par le `data.sql` du garde-manger (FR-001)
- [X] T012 [P] [US4] `BT/controller/ProfileControllerContractTest.java` (`@WebMvcTest` + `ContractSchemas`) : GET 200 et PUT 200 conformes au schéma `Profile` ; PUT invalide → 400 `INVALID_REQUEST` conforme à `ApiError` ; corps absent/mal formé → 400
- [X] T013 [P] [US4] `F/features/profile/services/profile-api.service.spec.ts` et `profile-state.service.spec.ts` : GET/PUT via `API_BASE_URL`, état en signaux (chargement, succès, erreur, enregistrement), mutations uniquement par méthodes du service, exemples du contrat lus depuis `../contract/examples`
- [X] T014 [P] [US4] `F/features/profile/components/allergen-editor/allergen-editor.component.spec.ts` (dumb : entrées/sorties uniquement, ajout, retrait, validation locale cohérente avec 50/20) et `F/features/profile/pages/profile/profile.component.spec.ts` (relie état et composant, message d'erreur lisible, profil inchangé affiché après refus)

### Implémentation

- [X] T015 [P] [US4] Créer `B/model/Profile.java` (entité ligne unique, id fixe, `@ElementCollection` ordonnée → table `profile_allergen`, `data-model.md` `Profile.id`, `Profile.allergens`) et `B/repository/ProfileRepository.java` ; vérifier que `backend/src/main/resources/data.sql` ne vide PAS `profile_allergen`
- [X] T016 [P] [US4] Créer `B/dto/ProfileDto.java` (contrat `Profile`) et les exceptions `B/service/InvalidProfileException.java`, `B/service/ProfileUnreadableException.java`
- [X] T017 [US4] Créer `B/service/ProfileService.java` (`data-model.md` `Profile.allergens` : ≤ 20 éléments, chacun ≤ 50 points de code Unicode, forme normalisée, sans doublon) : lecture, remplacement transactionnel, validation puis normalisation (research.md R6, R6bis), `ProfileUnreadableException` si l'accès aux données échoue (R7) ; toutes les règles ici (réutilisables par la 013)
- [X] T018 [US4] Créer `B/controller/ProfileController.java` (package-private, `@CrossOrigin` comme les autres, GET/PUT `/api/profile`) et étendre `B/controller/PantryExceptionHandler.java` : `InvalidProfileException` → 400 `INVALID_REQUEST`
- [X] T019 [P] [US4] Créer `F/core/contract/profile.models.ts` (type `Profile`) et `F/features/profile/services/profile-api.service.ts` (HTTP, `createApiCall`)
- [X] T020 [US4] Créer `F/features/profile/services/profile-state.service.ts` (signaux privés, `asReadonly()`, `computed`, mutations par méthodes) fourni au niveau de la feature (routes `profile`)
- [X] T021 [P] [US4] Créer `F/features/profile/components/allergen-editor/allergen-editor.component.{ts,html,css}` (OnPush, dumb)
- [X] T022 [US4] Remplacer la coque de `F/features/profile/pages/profile/profile.component.ts` (et son template) par la page qui injecte l'état, charge le profil, enregistre, affiche chargement/erreur via `F/shared/` existant ; lazy loading inchangé ; affiche la liste telle que renvoyée par le serveur (forme normalisée, sans reformulation) et indique que les noms sont enregistrés sous forme simplifiée (research.md R6)

**Checkpoint** : `./mvnw test -Dtest=Profile*` et `ng test --include=src/app/features/profile/**/*.spec.ts` verts ; démo quickstart §2 étapes 1-2.

---

## Phase 4: User Story 1 — Ne jamais voir une recette contenant mon allergène (P1) 🎯 MVP

**Goal** : le back lit le profil, écarte les ingrédients allergènes du garde-manger, transmet les allergènes au LLM et rejette toute recette piégée.

**Independent Test** : mock de `RecipeGenerator` renvoyant une recette contenant l'allergène parmi des saines → seules les saines sont renvoyées ; sans allergène, comportement 24h identique.

### Tests (écrire d'abord)

- [X] T023 [P] [US1] `BT/service/AllergenGuardTest.java` : ingrédients du garde-manger filtrés (+ avis), recettes rejetées par `rejectsRecipe`, aucun effet sans allergène, plusieurs allergènes tous contrôlés (US1 sc.1-3, US4 sc.2)
- [X] T024 [P] [US1] `BT/service/GenerationServiceAllergenTest.java` (mocks `PantryReader`, `RecipeGenerator`, `ProfileService` ; vrais validateurs) : recette piégée parmi saines non renvoyée (SC-001) ; recette piégée rejetée AVANT `limit` (ne prend pas la place d'une saine) ; garde-manger filtré vide → `GENERATION_IMPOSSIBLE` sans appel LLM ; sans allergène : mêmes résultats qu'avant (FR-010) ; profil mis à jour pris en compte à la génération suivante ; une recette utilisant un ingrédient allergène du garde-manger écarté est rejetée ; des étapes qui mentionnent l'allergène sans qu'il soit dans les ingrédients ne provoquent PAS de rejet (cas limite de la spec)
- [X] T025 [P] [US1] `BT/service/LlmProxyRecipeGeneratorPromptTest.java` : le prompt construit mentionne chaque allergène et leurs dérivés à éviter (FR-003), sans appel réseau (extraire la construction du prompt si nécessaire pour la tester)
- [X] T026 [P] [US1] `BT/service/GenerationServiceProfileUnreadableTest.java` : `ProfileUnreadableException` → `Failure(SERVICE_UNAVAILABLE)`, `RecipeGenerator` jamais appelé, aucune recette (FR-018, SC-008)

### Implémentation

- [X] T027 [US1] Créer `B/service/AllergenGuard.java` (orchestre `AllergenMatcher` : `filterPantry`, `rejectsRecipe`, collecte des avis ; sans état entre requêtes)
- [X] T028 [US1] Étendre `B/service/RecipeGenerator.java` : `generate(PantryResponse pantry, GenerationContext context)` ; adapter `B/service/LlmProxyRecipeGenerator.java` (consigne « éviter ces allergènes et leurs dérivés » dans le prompt utilisateur) ; mettre à jour les mocks des tests existants (`GenerationServiceTest` et autres) sans changer ce qu'ils vérifient
- [X] T029 [US1] Étendre `B/service/GenerationService.java` (research.md R8) : lecture du profil via `ProfileService` (fail-closed → `SERVICE_UNAVAILABLE`), filtrage du garde-manger, contexte transmis au générateur, rejet des recettes entre validation de structure et `limit(recipesPerRequest)`, liste vide → `GENERATION_IMPOSSIBLE` ; le `PantryConsistencyChecker` reçoit le garde-manger **filtré** (sans ingrédients allergènes) ; constructeur mis à jour (`GenerationConfiguration`) et `GenerationServiceTest` adapté
- [X] T030 [US1] Vérifier FR-010/SC-004 : `./mvnw test` complet vert, tests 24h inchangés hors adaptation mécanique de signature (spec FR-010 amendée) ; lister dans la description de PR chaque test existant modifié et la nature mécanique de la modification

**Checkpoint** : critère de sortie 48h démontrable côté back (quickstart §3).

---

## Phase 5: User Story 2 — Reconnaître l'allergène sous ses différentes formes (P1)

**Goal** : synonymes/dérivés couverts, mots entiers, exclusions explicites, table relue.

**Independent Test** : cas par cas de la table (rejet par terme, non-rejet par exclusion et fragment).

- [X] T031 [US2] Compléter `BT/service/AllergenMatcherTest.java` : pour CHAQUE `term` de `allergen-table.txt` un test de rejet (nom exact, variante accentuée/casse, pluriel) — test paramétré lisant la table réelle (SC-002) ; scénarios US2 sc.1-3 (« crème fraîche », « Cacahuete », « farine de blé »)
- [X] T032 [US2] Compléter `BT/service/AllergenMatcherTest.java` : pour CHAQUE `exclude` un test dédié de non-rejet pour le groupe visé (SC-005), « beurre de cacahuète » non rejeté pour lactose mais rejeté pour arachide, « noix de coco » non rejetée pour fruits à coque, fragments « laitue » (lactose), « barre » (poisson), « bar » seul rejeté
- [X] T033 [US2] Test d'alias (dans `AllergenMatcherTest.java`) : « lait », « lactose », « produits laitiers » activent le même groupe ; allergène hors table (« kiwi ») contrôlé sur son nom exact (US2, FR-006)
- [X] T034 [US2] Ajuster `allergen-table.txt` / `AllergenMatcher` selon les échecs ; ajouter dans la description de PR la revue de la table par les trois développeurs (FR-007, SC-005) — NE PAS fusionner sans cette relecture

---

## Phase 6: User Story 3 — Être informée quand aucune recette n'est sûre (P2)

**Goal** : rejet total → erreur claire et relance possible ; rejet partiel → liste réduite sans relancer le modèle.

- [X] T035 [P] [US3] Dans `BT/service/GenerationServiceAllergenTest.java` : toutes les recettes piégées → `GENERATION_IMPOSSIBLE` ; 1 ou 2 recettes saines sur 3 → liste réduite renvoyée, `RecipeGenerator` appelé une seule fois (FR-016, FR-008) ; nouvelle demande ensuite repart normalement
- [X] T036 [P] [US3] `BT/controller/GenerationControllerContractTest.java` : 422 `GENERATION_IMPOSSIBLE` conforme à `ApiError` dans le cas allergène
- [X] T037 [P] [US3] Vérifier côté front (`F/features/recipes/services/recipe-error-messages.ts` et son spec) que `GENERATION_IMPOSSIBLE` affiche un message clair et que la relance est possible ; corriger si besoin
- [X] T038 [US3] Corriger l'implémentation de `GenerationService` si T035 échoue (aucune relance LLM pour compléter)

---

## Phase 7: User Story 5 — Voir les avis de génération sur l'écran Recettes (P2)

**Goal** : avis (`notices`) produits par le back et affichés tels quels.

**Independent Test** : serveur simulé avec 0, 1 et plusieurs avis → affichage conforme, recettes toujours visibles.

### Tests

- [X] T039 [P] [US5] `BT/service/AllergenGuardTest.java` / `GenerationServiceAllergenTest.java` : avis (a) ingrédient ignoré (b) allergène hors table ; ≤ 5 avis, chacun ≤ 200 points de code, sans doublon, regroupés par allergène (`data-model.md` `GenerationOutcome.Success.notices`, research.md R9) ; aucun avis → champ absent ; 20 allergènes hors table → 1 seul avis ; 6 allergènes ayant chacun exclu un ingrédient → 5 avis dont le dernier fusionne le surplus (research.md R9, aucune suppression silencieuse)
- [X] T040 [P] [US5] `BT/controller/GenerationControllerContractTest.java` : réponse avec avis conforme à `GenerateRecipesResponse.notices` ; sans avis, JSON identique au 1.0.0
- [X] T041 [P] [US5] `F/features/recipes/services/recipe-generation-api.service.spec.ts` et `recipe-generation-state.service.spec.ts` : la réponse `{recipes, notices}` est portée (notices `[]` par défaut), exemple `generate-response-with-notice` du contrat
- [X] T042 [P] [US5] `F/features/recipes/components/generation-notices/generation-notices.component.spec.ts` et `recipe-generation-panel.component.spec.ts` : un avis, plusieurs avis dans l'ordre reçu, aucun avis → rien affiché, texte non reformulé, recettes affichées dans tous les cas et sans attendre l'avis (FR-017, SC-007)

### Implémentation

- [X] T043 [US5] Étendre `B/model/GenerationOutcome.java` (`Success` porte `notices`, `GenerationOutcome.Success.notices`) et `B/dto/GenerateRecipesResponse.java` (champ `notices` omis si vide) ; adapter `B/controller/GenerationController.java`
- [X] T044 [US5] Faire produire les avis par `AllergenGuard` / `GenerationService` selon research.md R9 : un avis par allergène pour les ingrédients ignorés, un avis unique pour tous les allergènes hors table, priorité et fusion au-delà de 5, chaque avis ≤ 200 points de code, aucune suppression silencieuse
- [X] T045 [P] [US5] Étendre `F/core/contract/recipe.models.ts` (`notices` facultatif) ; adapter `F/features/recipes/services/recipe-generation-api.service.ts` (retourne `{recipes, notices}`) et `recipe-generation-state.service.ts` (signal `notices` en lecture seule)
- [X] T046 [P] [US5] Créer `F/features/recipes/components/generation-notices/generation-notices.component.{ts,html,css}` (dumb, OnPush, liste textuelle sans interprétation)
- [X] T047 [US5] Brancher les avis dans `F/features/recipes/components/recipe-generation-panel/` et `F/features/recipes/pages/recipes/recipes.component.html` (entrée `notices`, affichage à côté des recettes, aucun espace si vide)

---

## Phase 8: Polish & transversal

- [X] T048 [P] Lancer `./mvnw test -Dtest=ContractExamplesTest` et `ng test --watch=false --include=src/app/core/contract/contract-examples.spec.ts` : contrat toujours vert, aucun fichier de `contract/` modifié (`git diff --stat contract/` vide)
- [X] T049 Exécuter les suites complètes (`./mvnw test` ; `ng test --watch=false`) et `ng build`
- [ ] T050 Dérouler `quickstart.md` §2 et §3 de bout en bout en local (SC-006, SC-003) et consigner le résultat
- [X] T051 Relecture finale des règles du CLAUDE.md : aucune classe hors `controller/ service/ repository/ model/ dto/` (hors démarrage et utilitaires de test) ; front : composants dumb, `core/` `shared/` `features/` respectés, pas d'import d'une feature dans l'autre, pas de service d'état hors de sa feature ; identifiants en anglais
- [X] T052 Documenter dans `CLAUDE.md` ce qui change pour les développeurs (profil persistant, table `allergen-table.txt` à relire à chaque ajout) et coordonner avec les specs 008/012/013 : points de fusion `GenerationContext` / `acceptConsistentRecipes` (plan.md, Points d'attention)

---

## Dependencies & Execution Order

- **Phase 1** → **Phase 2** (bloque tout) → **US4** → **US1** → **US2** et **US3** (parallélisables après US1) → **US5** (dépend d'US1 pour les avis ; la partie front peut démarrer dès que la forme `notices` est connue) → **Polish**.
- Dans chaque story : tests d'abord (échec constaté), puis modèles/services, puis contrôleurs/UI.
- T009 dépend de T004, T006, T007, T008 ; T017 dépend de T015-T016 ; T029 dépend de T008, T017, T027, T028 ; T044 dépend de T043 et T027.

## Parallel Opportunities

- Phase 2 : T003, T005, T008 en parallèle.
- US4 : tests T010-T014 en parallèle ; T015, T016, T019, T021 en parallèle (fichiers distincts).
- US1 : tests T023-T026 en parallèle.
- US2 : T031-T033 en parallèle (même fichier de test, à fusionner prudemment).
- US5 : T039-T042 en parallèle ; back (T043-T044) et front (T045-T047) en parallèle par deux développeurs.

## Implementation Strategy

- **MVP** : Phase 1-2 + US4 + US1 (critère de sortie 48h : déclarer, générer, ne jamais voir l'allergène).
- **Incrément 2** : US2 (couverture et relecture de la table, indispensable avant livraison), US3.
- **Incrément 3** : US5 (avis) puis Polish.
- Livraison : pas de fusion sans (1) suites vertes, (2) relecture de la table par les trois développeurs, (3) vérification des règles du CLAUDE.md. Aucun commit sans demande explicite.

---

## Phase 9: Convergence

**Source** : évaluation du code actuel contre spec.md, plan.md, tasks.md et la constitution (`/speckit-converge`). T050 (démo de bout en bout) reste ouverte en Phase 8 et n'est pas dupliquée ici. Même discipline que le reste : tests d'abord, mêmes conventions, aucun commit sans demande.

- [X] T053 CRITICAL : ne plus ignorer en silence un allergène déclaré qui se réduit à zéro jeton après normalisation (nom en alphabet non latin comme « 花生 », « !! », emoji) : refuser la saisie en 400 `INVALID_REQUEST` dans `B/service/ProfileService.java` (règle actuelle : `tokens.isEmpty()` ignoré, ligne 89), avec tests dans `BT/service/ProfileServiceTest.java` et `BT/controller/ProfileControllerContractTest.java` ; profil mémorisé inchangé après refus (Constitution III, spec FR-012 et US4 sc.5-6 ; `data-model.md` `Profile.allergens`) (contradicts) — à confirmer avec l'équipe : le contrat 1.1.0 n'autorise que « ignorer vides ou blancs », un 400 reste un refus de saisie invalide déjà prévu
- [X] T054 HIGH : aligner la validation locale de `F/features/profile/services/allergen-validation/allergen-validation.ts` (+ son spec) sur T053 : refuser un nom sans caractère alphanumérique latin avec un message en français, pour éviter l'enregistrement silencieux d'un nom ignoré (spec US4 sc.5, FR-001) (partial)
- [X] T055 HIGH : valider le contenu mémorisé à la lecture dans `B/service/ProfileService.readProfile()` (élément vide ou se réduisant à zéro jeton, élément > 50 points de code, plus de 20 éléments) et lever `ProfileUnreadableException` si incohérent, de sorte que la génération échoue en 503 au lieu d'ignorer un allergène (`AllergenMatcher` et `AllergenGuard` filtrent `!allergenTokens.isEmpty()`) ; tests dans `BT/service/ProfileServiceUnreadableTest.java` (research.md R7, spec FR-018, SC-008) (partial)
- [X] T056 HIGH : faire échouer proprement toute autre exception d'accès au profil pendant une génération : dans `B/service/GenerationService.java`, traiter `RuntimeException` de la lecture du profil comme profil illisible (fail-closed 503, aucun appel au modèle) plutôt que 500 ; test dans `BT/service/GenerationServiceProfileUnreadableTest.java` (spec FR-018, SC-008) (partial)
- [X] T057 HIGH : mapper les `DataAccessException` de `ProfileService.replaceProfile` (`B/service/ProfileService.java`) en `ProfileUnreadableException` pour que `PUT /api/profile` renvoie 503 `SERVICE_UNAVAILABLE` conforme à `ApiError` au lieu d'un 500, et rendre atteignable le test PUT 503 de `BT/controller/ProfileControllerContractTest.java` (test réel avec un dépôt qui échoue, pas seulement un mock du contrôleur) (spec FR-013, research.md R7) (partial)
- [X] T058 MEDIUM : corriger l'alias du gluten : ajouter `blés` aux alias de `[gluten]` dans `backend/src/main/resources/allergen-table.txt` (un profil « blés » est normalisé en « bles », absent des alias, donc traité à tort comme allergène hors table) ; généraliser avec un test dans `BT/service/AllergenMatcherTest.java` qui vérifie que CHAQUE alias de la table réelle ET sa forme plurielle active le bon groupe (spec FR-004, FR-005, US2) (partial)
- [X] T059 MEDIUM : faire échouer le chargement dans `B/service/AllergenTable.java` si un groupe n'a aucun alias de déclaration ou si deux groupes déclarent le même alias (groupe inaccessible ou premier trouvé silencieux), avec fichiers de test dans `backend/src/test/resources/` et tests dans `BT/service/AllergenTableTest.java` (spec FR-007, `data-model.md` `AllergenGroup.declarationAliases`) (missing)
- [X] T060 MEDIUM : compléter la table de `backend/src/main/resources/allergen-table.txt` avec les dérivés courants manquants relevés (gluten : spaghetti, tagliatelle, nouilles, macaroni, lasagne, baguette, brioche, biscuit, bière ; lactose : cheddar, comté, camembert, brie, feta, roquefort, ghee, chantilly, crème glacée ; soja : tamari ; poisson : surimi, espadon, turbot, lotte, raie), avec un test de rejet par terme ajouté (SC-002) et une revue des faux positifs (« bière », « biscuit de riz »…) avant d'écrire chaque exclusion ; relecture humaine par un autre développeur (spec FR-005, FR-007, SC-002, SC-005) (partial)
- [X] T061 LOW : documenter dans `specs/009-allergen-rejection/contracts/allergen-table-format.md` les règles de rejet du parseur de `AllergenTable` qui n'y figurent pas (valeur vide, groupe en double, directive hors groupe, directive inconnue, table vide, ressource absente) ; sinon justifier leur retrait (spec FR-007) (unrequested)
- [X] T062 LOW : retirer le cast `.map(String.class::cast)` de `B/service/GenerationService.java` et `new ArrayList<Object>` de `B/service/ProfileService.java` en exposant au service une liste typée `List<String>` tout en gardant `List<Object>` dans `B/dto/ProfileDto.java` pour refuser les éléments non texte ; tests existants inchangés (spec FR-002, Effective Java item 26-29) (unrequested)
- [X] T063 LOW : mettre à jour le Javadoc de `B/controller/PantryExceptionHandler.java` (périmètre profil 400 et 503) ou en extraire un `ProfileExceptionHandler` dans `controller/`, et corriger le Javadoc de `B/controller/GenerationController.java` qui dit encore « v1.0.0 » alors que la réponse porte `notices` (plan.md Structure, spec FR-015) (unrequested)
- [X] T064 LOW : afficher sur l'écran Profil un message distinct quand le chargement échoue avec `SERVICE_UNAVAILABLE` (au lieu du texte fixe « Impossible de charger votre profil. ») dans `F/features/profile/pages/profile/profile.component.html` et son état `F/features/profile/services/profile-state/profile-state.service.ts`, avec spec (spec US4, FR-018) (partial)
