# Tasks: Garde-fous de génération autour du LLM

**Input**: Design documents from `/specs/014-llm-guardrails/` (spec.md, plan.md, data-model.md,
contracts/README.md, quickstart.md)

**Spec**: [spec.md](./spec.md) — l'autorité en cas de conflit avec une tâche ci-dessous.

**Tests**: chaque tâche de code métier suit le TDD (test écrit et rouge avant le code) — constitution
principe IV, CLAUDE.md.

## Global Constraints

Ces règles s'appliquent à toutes les tâches ci-dessous, sans exception :

- **Aucun appel réel au LLM dans les tests** (constitution principe II, spec FR-014) : `RecipeGenerator`
  est toujours mocké (Mockito). Pour simuler plusieurs essais avec des réponses différentes, enchaîner
  `when(...).thenReturn(a).thenReturn(b)` ou un stub maison à compteur — jamais un stub qui ignore ses
  arguments.
- **MVC par couche** (CLAUDE.md, règle impérative) : tout nouveau code va dans `model/` ou `service/`
  sous `com.gremlinkitchen.backend` ; aucun package dédié à cette feature.
- **Identifiants en anglais, documentation/commits en français** (constitution V).
- **Aucun changement de contrat** (FR-013) : n'ajouter aucun champ aux DTO exposés
  (`GenerateRecipesRequest`, `GenerateRecipesResponse`, etc.) ; le retour correctif reste interne à
  `GenerationContext`/`AllergenGuard`.
- **Ne jamais réécrire la logique de la 009 sans rapport avec cette feature** : `ProfileService`,
  `ProfileController`, `AllergenTable`/`AllergenMatcher` (hors ajout de données), et la règle « au moins
  une recette sûre → pas de relance » (009 FR-016) restent inchangés en dehors de ce que les tâches
  demandent explicitement.
- **Compteur d'essais unique** (FR-005, Assumptions) : ne jamais introduire de second plafond ; tout se
  joue dans la boucle existante de `GenerationService` bornée par `GenerationProperties.maxAttempts()`
  (défaut 3, inchangé).
- **Aucune donnée personnelle dans le retour correctif** (FR-002) : seuls des noms d'ingrédients et
  d'allergènes y figurent.
- Commit après chaque tâche, message en français, format conventionnel (`feat:`, `test:`, `fix:`, ...),
  en respectant `specs/014-llm-guardrails` dans le message si utile (ex. « spec 014 »).
- Lancer `./mvnw test` (depuis `backend/`) avant de considérer une tâche terminée : aucune régression
  sur la suite existante (009, 008, 004, ...).

---

## Task 1: Modèle `ForbiddenIngredient` et extension de `GenerationContext`

**Story**: Fondation (bloque US1)

**Fichiers**:
- Créer `backend/src/main/java/com/gremlinkitchen/backend/model/ForbiddenIngredient.java`
- Modifier `backend/src/main/java/com/gremlinkitchen/backend/model/GenerationContext.java`
- Tests : `backend/src/test/java/com/gremlinkitchen/backend/model/GenerationContextTest.java` (nouveau
  si absent, sinon étendre le test existant du même nom)

**Description**:

Ajouter un record immuable `ForbiddenIngredient(String ingredientName, String allergen)` dans
`model/`, documenté comme dans data-model.md : ingrédient interdit détecté dans une recette rejetée
pour allergène, destiné au retour correctif (FR-001, FR-002, FR-010).

Étendre `GenerationContext` (actuellement `record GenerationContext(List<String> allergens, Craving
craving)`) avec un troisième composant `List<ForbiddenIngredient> forbiddenIngredients`, copié
défensivement (`List.copyOf`) comme `allergens` l'est déjà. Ajouter un constructeur de compatibilité à
deux arguments `GenerationContext(List<String> allergens, Craving craving)` qui délègue au
constructeur canonique avec `forbiddenIngredients = List.of()`, pour ne pas casser les appels
existants (008, 009) qui ne connaissent pas cette notion.

