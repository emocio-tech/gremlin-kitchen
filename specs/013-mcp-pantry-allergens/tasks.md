---

description: "Liste de tâches : serveur MCP garde-manger et allergènes"
---

# Tasks: Serveur MCP garde-manger et allergènes

**Input**: Design documents from `/specs/013-mcp-pantry-allergens/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/mcp-tools.md, quickstart.md. Specs 007 (CRUD garde-manger) et 009 (profil d'allergènes) livrées.

**Tests**: inclus : FR-017 et la constitution (principe IV) l'exigent. Aucun appel au vrai LLM ; le back est simulé.

**Organization**: tâches groupées par user story. Tous les chemins sont relatifs à la racine du dépôt ; le code est dans `mcp-server/` (module séparé, aucune classe ajoutée dans `backend/`).

## Format: `[ID] [P?] [Story] Description`

- **[P]** : parallélisable (fichiers différents, sans dépendance)
- **[Story]** : US1, US2, US3

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: création du module `mcp-server/`

- [X] T001 Créer le module Maven `mcp-server/` (pom.xml Java 25, parent Spring Boot 4.1.3, import du BOM `spring-ai-bom` 2.0.3 comme dans `backend/pom.xml`, starter serveur MCP Spring AI : confirmer le nom exact de l'artefact, `spring-boot-starter-test`) et copier le wrapper Maven (`mvnw`, `mvnw.cmd`, `.mvn/`) depuis `backend/`
- [X] T002 Créer la classe de démarrage `mcp-server/src/main/java/com/gremlinkitchen/mcpserver/McpServerApplication.java`
- [X] T003 [P] Configurer `mcp-server/src/main/resources/application.properties` : transport stdio, bannière désactivée, journaux sur stderr uniquement (rien sur stdout hors protocole), propriété de l'URL du back (défaut `http://localhost:8080`, voir contracts/mcp-tools.md « Configuration »)
- [X] T004 [P] Ajouter `mcp-server/target/` au `.gitignore` du dépôt si absent

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: client HTTP du back et traduction d'erreurs, utilisés par tous les outils

**⚠️ CRITICAL**: aucune user story ne peut démarrer avant la fin de cette phase

