# Tasks: Garde-manger modifiable avec autocomplétion

**Input**: documents de conception de `specs/007-pantry-crud-autocomplete/`

**Prerequisites**: [plan.md](./plan.md), [spec.md](./spec.md), [research.md](./research.md), [data-model.md](./data-model.md), [contracts/pantry-crud-behavior.md](./contracts/pantry-crud-behavior.md), [quickstart.md](./quickstart.md). Contrat 1.1.0 (`contract/openapi.yaml`) et socle front 010 déjà fusionnés : aucune modification de contrat dans cette feature.

**Tests**: demandés (constitution, principe IV : chaque règle de la spec a au moins un test). Dans chaque story, écrire les tests avant le code et vérifier qu'ils échouent.

**Format**: `- [ ] Txxx [P?] [USn?] Description avec chemin de fichier`. `[P]` = parallélisable (fichiers différents, pas de dépendance non terminée).

**Conventions**: back = `backend/src/main/java/com/gremlinkitchen/backend/` (abrégé `BACK/`), tests back = `backend/src/test/java/com/gremlinkitchen/backend/` (abrégé `BACKTEST/`), front = `frontend/src/app/` (abrégé `FRONT/`). Back : uniquement les packages `controller/ service/ repository/ model/ dto/`. Front : composants sans service injecté, mutations d'état uniquement via `PantryStateService`. Aucun commit sans demande explicite.

## Phase 1: Setup

- [X] T001 Vérifier la base de départ : lancer `./mvnw test` (depuis `backend/`) et `ng test --watch=false` (depuis `frontend/`) et noter les échecs préexistants éventuels avant toute modification.

---

## Phase 2: Foundational (bloque toutes les user stories)