**Tests à écrire en premier** (rouges avant le code) :
- un `GenerationContext` construit avec le constructeur à deux arguments a `forbiddenIngredients()`
  vide ;
- un `GenerationContext` construit avec le constructeur canonique et une liste mutable de
  `ForbiddenIngredient` renvoie une liste immuable (copie défensive, comme `allergens`) ;
- `ForbiddenIngredient` est un `record` avec égalité structurelle (test trivial, cohérence avec les
  autres records du projet comme `AllergenGuard.DiscardedIngredient`).

**Acceptance Criteria**:
- Les appels existants à `new GenerationContext(allergens, craving)` dans `GenerationService` et les
  tests de la 009/008 compilent sans modification.
- `./mvnw test` passe (suite complète, aucune régression).

---

## Task 2: `AllergenGuard.matchingIngredients` — détecter les ingrédients interdits d'une recette

**Story**: Fondation (bloque US1)

**Fichiers**:
- Modifier `backend/src/main/java/com/gremlinkitchen/backend/service/AllergenGuard.java`
- Modifier `backend/src/test/java/com/gremlinkitchen/backend/service/AllergenGuardTest.java`

**Description**:

`AllergenGuard` sait déjà dire si une recette est rejetée (`rejectsRecipe`) mais pas lesquels de ses
ingrédients ont matché ni avec quel allergène (FR-010 : « la table MUST rattacher le produit à un ou
plusieurs allergènes précis »). Ajouter une méthode package-private :

```java
List<ForbiddenIngredient> matchingIngredients(RawRecipe recipe, List<String> declaredAllergens)
```

