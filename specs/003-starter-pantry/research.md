# Research : Garde-manger de départ affiché

**Feature** : `003-starter-pantry` | **Date** : 2026-11-24

Aucun `NEEDS CLARIFICATION` ne subsiste dans le Technical Context : les points ouverts de la spec (source de la liste, stockage) sont tranchés ci-dessous, les choix structurants l'ont été avec l'équipe pendant la planification.

## 1. Contrat d'échange : source de vérité

- **Décision** : le contrat de la feature 002 est la source de vérité, sans duplication : `GET /api/pantry` → `{ "ingredients": [ { "name", "quantity", "unit" } ] }`, `quantity` > 0, `unit` ∈ `g, kg, ml, l, tsp, tbsp, unit`, liste vide possible (200, pas une erreur). Réf. : `contract/openapi.yaml` (source de vérité), `contract/CHANGELOG.md` et `contract/examples/`. Le brouillon `specs/002-api-contract/contracts/openapi.yaml` est obsolète.
- **Rationale** : constitution, principe I (contrat figé une seule fois) ; éviter deux définitions divergentes.
- **Alternatives écartées** : redéfinir un `contracts/pantry.md` propre à 003 (risque de divergence) ; attendre la fusion de 002 (bloque le plan sans nécessité).
- **Prérequis** : la 002 est fusionnée dans `main` (PR #7) et le contrat est gelé en 1.0.0. Toute évolution ultérieure passe d'abord par une entrée de `contract/CHANGELOG.md` (règle de gel), puis est répercutée ici.

## 2. Source de la liste du jeu de départ

- **Décision** : partir de `ingrds_500.txt` (dépôt public `hackora/Food`) comme **inspiration pour les noms courants**, puis curer, traduire en français et ajouter les quantités à la main. Le fichier n'est **pas** copié dans le dépôt.
- **Constat** : le fichier est une liste de 500 *mots* anglais triés par fréquence, pas une liste d'ingrédients : il mêle ingrédients (`salt`, `flour`, `eggs`, `tomatoes`…), adjectifs et verbes de recettes (`ground`, `chopped`, `fresh`, `or`, `of`…) et unités (`oz`, `cup`, `tbsp`). Aucune licence n'est déclarée sur le dépôt.
- **Rationale** : seuls les noms d'ingrédients courants en sont retenus (faits non protégeables) ; la liste finale est écrite par l'équipe, en français, avec des quantités cohérentes avec le contrat. Voir `data-model.md` §Jeu de départ.
- **Alternatives écartées** : import automatique du fichier (bruit, anglais, pas de quantités) ; liste 100 % maison sans source (écarte la piste du cahier des charges).

## 3. Stockage et chargement du jeu de départ

- **Décision** : table JPA `pantry_ingredient` ; jeu de départ chargé par un fichier **`data.sql`** (`backend/src/main/resources/data.sql`), **idempotent** (insertion uniquement des lignes dont le `name` n'existe pas déjà : `MERGE INTO … USING (VALUES …) … WHEN NOT MATCHED THEN INSERT`, syntaxe H2). Contrainte `UNIQUE` sur `name`.
- **Rationale** : choix de l'équipe (remplir la base simplement). Le `MERGE … WHEN NOT MATCHED` (et non `MERGE … KEY`) évite d'écraser, aux démarrages suivants, des quantités modifiées plus tard (jalon 72h) si la base devient persistante. La contrainte `UNIQUE` garantit l'absence de doublons même en cas de double exécution (FR-004).
- **Points techniques (doc Spring Boot 4.1)** :
  - Le chargement `data.sql` a lieu *avant* la création du schéma par Hibernate, sauf `spring.jpa.defer-datasource-initialization=true` : à positionner puisque le schéma est généré par JPA.
  - Par défaut, l'initialisation SQL n'a lieu que pour une base **embarquée en mémoire** ; pour une base H2 fichier il faudrait `spring.sql.init.mode=always`.
  - `ddl-auto` vaut par défaut `create-drop` en base embarquée.
- **Limite connue** : `backend/src/main/resources/application.properties` n'a pas pu être lu pendant la planification (lecture interdite pour les agents). Sa configuration H2 actuelle (en mémoire ou fichier, `ddl-auto`) est donc **à vérifier par l'équipe** ; les propriétés ci-dessus sont à ajouter si absentes. Le choix mémoire/fichier n'est pas imposé par cette feature : le `data.sql` idempotent fonctionne dans les deux cas.
- **Alternatives écartées** : `ApplicationRunner` + JSON (plus de code, pas demandé) ; Flyway (nouvelle dépendance, non autorisée, disproportionné pour une table).
- **Risque 72h** : une fois le garde-manger modifiable, `data.sql` ne devra plus être rejoué sur une base persistante contenant des suppressions (une ligne supprimée par l'utilisateur serait réinsérée). À traiter au plan du jalon 72h (ex. mode `never` ou migration de la mécanique de seed).

## 4. Tri alphabétique (FR-006)

- **Décision** : le back renvoie les ingrédients dans un ordre stable (identifiant croissant) ; le **front** les trie avec `Intl.Collator('fr')` dans un `computed`.
- **Rationale** : un `ORDER BY name` H2 trie par code de caractère : « Épinards » et « Œufs » passeraient après « Z ». Le collateur français range correctement accents et ligatures.
- **Alternatives écartées** : tri SQL (faux pour les accents) ; tri Java `Collator` côté back (couple le contrat à un ordre d'affichage, inutile puisque seule l'UI trie).

## 5. Entité ≠ DTO (FR-010)

- **Décision** : l'entité JPA n'est jamais sérialisée ; le contrôleur renvoie des `record` DTO (`PantryResponse`, `IngredientResponse`) qui reflètent exactement le contrat. L'`id` interne n'est pas exposé.
- **Rationale** : le stockage pourra évoluer (édition, propriétaire) sans changer la forme exposée ; le client ignore de toute façon les champs inconnus mais on n'en ajoute pas.
- **Unité** : `enum Unit` Java (`G, KG, ML, L, TSP, TBSP, UNIT`) persisté en `STRING`, sérialisé en minuscules (`g`, `kg`, …) conformément au contrat ; ce mapping est testé.

## 6. Lecture seule (FR-008, FR-009)

- **Décision** : un seul `@GetMapping("/api/pantry")` ; aucun `POST/PUT/PATCH/DELETE`. Le comportement par défaut de Spring MVC (405) est vérifié par un test. Côté front, le composant n'a aucun bouton autre que « Réessayer » (état erreur).
- **Alternatives écartées** : filtre bloquant explicite (inutile, le défaut suffit).

## 7. Emplacement et navigation du front

- **Décision** : design de référence = page dédiée « Garde-manger » (artefact Claude Design « Gremlin Kitchen — site web », cartes Desktop et Mobile garde-manger). Route `/pantry` en `loadComponent` ; `/` redirige vers `/pantry` et la Home de la 001 est déplacée sur `/health` (décision de l'équipe) pour que `/pantry` soit la page d'ouverture au MVP1 (« page principale » de la spec) jusqu'à la page Recettes (005).
- **Écarts avec le design, volontaires (hors MVP1)** : pas de formulaire d'ajout, d'autocomplétion, d'actions Modifier/Supprimer, ni de panneau Profil ; pas de quantités approximatives (« une poignée ») ; pas de header/navigation (les autres pages n'existent pas encore : ils relèvent de 005 / jalons suivants).
- **Conséquence pour la 001** : `HomeComponent` (health check) est conservé et routé sur `/health` (décision de l'équipe) ; seule la route change, ses tests restent.
- **Écart de spec à signaler à la 005** : la 005 place le bouton « Générer des recettes » sous le garde-manger ; le design le place sur la page Recettes (« Basé sur N ingrédients de votre garde-manger »). Le service d'état du garde-manger est donc `providedIn: 'root'` pour que la 005 le lise, quelle que soit la page.
- **Alternatives écartées** : garde-manger embarqué dans Home (s'éloigne du design, modifie la 001) ; Home conservée sur `/` (garde-manger plus « page principale », écart avec la spec).

## 8. Structure du front et état

- **Décision** : `features/pantry/` calqué sur le modèle health (service API HTTP seul + service d'état à signals + composant sans logique), état exposé en lecture seule. Le service d'état est `providedIn: 'root'` (dérogation justifiée à « service de feature fourni par les routes », car lu par la 005). Chargement dans le constructeur comme `HealthStateService`, plus une méthode `retry()`.
- **URL** : constante exportée `PANTRY_URL = 'http://localhost:8080/api/pantry'` sur le modèle de `HEALTH_CHECK_URL` (pas d'`environments/` ni de proxy dans le dépôt aujourd'hui ; les introduire est hors périmètre).
- **Libellés d'unités** (affichage) : `g`, `kg`, `ml`, `l` → « L », `tsp` → « c. à café », `tbsp` → « c. à soupe », `unit` → pas de libellé (seulement le nombre, comme « 6 » dans le design). Pipe `IngredientQuantityPipe` dans `features/pantry/` ; à remonter en `shared/` quand la 005 en aura besoin.

## 9. Style

- **Décision** : variables CSS issues des tokens du design system Emocio du design (vert `#00c49a`/`#0b8a70`, encre `#22262b`, surfaces `#f8f9fb`/`#ffffff`, bordure `#e8ebef`, rayons 14 px / 10 px), une seule feuille globale `styles.css` pour les variables + styles du composant, **une seule media query `max-width: 640px`** (conforme à la note du design « CSS le plus simple possible »).
- **Police** : police par défaut, aucune `font-family` personnalisée (décision de l'équipe, pour gagner du temps) ; Quicksand du design n'est pas chargée.
- **Mise en page** : un `<table>` sémantique (en-têtes Ingrédient / Quantité) sur grand écran ; sous 640 px, les lignes passent en flex (nom à gauche, quantité à droite), comme la carte mobile du design.

## 10. Tests

- **Back** : style existant (`@SpringBootTest(RANDOM_PORT)` + `TestRestTemplate`, JUnit 5, AssertJ). Pour les cas non reproductibles avec le jeu de départ (garde-manger vide, échec de lecture), `@WebMvcTest(PantryController)` avec un `PantryService` simulé (`@MockitoBean`) ; aucun LLM concerné. `@DataJpaTest` pour la contrainte d'unicité et l'idempotence du `data.sql`.
- **Front** : Vitest via `ng test`, `HttpTestingController` pour le service API, faux service d'état injecté dans le composant (modèle `home.component.spec.ts`).
- **Conformité au contrat** : la 002 fournit des tests de conformité (schéma + exemples partagés de `contract/examples/`) : back `ContractExamplesTest`, front `src/app/core/contract/contract-examples.spec.ts`. 003 les laisse en l'état et ne les duplique pas ; ses propres tests ajoutent des assertions explicites sur la forme de la réponse (`ingredients[].name/quantity/unit`, absence d'`id`), sans dépendance de validation JSON supplémentaire.
- **Recettes réalisables (SC-003)** : validé par relecture, tableau dans `data-model.md` §Recettes de validation (pas de test automatisé : ce serait tester le LLM).