**But**: socle back (identifiant, normalisation, erreurs, reset du jeu de départ) et socle front (codes d'erreur, types) commun aux 4 stories.

### Back

- [X] T002 Écrire le test `BACKTEST/repository/StarterPantrySeedTest.java` : après modification/suppression d'ingrédients, ré-exécuter `data.sql` ramène exactement le jeu de départ (FR-018, SC-008) ; conserver les assertions existantes (35 à 45 lignes, noms uniques, quantités > 0).
- [X] T003 Modifier `backend/src/main/resources/data.sql` : ajouter `DELETE FROM pantry_ingredient;` avant le `MERGE` existant et corriger le commentaire d'en-tête (« idempotent… » devient « remise à zéro à chaque démarrage », FR-018).
- [X] T004 [P] Écrire `BACKTEST/service/IngredientNameNormalizerTest.java` : « Œufs », « Oeufs », « oeufs » et « ` oeufs ` » donnent la même clé ; « Crème fraîche » donne `creme fraiche` ; casse et espaces de bord ignorés (FR-005, research.md §2).
- [X] T005 Créer `BACK/service/IngredientNameNormalizer.java` (package-private) : clé = NFD, suppression des diacritiques, « œ » → « oe », trim, minuscules ; faire passer T004.
- [X] T006 [P] Créer les exceptions métier dans `BACK/service/` : `InvalidIngredientException.java`, `IngredientNotFoundException.java`, `DuplicateIngredientException.java` (sans détail technique dans les messages).
- [X] T007 [P] Créer `BACK/dto/IngredientRequest.java` (record `name`, `quantity`, `unit` ; corps commun de POST et PUT, champs inconnus ignorés) et `BACK/dto/IngredientSuggestionsResponse.java` (record `suggestions`).
- [X] T008 Modifier `BACK/model/PantryIngredient.java` : ajouter `getId()` et `update(name, quantity, unit)` (pas de setters) ; contraintes de `data-model.md` « Ingrédient du garde-manger.name », « .quantity », « .unit » inchangées.
- [X] T009 Modifier `BACK/dto/IngredientResponse.java` (ajout de `String id`, chaîne) et son mapping dans `BACK/service/PantryService.java` ; adapter les tests existants qui comparent le JSON exact : `BACKTEST/repository/PantryReadsFromStorageTest.java`, `BACKTEST/controller/PantryControllerTest.java`, `BACKTEST/controller/PantryControllerEmptyAndErrorTest.java` (ajout de `id` dans les attentes, cf. `contract/examples/valid/ingredient-with-id.json`).
- [X] T010 [P] Écrire `BACKTEST/controller/PantryExceptionHandlerTest.java` : chaque exception métier et `HttpMessageNotReadableException` (JSON invalide, unité inconnue, type de champ erroné) produisent le `{code, message}` du contrat (400 `INVALID_REQUEST`, 404 `INGREDIENT_NOT_FOUND`, 409 `INGREDIENT_ALREADY_EXISTS`) ; `GenerationController` reste inchangé.
- [X] T011 Créer `BACK/controller/PantryExceptionHandler.java` (`@RestControllerAdvice` limité aux contrôleurs du garde-manger par `assignableTypes`, renvoie `ApiErrorResponse`, messages en français) ; faire passer T010.

### Front

- [X] T012 [P] Étendre `FRONT/core/api/api-error.spec.ts` puis modifier `FRONT/core/contract/recipe.models.ts` (`ApiErrorCode` + `INVALID_REQUEST`, `INGREDIENT_NOT_FOUND`, `INGREDIENT_ALREADY_EXISTS`), `FRONT/core/api/api-error.ts` (`API_ERROR_CODES` et `CODED_ERROR_STATUSES` + 400, 404, 409) et `FRONT/core/api/api-error-messages.ts` (message commun pour chaque nouveau code, exigé par `Record<ApiErrorCause, string>`). Si la 008 ou la 009 a déjà ajouté `INVALID_REQUEST`, ne pas le dupliquer.
- [X] T013 [P] Modifier `FRONT/features/pantry/models/pantry/pantry.model.ts` : `PantryIngredient.id`, `IngredientDraft`, `IngredientFormErrors`, `SaveStatus`, requête d'écriture, `IngredientSuggestions` (voir `data-model.md`, section Front) ; adapter les fakes des specs existantes du garde-manger.
- [X] T014 [P] Créer `FRONT/features/pantry/services/pantry-error-messages/pantry-error-messages.ts` : surcharges `ApiErrorMessageOverrides` pour `INGREDIENT_ALREADY_EXISTS` (« Cet ingrédient existe déjà dans votre garde-manger. »), `INGREDIENT_NOT_FOUND` (« Cet ingrédient n'existe plus. ») et `INVALID_REQUEST` ; avec son test.
- [X] T015 Supprimer `FRONT/features/pantry/pages/pantry/pantry.component.readonly.spec.ts` (contredit FR-001 à FR-003).

**Checkpoint**: `./mvnw test` vert (T002 et T004 passent, tests adaptés compris) ; `ng test --watch=false` vert.

---

## Phase 3: User Story 1 — Ajouter un ingrédient (P1)

**But**: ajouter un ingrédient (nom, quantité, unité), le voir dans la liste, le retrouver après rechargement, refus lisibles.

**Test indépendant**: ajouter un ingrédient absent, vérifier son affichage puis sa présence après rechargement ; « oeufs » refusé comme doublon de « Œufs » ; champs invalides refusés avec un message par champ.

### Tests US1

- [ ] T016 [P] [US1] Écrire `BACKTEST/service/PantryServiceWriteTest.java` (partie création) : création valide (nom rogné, casse conservée), nom vide/espaces, nom > 100 points de code, quantité ≤ 0, doublon par clé normalisée (« oeufs » vs « Œufs ») → exceptions du contrat (FR-004, FR-005 ; champs : data-model.md « Ingrédient du garde-manger.name », « .quantity », « .unit »).
- [ ] T017 [P] [US1] Écrire `BACKTEST/controller/PantryIngredientWriteControllerTest.java` (partie POST) : 200 avec `id` (corps conforme à `contract/examples/valid/ingredient-create-request-valid.json`), 400 (exemples `invalid/ingredient-create-*.json`, JSON invalide), 409 ; vérifier l'effet sur `GET /api/pantry` ; champ inconnu ignoré.
- [ ] T018 [P] [US1] Écrire `FRONT/features/pantry/services/ingredient-form-validation/ingredient-form-validation.spec.ts` : nom vide/espaces, nom > 100 caractères, quantité absente/non numérique/≤ 0, unité absente → un message par champ (FR-004, FR-009).
- [ ] T019 [P] [US1] Étendre `FRONT/features/pantry/services/pantry-api/pantry-api.service.spec.ts` (création : `POST ${API_BASE_URL}/api/pantry/ingredients`, timeout) et `FRONT/features/pantry/services/pantry-state/pantry-state.service.spec.ts` (ajout visible sans rechargement et trié, statut `saving` puis `idle`, erreur 409/400/réseau conservée avec la saisie, double envoi ignoré — FR-013, FR-014, FR-015).
- [ ] T020 [P] [US1] Écrire `FRONT/features/pantry/components/ingredient-form/ingredient-form.component.spec.ts` (composant dumb : erreurs par champ avant envoi, bouton désactivé pendant `saving`, saisie conservée après échec, libellés en français, utilisable au clavier — FR-009, FR-013, FR-016, FR-020) et compléter `FRONT/features/pantry/pages/pantry/pantry.component.spec.ts` (ajout depuis l'état vide, message de doublon, panne serveur).

### Implémentation US1

- [ ] T021 [US1] Ajouter la création dans `BACK/service/PantryService.java` (validation manuelle, contrôle d'unicité par `IngredientNameNormalizer` sur les ingrédients existants, enregistrement du nom rogné) ; faire passer T016.
- [ ] T022 [US1] Ajouter `POST /api/pantry/ingredients` dans `BACK/controller/PantryController.java` (`@CrossOrigin(origins = "http://localhost:4200")`, 200 avec `IngredientResponse`) ; faire passer T017.
- [ ] T023 [P] [US1] Créer `FRONT/features/pantry/services/ingredient-form-validation/ingredient-form-validation.ts` (fonction pure `validateIngredientForm`) ; faire passer T018.
- [ ] T024 [US1] Ajouter `createIngredient` dans `FRONT/features/pantry/services/pantry-api/pantry-api.service.ts` (chemin `PANTRY_PATH` + `/ingredients`, `API_BASE_URL`, timeout) et la mutation d'ajout, `saveStatus` et erreur d'écriture dans `FRONT/features/pantry/services/pantry-state/pantry-state.service.ts` (signaux privés exposés en lecture seule, messages via `messageFor` et T014) ; faire passer T019.
- [ ] T025 [P] [US1] Créer `FRONT/features/pantry/components/ingredient-form/ingredient-form.component.{ts,html,css}` (dumb, OnPush : champs nom/quantité/unité, erreurs par champ, bouton désactivé, sortie `save`) ; faire passer T020.
- [ ] T026 [US1] Modifier `FRONT/features/pantry/pages/pantry/pantry.component.{ts,html}` : afficher le formulaire d'ajout (y compris depuis l'état vide « Votre garde-manger est vide »), relier au service d'état, `track ingredient.id`, message d'erreur d'écriture en `role="alert"` ; faire passer T020 (partie page).

**Checkpoint**: US1 démontrable seule (parcours 3 et 4 de `quickstart.md`, sans autocomplétion).

---

## Phase 4: User Story 2 — Autocomplétion du nom (P1)

**But**: suggestions pertinentes à partir de 2 caractères, insensibles casse/accents, choix souris et clavier, annoncées au lecteur d'écran, saisie libre toujours permise.

**Test indépendant**: saisir « oeuf » puis « creme » : « Œufs » et « Crème fraîche » sont proposés ; choisir une suggestion remplit le champ ; saisie sans correspondance : aucune liste, aucune erreur.

### Tests US2

- [ ] T027 [P] [US2] Écrire `BACKTEST/service/IngredientSuggestionServiceTest.java` : insensible à la casse et aux accents, préfixe avant sous-chaîne, au plus 10, aucun résultat = liste vide ; contrôle du fichier de suggestions (non vide, 150 à 500 noms, aucune ligne vide, aucune clé en double, aucun nom > 100 points de code) (FR-010, FR-012, FR-019).
- [ ] T028 [P] [US2] Écrire `BACKTEST/controller/IngredientSuggestionControllerTest.java` : 200 conforme à `contract/examples/valid/suggestions-non-empty.json` et `suggestions-empty.json`, 400 `INVALID_REQUEST` si `query` absent, vide ou > 60 caractères, suggestions indépendantes du contenu du garde-manger.
- [ ] T029 [P] [US2] Écrire `FRONT/features/pantry/services/ingredient-suggestions/ingredient-suggestions.service.spec.ts` (aucun appel sous 2 caractères, saisie tronquée à 60 caractères, antirebond ~200 ms, dernier appel gagnant, liste vide sans erreur, échec réseau silencieux) et `FRONT/features/pantry/components/ingredient-name-autocomplete/ingredient-name-autocomplete.component.spec.ts` (rôles ARIA combobox/listbox/option, `aria-activedescendant`, flèches + Entrée + Échap, clic, région `aria-live` annonçant le nombre de suggestions, saisie libre non bloquée — FR-011, FR-020).

### Implémentation US2

- [ ] T030 [P] [US2] Rédiger `backend/src/main/resources/ingredient-suggestions.txt` : liste curée maison en français (150 à 500 noms, un par ligne, UTF-8, écrite par l'équipe ; `ingrds_500.txt` en inspiration seulement, sans copie).
- [ ] T031 [US2] Créer `BACK/service/IngredientSuggestionService.java` (chargement unique du fichier, filtre via `IngredientNameNormalizer`, préfixe puis sous-chaîne, limite 10) ; faire passer T027.
- [ ] T032 [US2] Créer `BACK/controller/IngredientSuggestionController.java` (`GET /api/pantry/ingredients/suggestions`, `@CrossOrigin`, validation de `query` 1 à 60 caractères → 400 via les exceptions de T006/T011) ; faire passer T028.
- [ ] T033 [P] [US2] Ajouter `suggestIngredients` dans `FRONT/features/pantry/services/pantry-api/pantry-api.service.ts` (`GET …/ingredients/suggestions?query=`) et créer `FRONT/features/pantry/services/ingredient-suggestions/ingredient-suggestions.service.ts` (signals, antirebond, seuil de 2 caractères, troncature à 60) ; faire passer la partie service de T029.
- [ ] T034 [P] [US2] Créer `FRONT/features/pantry/components/ingredient-name-autocomplete/ingredient-name-autocomplete.component.{ts,html,css}` (dumb, OnPush, motif ARIA combobox, entrées `query`/`suggestions`, sorties `queryChange`/`suggestionChosen`) ; faire passer la partie composant de T029.
- [ ] T035 [US2] Intégrer le champ d'autocomplétion dans `FRONT/features/pantry/components/ingredient-form/ingredient-form.component.{ts,html}` et relier `IngredientSuggestionsService` dans `FRONT/features/pantry/pages/pantry/pantry.component.ts` ; compléter `ingredient-form.component.spec.ts` et `pantry.component.spec.ts` (suggestion choisie = doublon accepté à la sélection, refusé à la validation).

**Checkpoint**: US1 et US2 ensemble (parcours 2 à 4 de `quickstart.md`).

---

## Phase 5: User Story 3 — Modifier un ingrédient (P1)

**But**: modifier nom, quantité ou unité ; annuler ; refus lisibles ; gestion de l'ingrédient disparu entre-temps.

**Test indépendant**: changer la quantité d'un ingrédient, valider, vérifier l'affichage puis la persistance après rechargement.

### Tests US3

- [ ] T036 [P] [US3] Compléter `BACKTEST/service/PantryServiceWriteTest.java` (partie modification) : mise à jour valide, même nom pour le même ingrédient accepté, nom déjà porté par un autre → doublon, valeurs invalides → 400, `id` inconnu ou non numérique → introuvable (FR-002, FR-005, FR-006).
- [ ] T037 [P] [US3] Compléter `BACKTEST/controller/PantryIngredientWriteControllerTest.java` (partie PUT) : 200 (exemple `ingredient-update-request-valid.json`), 400, 404 `INGREDIENT_NOT_FOUND`, 409 ; le 404 précède la validation du corps pour un `id` inconnu.
- [ ] T038 [P] [US3] Compléter les specs front : `pantry-api.service.spec.ts` (`PUT …/ingredients/{id}`), `pantry-state.service.spec.ts` (remplacement dans la liste, valeurs d'origine conservées en cas d'échec, 404 → rechargement de la liste et message « n'existe plus »), `FRONT/features/pantry/components/ingredient-row/ingredient-row.component.spec.ts` (mode édition, annulation sans effet) et `pantry.component.spec.ts`.

### Implémentation US3

- [ ] T039 [US3] Ajouter la modification dans `BACK/service/PantryService.java` (`@Transactional`, recherche par id, unicité hors ingrédient courant, `PantryIngredient.update`) ; faire passer T036.
- [ ] T040 [US3] Ajouter `PUT /api/pantry/ingredients/{id}` dans `BACK/controller/PantryController.java` (identifiant non numérique traité comme introuvable) ; faire passer T037.
- [ ] T041 [US3] Ajouter `updateIngredient` dans `pantry-api.service.ts` et la mutation de modification (avec rechargement sur 404) dans `pantry-state.service.ts` ; faire passer la partie service de T038.
- [ ] T042 [P] [US3] Créer `FRONT/features/pantry/components/ingredient-row/ingredient-row.component.{ts,html,css}` (dumb : affichage, bascule en mode édition, réutilise le formulaire/la validation, sorties `update`/`cancel`) ; faire passer la partie composant de T038.
- [ ] T043 [US3] Modifier `pantry.component.{ts,html}` pour remplacer les lignes de la table par `ingredient-row` et relier la modification.

**Checkpoint**: US1 à US3 démontrables (parcours 5 de `quickstart.md`).

---

## Phase 6: User Story 4 — Supprimer un ingrédient (P1)

**But**: supprimer après confirmation explicite ; annuler ; suppression d'un ingrédient déjà supprimé sans erreur bloquante ; état vide.

**Test indépendant**: supprimer un ingrédient, vérifier sa disparition puis son absence après rechargement.

### Tests US4

- [ ] T044 [P] [US4] Compléter `BACKTEST/service/PantryServiceWriteTest.java` et `BACKTEST/controller/PantryIngredientWriteControllerTest.java` (suppression) : 204 sans corps, 404 si absent ou déjà supprimé, l'ingrédient disparaît de `GET /api/pantry` et du garde-manger lu par `PantryReader` (FR-003, FR-006, FR-008).
- [ ] T045 [P] [US4] Compléter les specs front : `pantry-api.service.spec.ts` (`DELETE`), `pantry-state.service.spec.ts` (retrait de la liste, 404 → rechargement et message lisible, dernier ingrédient → état vide), `ingredient-row.component.spec.ts` (confirmation en ligne « Confirmer » / « Annuler », annulation = aucun appel), `pantry.component.spec.ts` (message « Votre garde-manger est vide » et ajout toujours possible).

### Implémentation US4

- [ ] T046 [US4] Ajouter la suppression dans `BACK/service/PantryService.java` et `DELETE /api/pantry/ingredients/{id}` dans `BACK/controller/PantryController.java` (204) ; faire passer T044.
- [ ] T047 [US4] Ajouter `deleteIngredient` dans `pantry-api.service.ts` et la mutation de suppression dans `pantry-state.service.ts` ; faire passer la partie service de T045.
- [ ] T048 [US4] Ajouter la confirmation en ligne dans `ingredient-row.component.{ts,html}` et la relier dans `pantry.component.{ts,html}` ; faire passer la partie composant de T045.

**Checkpoint**: parcours complet ajout, modification, suppression (parcours 3 à 7 de `quickstart.md`).

---

## Phase 7: Polish & transversal

- [ ] T049 Renommer et adapter `BACKTEST/controller/PantryReadOnlyTest.java` (par exemple `PantryRootMethodsTest`) : POST/PUT/PATCH/DELETE sur `/api/pantry` restent en 405, l'intention « lecture seule » est retirée.
- [ ] T050 Ajouter un test de requête pré-vol CORS (PUT et DELETE depuis `http://localhost:4200`) dans `BACKTEST/controller/` et corriger les `@CrossOrigin` si nécessaire (research.md §11).
- [ ] T051 [P] Ajouter un test d'intégration `@SpringBootTest` « démarrage du back = jeu de départ exact » (SC-008) : modifier la table, relancer le contexte (ou ré-exécuter `data.sql`), constater le jeu de départ et un profil d'allergènes inchangé si la 009 est présente.
- [ ] T052 [P] Documenter dans `backend/README.md` (et `frontend/README.md` si pertinent) le garde-manger modifiable, la remise à zéro à chaque démarrage et le fichier de suggestions.
- [ ] T053 Contrôle d'architecture avant clôture : aucune classe back hors de `controller/ service/ repository/ model/ dto/` ; front uniquement sous `features/pantry/{pages,components,services,models}` et `core/api`, `core/contract` ; composants sans service injecté ; relecture de `CLAUDE.md` du projet et de la constitution.
- [ ] T054 [P] Mettre à jour la collection Bruno `bruno/` (format YAML, une requête par fichier, `auth: inherit`, même structure que `bruno/get pantry list mvp1.yml`) : ajouter les requêtes `create ingredient` (`POST http://localhost:8080/api/pantry/ingredients`, corps JSON d'après `contract/examples/valid/ingredient-create-request-valid.json`), `update ingredient` (`PUT …/api/pantry/ingredients/{id}`, corps d'après `ingredient-update-request-valid.json`), `delete ingredient` (`DELETE …/api/pantry/ingredients/{id}`) et `suggest ingredients` (`GET …/api/pantry/ingredients/suggestions?query=creme`), avec un `seq` qui suit les requêtes existantes ; vérifier que chacune répond comme attendu sur un back lancé (200 avec `id`, 204, 409 sur un doublon, 404 sur un `id` inconnu). Ne pas toucher aux requêtes de profil ou d'envie (specs 008/009).
- [ ] T055 Exécuter la suite complète (`./mvnw test` ; `ng test --watch=false` ; `ContractExamplesTest` ; `contract-examples.spec.ts`) puis dérouler `quickstart.md` de bout en bout (SC-006, moins de 3 minutes).

---

## Dependencies & Execution Order

- **Phase 1** → **Phase 2** (bloque tout) → **Phases 3 à 6** → **Phase 7** (T054, collection Bruno, après les endpoints des phases 3 à 6).
- **US1** après la phase 2 : première tranche verticale (MVP).
- **US2** : back indépendant de US1 ; la partie front s'intègre dans le formulaire créé par US1 (T035 dépend de T025/T026).
- **US3** dépend de US1 (formulaire, validation, service d'état) ; **US4** dépend de US3 pour `ingredient-row` (T048 dépend de T042).
- Dans chaque story : tests d'abord (doivent échouer), puis services, puis contrôleurs/composants, puis page.
- Tâches back et front d'une même story sont indépendantes l'une de l'autre dès que le contrat 1.1.0 (déjà figé) est lu.

## Parallel Opportunities

- Phase 2 : T004, T006, T007, T010, T012, T013, T014 (fichiers différents).
- US1 : T016 à T020 (tests), puis T023 et T025 en parallèle de T021/T022.
- US2 : T027, T028, T029, T030 ensemble ; T033 et T034 ensemble.
- US3 : T036, T037, T038 ensemble. US4 : T044 et T045 ensemble.
- Trois personnes : une sur le back (T002 à T011, puis services/contrôleurs de chaque story), une sur le front (T012 à T015, puis services/composants), une sur la liste curée et la documentation (T030, T052).

## Implementation Strategy

1. **MVP** : Phases 1, 2 et US1 (ajout avec validation et doublons) : le garde-manger n'est plus figé et reste démontrable.
2. Ajouter **US2** (autocomplétion), puis **US3** (modification), puis **US4** (suppression), en validant chaque checkpoint.
3. Phase 7 pour la conformité (405, CORS, reset, documentation, architecture) avant toute pull request.
4. Coordination 008/009 : T012 ajoute les codes d'erreur partagés ; la première feature livrée le fait, les autres s'y adaptent.