- [X] T005 [P] Créer les DTO miroirs du contrat dans `mcp-server/src/main/java/com/gremlinkitchen/mcpserver/dto/` (`PantryIngredient`, `Pantry`, `Profile`, `UnitValue`) en suivant `contract/openapi.yaml` 1.1.0 ; champs et contraintes selon data-model.md `PantryIngredient.id`, `PantryIngredient.name`, `PantryIngredient.quantity`, `PantryIngredient.unit`, `Profile.allergens`
- [x] T006 [P] Écrire les tests de `ApiErrorTranslator` dans `mcp-server/src/test/java/com/gremlinkitchen/mcpserver/client/ApiErrorTranslatorTest.java` : 400 `INVALID_REQUEST`, 404 `INGREDIENT_NOT_FOUND`, 409 `INGREDIENT_ALREADY_EXISTS`, connexion refusée/délai dépassé, 5xx sans détail interne (table ToolError de data-model.md, FR-012)
- [x] T007 Implémenter `mcp-server/src/main/java/com/gremlinkitchen/mcpserver/client/ApiErrorTranslator.java` : `ApiError` et erreurs réseau → message français avec cause et correction possible (liste des unités valides pour 400) ; ne fait pas échouer T006
- [x] T008 [P] Écrire les tests de `GremlinKitchenApiClient` (back simulé via `MockRestServiceServer`) dans `mcp-server/src/test/java/com/gremlinkitchen/mcpserver/client/GremlinKitchenApiClientTest.java` : `GET /api/pantry`, `POST /api/pantry/ingredients`, `PUT` et `DELETE /api/pantry/ingredients/{id}`, `GET` et `PUT /api/profile`, propagation des erreurs HTTP ; utiliser les formes JSON de `contract/examples/valid/`
- [x] T009 Implémenter `mcp-server/src/main/java/com/gremlinkitchen/mcpserver/client/GremlinKitchenApiClient.java` (RestClient configuré avec l'URL du back de T003)

**Checkpoint**: client et traduction d'erreurs prêts

---

## Phase 3: User Story 1 - Gérer le garde-manger depuis un agent IA (Priority: P1) 🎯 MVP

**Goal**: un agent liste, ajoute, modifie et supprime les ingrédients du garde-manger (FR-001 à FR-005, FR-009 à FR-014)

**Independent Test**: via un test d'outil (back simulé) puis quickstart scénarios 1 à 7 : cycle ajout, liste, modification, suppression ; erreurs doublon, introuvable, invalide

### Tests for User Story 1

- [x] T010 [P] [US1] Écrire `mcp-server/src/test/java/com/gremlinkitchen/mcpserver/tool/PantryToolsTest.java` : liste (vide et non vide), ajout nominal, ajout doublon (409), modification partielle (relit puis `PUT` complet, same `id`), modification d'un `id` inconnu (404), suppression nominale et inconnue (404), demande invalide (400, message avec unités valides)

### Implementation for User Story 1

- [x] T011 [US1] Implémenter `mcp-server/src/main/java/com/gremlinkitchen/mcpserver/tool/PantryTools.java` : outils `list_pantry_ingredients`, `add_pantry_ingredient`, `update_pantry_ingredient`, `delete_pantry_ingredient` (noms, descriptions françaises et paramètres décrits selon contracts/mcp-tools.md, y compris les unités valides, FR-013) ; erreurs renvoyées en erreur d'outil via `ApiErrorTranslator` ; contraintes de `PantryIngredient.id`, `PantryIngredient.name`, `PantryIngredient.quantity` et `PantryIngredient.unit` laissées au back (aucune règle propre, FR-009) ; `update_pantry_ingredient` exige au moins un champ parmi name, quantity, unit
- [x] T012 [US1] Enregistrer les outils de `PantryTools` auprès du serveur MCP dans `mcp-server/src/main/java/com/gremlinkitchen/mcpserver/McpServerApplication.java` (ou une classe de configuration du même package) et vérifier que les tests de T010 passent

**Checkpoint**: le garde-manger est pilotable par un agent, démontrable seul (MVP)

---

## Phase 4: User Story 2 - Gérer la liste des allergènes depuis un agent IA (Priority: P1)

**Goal**: un agent liste, ajoute et retire des allergènes sans perdre les existants (FR-006 à FR-009)

**Independent Test**: test d'outil (back simulé) puis quickstart scénarios 8 et 9

### Tests for User Story 2

- [x] T013 [P] [US2] Écrire `mcp-server/src/test/java/com/gremlinkitchen/mcpserver/tool/AllergenToolsTest.java` : liste vide ; ajout qui conserve les allergènes existants (`GET` puis `PUT` avec la liste + le nouvel élément) ; ajout d'un allergène déjà déclaré (à la casse, aux accents ou au pluriel près) sans erreur bloquante ni doublon ; retrait d'un allergène présent sans toucher aux autres ; retrait d'un allergène absent → message clair, aucun `PUT` ; nom vide ou blanc → refus, aucun `PUT` ; limite de 20 éléments dépassée → erreur lisible (voir data-model.md `Profile.allergens`)

### Implementation for User Story 2

- [x] T014 [US2] Vérifier dans le code du back (`backend/src/main/java/com/gremlinkitchen/backend/`, spec 009) où vit l'algorithme de normalisation des allergènes (casse, accents, pluriel) et noter la conclusion dans `specs/013-mcp-pantry-allergens/research.md` (point ouvert de D4) ; ne rien modifier dans `backend/`
- [x] T015 [US2] Implémenter `mcp-server/src/main/java/com/gremlinkitchen/mcpserver/tool/AllergenTools.java` : outils `list_allergens`, `add_allergen`, `remove_allergen` (lecture puis remplacement de `Profile.allergens`, comparaison pour le retrait selon la conclusion de T014, descriptions françaises selon contracts/mcp-tools.md) ; la normalisation et les limites de `Profile.allergens` restent appliquées par le back, le module ne les redéfinit pas
- [x] T016 [US2] Enregistrer les outils de `AllergenTools` auprès du serveur MCP (même classe de configuration que T012) et vérifier que les tests de T013 passent

**Checkpoint**: garde-manger et allergènes pilotables, indépendamment

---

## Phase 5: User Story 3 - Découvrir et utiliser le serveur facilement (Priority: P2)

**Goal**: mise en route en moins de 10 minutes, actions découvertes par l'agent (FR-013, FR-016, SC-005)

**Independent Test**: test de protocole (liste des 7 outils) puis suivre uniquement le README sur un poste vierge

### Tests for User Story 3

- [X] T017 [P] [US3] Écrire `mcp-server/src/test/java/com/gremlinkitchen/mcpserver/McpProtocolIT.java` : démarrer le serveur contre un back simulé, vérifier que exactement 7 outils sont exposés avec description et paramètres décrits, qu'aucun outil lié aux recettes n'existe (FR-011) ni d'outil en masse (FR-014), et qu'un appel d'outil traverse le protocole

### Implementation for User Story 3

- [x] T018 [US3] Rédiger `mcp-server/README.md` en français : prérequis, démarrage du back, build du jar, déclaration du serveur stdio dans un agent (exemple `.mcp.json` pour Claude Code et configuration Claude Desktop), liste des 7 outils, exemples de demandes, dépannage (back injoignable) (FR-016)
- [x] T019 [US3] Ajouter une section « Serveur MCP » dans `CLAUDE.md` (commandes build/test depuis `mcp-server/`) et un lien dans `README.md` à la racine

**Checkpoint**: les trois stories sont livrées

---

## Phase 6: Polish & Cross-Cutting Concerns

- [X] T020 Exécuter `./mvnw clean package` et `./mvnw test` depuis `mcp-server/` ; tous les tests passent
- [X] T021 Jouer les 10 scénarios de `specs/013-mcp-pantry-allergens/quickstart.md` avec un vrai agent et le back démarré ; consigner les écarts (scénarios 1 à 10 joués par appels JSON-RPC sur le jar ; le 10, back injoignable, simulé par un port fermé)
- [X] T022 Vérifier la conformité : aucune classe ajoutée dans `backend/`, `contract/openapi.yaml` inchangé, aucun secret commité, identifiants en anglais, aucun détail technique interne dans les messages d'erreur
- [X] T023 Mesurer SC-001 (cycle complet en moins de 1 minute) et SC-003 (9 demandes sur 10 correctement routées) lors du jeu de scénarios de T021 (SC-001 et SC-003 validés par décision utilisateur)

---

## Dependencies & Execution Order

- **Setup (Phase 1)** → **Foundational (Phase 2)** → user stories → **Polish**.
- US1 et US2 dépendent seulement de la Phase 2 et sont indépendantes (fichiers distincts) ; la seule contrainte commune est l'enregistrement des outils (T012 puis T016 touchent la même classe de configuration, donc séquentiels).
- US3 dépend de US1 et US2 (T017 compte 7 outils) ; T018 peut être rédigé en parallèle.
- Dans chaque story : tests (qui doivent échouer d'abord) → implémentation.
- T014 précède T015.

## Parallel Opportunities

- Phase 1 : T003 et T004.
- Phase 2 : T005, T006 et T008 ensemble ; T007 après T006, T009 après T008.
- US1 et US2 en parallèle : T010 avec T013, puis T011 avec T015 (après T014).
- US3 : T017 et T018.

## Implementation Strategy

- **MVP** : Phase 1, Phase 2, puis US1 seule (garde-manger pilotable par un agent) : démontrable.
- **Livraison incrémentale** : ajouter US2 (allergènes), puis US3 (documentation et test de protocole), puis Polish.