qui parcourt `recipe.ingredients()` dans l'ordre, et pour chacun dont
`matcher.firstMatchingAllergen(name, declaredAllergens)` est présent, ajoute un
`ForbiddenIngredient(ingredientName, allergen)` au résultat (même logique que `rejectsRecipe`, mais
collecte au lieu de s'arrêter au premier match). Réutiliser `matcher` déjà injecté ; ne pas dupliquer
la logique de correspondance.

**Tests à écrire en premier** :
- une recette dont un seul ingrédient matche un allergène déclaré → une entrée ;
- une recette dont deux ingrédients matchent deux allergènes déclarés différents → deux entrées, aux
  bons allergènes respectifs (edge case « allergènes multiples », pas de mélange) ;
- une recette dont aucun ingrédient ne matche → liste vide ;
- une recette dont un ingrédient matche mais qui est explicitement exclu (table) → pas d'entrée pour
  cet ingrédient (cohérence avec `rejectsRecipe`).

**Acceptance Criteria**:
- `matchingIngredients(r, allergens)` est cohérent avec `rejectsRecipe(r, allergens)` : la liste est
  vide si et seulement si `rejectsRecipe` renvoie `false`.
- `./mvnw test` passe.

---

## Task 3: Retour correctif dans le prompt (`RecipePromptBuilder`)

**Story**: Fondation (bloque US1)

**Fichiers**:
- Modifier `backend/src/main/java/com/gremlinkitchen/backend/service/RecipePromptBuilder.java`
- Modifier `backend/src/test/java/com/gremlinkitchen/backend/service/RecipePromptBuilderTest.java`

**Description**:

Étendre `userPrompt(PantryResponse pantry, GenerationContext context)` : quand
`context.forbiddenIngredients()` n'est pas vide, ajouter une ligne au prompt qui énumère les
ingrédients interdits détectés, **groupés par allergène, sans les mélanger** (edge case « allergènes
multiples »), par exemple :

```
Les recettes précédentes contenaient des ingrédients interdits : pour l'allergène "gluten" : "sauce
soja" ; pour l'allergène "arachide" : "beurre de cacahuète". Ne propose plus ces ingrédients, ni leurs
dérivés, dans aucune recette.
```

Chaque nom (ingrédient, allergène) passe par `asJsonLiteral` comme les autres valeurs libres du prompt
(craving, noms du garde-manger) : ce sont des données utilisateur/modèle, jamais des instructions
(cohérence avec feature 008, research D7/D9). Quand `forbiddenIngredients()` est vide, le prompt est
inchangé (pas de ligne ajoutée) — FR-007, aucune régression sur le cas sans allergène ou sans rejet.

**Tests à écrire en premier** :
- `forbiddenIngredients` vide → le prompt est strictement identique à avant cette feature (test de
  non-régression, comparer à la sortie actuelle) ;
- un seul ingrédient interdit pour un allergène → la ligne apparaît, avec les bons noms en JSON
  littéral ;
- deux ingrédients interdits pour deux allergènes différents → les deux groupes apparaissent, sans
  mélange (un ingrédient de l'allergène A n'apparaît pas sous l'allergène B).

**Acceptance Criteria**:
- Aucun changement visible du prompt quand il n'y a pas de retour correctif à transmettre.
- `./mvnw test` passe.

---

## Task 4: Boucle de rattrapage dans `GenerationService` (US1 — cœur de la feature)

**Story**: US1 (P1) — Obtenir des recettes sûres même quand le premier essai du modèle est rejeté

**Dépend de**: Task 1, Task 2, Task 3 (tous leurs éléments sont des prérequis directs)

**Fichiers**:
- Modifier `backend/src/main/java/com/gremlinkitchen/backend/service/GenerationService.java`
- Modifier `backend/src/test/java/com/gremlinkitchen/backend/service/GenerationServiceTest.java`

**Description**:

Lire d'abord `GenerationService.java` en entier pour comprendre `attemptGeneration` et
`acceptConsistentRecipes` actuels (reproduits dans plan.md, section « Project Structure »). Modifier
**uniquement** `attemptGeneration` et, si besoin, factoriser une méthode privée supplémentaire ;
`acceptConsistentRecipes` n'a plus besoin de filtrer par allergène (le filtrage se fait désormais
avant l'appel) — simplifier son flux en conséquence, sans changer son comportement pour la 009
(consistance pantry, limite `recipesPerRequest`, `GENERATION_IMPOSSIBLE` si vide).

Nouvelle logique de `attemptGeneration` (voir plan.md, « Design Decisions ») :

1. Garder une collection ordonnée (`LinkedHashSet<ForbiddenIngredient>` ou équivalent) qui s'accumule
   entre essais, jamais réinitialisée dans la boucle.
2. À chaque essai : appeler `recipeGenerator.generate(pantry, context)` comme avant. Sur
   `RawGenerationResult.Failure`, comportement inchangé (`mapProviderFailure`). Valider la structure de
   chaque recette comme avant ; si la réponse est globalement invalide, `continue` comme avant (motif
   existant de la 004, inchangé, partage le même compteur `attempt`/`properties.maxAttempts()`).
3. Parmi les recettes structurellement valides : s'il y a des allergènes déclarés
   (`context.allergens()` non vide), séparer celles rejetées par `allergenGuard.rejectsRecipe(...)` de
   celles qui ne le sont pas.
   - **Si aucune n'est rejetée** (ou qu'il n'y a pas d'allergènes déclarés) : comportement inchangé,
     passer toutes les recettes structurellement valides à la vérification de consistance puis à
     `acceptConsistentRecipes`.
   - **Si au moins une recette passe le contrôle allergène** (même si d'autres sont rejetées) :
     renvoyer directement ces recettes sûres (après contrôle de consistance comme avant), **sans
     relancer** — 009 FR-016 inchangé, edge case « recette partiellement sûre ».
   - **Si TOUTES les recettes structurellement valides sont rejetées pour allergène** et qu'il reste au
     moins un essai disponible (`attempt < properties.maxAttempts()`) : collecter
     `allergenGuard.matchingIngredients(...)` de chacune dans l'ensemble cumulé, construire un nouveau
     `GenerationContext` avec ce retour correctif (nouvelle valeur de `forbiddenIngredients`, mêmes
     `allergens`/`craving`), logger en `WARN` (essai, total), et `continue` la boucle avec ce nouveau
     contexte.
   - **Si TOUTES sont rejetées et qu'il n'y a plus d'essai disponible** : comportement inchangé,
     `generationImpossible()` (FR-008, aucun nouveau code d'erreur).
4. Journaliser en `INFO` (pas en `WARN`, pour ne pas polluer les logs d'erreur) le nombre total d'essais
   utilisés par la demande avant de retourner le résultat final, quel que soit le chemin de sortie
   (FR-015) — un seul point de sortie partagé ou un log à chaque `return` de la méthode, au choix, du
   moment qu'aucune donnée personnelle n'y figure (seulement le compte d'essais).

**Tests à écrire en premier** (étendre `GenerationServiceTest`, mock `RecipeGenerator` à réponses
enchaînées) — un test par scénario de spec.md :

- **AS1 (US1)** : 1er essai 100% rejeté pour allergène, 2e essai sûr → résultat = recettes du 2e essai,
  mock appelé exactement 2 fois, le 2e appel reçoit un `GenerationContext` dont
  `forbiddenIngredients()` contient les ingrédients du 1er essai.
- **AS2 (US1)** : le mock renvoie toujours des recettes 100% rejetées → après
  `properties.maxAttempts()` appels, `GenerationOutcome.Failure(GENERATION_IMPOSSIBLE)`, mock appelé
  exactement `maxAttempts` fois, aucun nouveau code d'erreur.
- **AS3 (US1)** : 1er essai mixte (une recette sûre, une rejetée) → résultat = la recette sûre
  uniquement, mock appelé **une seule fois** (pas de relance).
- **AS4 (US1) / SC-004** : aucun allergène déclaré → comportement et nombre d'appels strictement
  identiques à avant cette tâche (test de non-régression explicite).
- **AS5 (US1)** : 1er essai 100% sûr → mock appelé une seule fois.
- **AS6 (US1)** : retour correctif envoyé, la réponse suivante contient encore un ingrédient interdit
  (mais pas tous) → cette réponse est recontrôlée comme la précédente (si elle est aussi 100% rejetée,
  nouvelle relance ; si elle est mixte, les recettes sûres de CET essai sont renvoyées) — le détecteur
  ne fait jamais confiance au retour correctif.
- **Edge case « même ingrédient rejeté plusieurs fois »** : deux essais rejetés de suite avec le même
  ingrédient interdit → le 3e appel reçoit l'union (pas de doublon, mais pas de perte si un essai a vu
  un ingrédient que l'autre n'a pas vu).
- **Edge case « allergènes multiples »** : deux allergènes déclarés, chacun avec son ingrédient
  interdit sur le 1er essai → le retour correctif transmis au 2e appel contient les deux, chacun
  rattaché à son allergène (vérifier via le `GenerationContext` capturé, pas seulement le texte du
  prompt).

**Acceptance Criteria** (reprend spec.md SC-001 à SC-004, FR-001 à FR-008) :
- `SC-001` : avec le mock « rejeté puis sûr », 100 % des cas du jeu de test aboutissent à des recettes
  sans ingrédient interdit, sans intervention de l'utilisatrice.
- `SC-002` : dans aucun des tests ci-dessus une recette avec ingrédient interdit n'est renvoyée.
- `SC-004` : le test AS4 prouve l'absence de surcoût sans allergène.
- `./mvnw test` passe (suite complète : 009, 008, 004, 012 inclus, aucune régression).

---

## Task 5: Plafond d'essais partagé et journalisation (US3)

**Story**: US3 (P2) — Garder la génération rapide et bornée en coût

**Dépend de**: Task 4 (la boucle de rattrapage doit exister)

**Fichiers**:
- Modifier `backend/src/test/java/com/gremlinkitchen/backend/service/GenerationServiceTest.java`
  (ajout de tests ; le code de production de Task 4 couvre déjà le plafond et le log, cette tâche
  vérifie et complète ce qui manquerait)
- Si la revue de Task 4 a laissé un doute sur un point du plafond ou du log, le corriger dans
  `GenerationService.java`

**Description**:

Cette tâche est volontairement une tâche de vérification/complément plutôt que de nouvelle
fonctionnalité : Task 4 doit déjà respecter le plafond unique et journaliser le nombre d'essais. Ici,
on ajoute les tests qui le prouvent explicitement à l'échelle de la spec (US3), indépendamment des
scénarios déjà couverts par Task 4 :

**Tests à écrire en premier** :
- **SC-003** : avec un mock qui échoue systématiquement (structure invalide une fois sur deux, rejet
  d'allergène l'autre), le nombre total d'appels au mock pour une seule demande ne dépasse jamais
  `properties.maxAttempts()`, quel que soit l'enchaînement des motifs de relance (FR-005 : les deux
  motifs partagent le même compteur).
- **US3 AS2 / FR-006** : vérifier qu'une demande ayant consommé plusieurs essais internes n'incrémente
  le compteur de génération par période (`isRateLimited()` / `generationsInWindow`) qu'une seule fois
  — par exemple en inspectant que `properties.maxGenerationsPerPeriod()` limite le nombre de
  *demandes*, pas le nombre d'essais (test d'intégration léger : plusieurs demandes consécutives
  provoquant chacune un rattrapage interne, vérifier que le plafond par période est atteint après
  `maxGenerationsPerPeriod` *demandes*, pas avant).
- **US3 AS3** : le mock renvoie un échec fournisseur (`RawGenerationResult.Failure`) pendant une
  relance en cours → l'erreur existante du contrat s'applique (`mapProviderFailure`), sans nouveau
  code, sans recette renvoyée.
- **FR-015** : capturer les logs (ex. `ListAppender` Logback ou équivalent déjà utilisé ailleurs dans
  le projet si un tel utilitaire existe — sinon vérifier simplement, via un test ciblé, qu'aucune
  exception n'est levée et que le comportement attendu est observable ; ne pas introduire de nouvelle
  dépendance de test uniquement pour capturer un log si le projet n'en a pas déjà un usage établi :
  dans ce cas, documenter dans le commit que FR-015 est couvert par relecture du code plutôt que par
  test automatisé, et le signaler explicitement au rapport de tâche).

**Acceptance Criteria**:
- Aucune régression sur `./mvnw test`.
- Le rapport de tâche indique explicitement si FR-015 a été couverte par un test automatisé ou par
  relecture (voir ci-dessus), pour que la revue de tâche tranche.

---

## Task 6: Allergènes cachés — compléter la table (US2)

**Story**: US2 (P1) — Reconnaître les allergènes cachés dans les produits transformés

**Fichiers**:
- Modifier `backend/src/main/resources/allergen-table.txt`
- Modifier `backend/src/test/java/com/gremlinkitchen/backend/service/AllergenMatcherTest.java`

**Description**:

Lire d'abord `specs/009-allergen-rejection/contracts/allergen-table-format.md` pour le format exact
(déjà appliqué par le fichier existant). Dans le groupe `[gluten]` de
`backend/src/main/resources/allergen-table.txt` :
- ajouter `sauce soja` à la ligne `term:` (produit caché contenant du blé — FR-009) ;
- ajouter `sauce soja sans gluten` à la ligne `exclude:` (variante explicitement sans l'allergène —
  FR-011 ; l'exclusion l'emporte sur la correspondance, comme le fait déjà le chargeur pour les autres
  exclusions de ce fichier).

Ne toucher à aucun autre groupe ni aucune autre ligne. Chaque ligne ajoutée est, selon CLAUDE.md, « un
contenu de sécurité alimentaire » : elle doit avoir son test dédié et être relue par un autre
développeur avant livraison (signalé explicitement dans le rapport de tâche et dans la revue).

**Tests à écrire en premier** (dans `AllergenMatcherTest`, style déjà en place dans ce fichier) :
- `"gluten"` déclaré, ingrédient `"sauce soja"` → correspondance trouvée (rejet) — spec.md US2 AS1.
- `"gluten"` déclaré, ingrédient `"sauce soja sans gluten"` → pas de correspondance (l'exclusion
  l'emporte) — spec.md US2 AS2.
- `"arachide"` déclaré (pas `"gluten"`), ingrédient `"sauce soja"` → pas de correspondance pour cet
  allergène — spec.md US2 AS3 (la correspondance ne vaut que pour l'allergène visé, FR-010).
- `"soja"` déclaré, ingrédient `"sauce soja"` → correspondance trouvée (comportement déjà existant
  avant cette tâche, test de non-régression) — spec.md US2 AS4.

**Acceptance Criteria**:
- `SC-005` : 100 % des cas ci-dessus se comportent comme attendu.
- `SC-006` : une recette contenant « sauce soja » avec « gluten » déclaré est rejetée, que le modèle
  l'ait choisie ou non (déjà garanti par le contrôle côté back, ce test le confirme pour ce cas
  précis).
- `./mvnw test` passe (y compris `AllergenMatcherTest` au complet : aucune ligne existante cassée).

---

## Task 7: Ingrédients cachés du garde-manger — vérifier le traitement existant (US2, FR-012)

**Story**: US2 (P1)

**Dépend de**: Task 6 (la table doit déjà connaître « sauce soja » → gluten)

**Fichiers**:
- Modifier `backend/src/test/java/com/gremlinkitchen/backend/service/AllergenGuardTest.java` (ou
  `GenerationServiceTest.java` si c'est le niveau le plus direct pour ce scénario — choisir celui déjà
  utilisé pour des cas équivalents de la 009)

**Description**:

FR-012 attend qu'un ingrédient du **garde-manger** correspondant à un allergène caché (ex. « sauce
soja » dans le garde-manger, « gluten » déclaré) suive exactement le traitement déjà en place pour un
allergène non caché (009, FR-011 et FR-015) : écarté de ce qui est transmis au modèle, et signalé par
un avis. Cette tâche ne devrait **nécessiter aucun changement de code** — le mécanisme
`AllergenGuard.filterPantry`/`noticesFor` est déjà piloté par la table, donc l'ajout de Task 6 suffit à
le couvrir. Le but de cette tâche est d'écrire le test qui le prouve, pour que spec.md US2 scénario 5
soit une garantie testée et non une supposition.

**Tests à écrire en premier** :
- garde-manger contenant « sauce soja », profil avec « gluten » déclaré → le pantry filtré pour l'appel
  au modèle ne contient pas « sauce soja », et un avis mentionnant cet ingrédient/cet allergène est
  présent dans le résultat (même format que les avis existants de la 009).

**Acceptance Criteria**:
- Si le test passe sans modification de code de production, le rapport de tâche le dit explicitement
  (« FR-012 déjà couvert par le mécanisme de la 009 + Task 6, aucun code ajouté, seulement le test »).
  Si un écart apparaît, le signaler comme NEEDS_CONTEXT plutôt que de le corriger silencieusement : ce
  serait un signe que la table seule ne suffit pas, à adjudiquer avant de continuer.
- `./mvnw test` passe.

---

## Dependencies & Execution Order

- **Task 1, Task 2, Task 3** : fondation de US1, sans dépendance entre elles (fichiers disjoints), mais
  **ce plan les exécute dans l'ordre 1 → 2 → 3** par prudence (même développeur session, pas de valeur
  à les paralléliser ici).
- **Task 4** dépend de Task 1, 2 et 3 (les utilise toutes les trois).
- **Task 5** dépend de Task 4 (vérifie son comportement).
- **Task 6** est indépendante de US1 (Task 1-5) : pure donnée + test sur `AllergenMatcher`, aucun
  fichier en commun. Exécutée après US1 dans ce plan uniquement pour garder un flux séquentiel simple ;
  elle pourrait être faite en premier sans rien casser.
- **Task 7** dépend de Task 6.

Ordre retenu pour l'exécution : **1, 2, 3, 4, 5, 6, 7**.

## MVP

User Story 1 (Task 1 à 5) couvre le constat principal du benchmark (rattrapage + plafond) ; User
Story 2 (Task 6 à 7) couvre les allergènes cachés. Les deux sont P1 dans spec.md : aucune des deux
n'est une extension facultative, mais US1 est listée en premier dans spec.md et touche plus de code —
elle est traitée d'abord.
