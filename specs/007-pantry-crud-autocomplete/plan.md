# Implementation Plan: Garde-manger modifiable avec autocomplétion (jalon 48h)

**Branch**: `007-pantry-crud-autocomplete` (créée depuis `origin/006-mvp2-contract-1-1`) | **Date**: 2026-11-26 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/007-pantry-crud-autocomplete/spec.md`

## Summary

Rendre le garde-manger modifiable : ajout, modification et suppression d'un ingrédient (nom,
quantité, unité) avec autocomplétion du nom pendant la saisie. Le contrat des échanges est celui
figé par la spec 006 et déjà fusionné (`contract/openapi.yaml`, version 1.1.0) : cette feature
ne le redéfinit pas, elle l'implémente côté back et côté front.

Approche technique :

- **Back** : on étend les couches partagées existantes (`controller/`, `service/`, `repository/`,
  `model/`, `dto/`). `PantryService` reçoit les opérations d'écriture, un normaliseur de nom
  (casse, accents, ligature « œ », espaces) porte la règle d'unicité (FR-005), un service de
  suggestions lit une liste curée en français (ressource du classpath), un gestionnaire d'erreurs
  produit les `{code, message}` du contrat (400/404/409). La génération de recettes lit déjà le
  garde-manger à chaque appel via `PantryReader` : FR-008 est satisfait sans modification.
- **Remise à zéro (FR-018)** : `data.sql` reçoit un `DELETE` en tête, avant le `MERGE` existant
  (décision validée par l'utilisatrice, cf. research.md).
- **Front** : la feature `features/pantry/` gagne un formulaire d'ingrédient et un champ
  d'autocomplétion (composants « dumb »), les appels HTTP d'écriture et de suggestions dans
  `pantry-api`, les mutations dans `pantry-state` (signals), la validation par champ et les
  messages d'erreur en français.

## Technical Context

**Language/Version**: Java 25 / Spring Boot 4.1.x (backend) ; Angular 22 / TypeScript, Node.js 24 LTS (frontend)

**Primary Dependencies**: existantes uniquement (Spring Web, Spring Data JPA, H2, Jackson ; Angular
forms/HttpClient/signals, RxJS). Aucune dépendance nouvelle : la validation côté back est écrite à
la main (pas de `spring-boot-starter-validation`, qui n'est pas installé et demanderait un accord).

**Storage**: H2 fichier (`jdbc:h2:file:./data/gremlin-kitchen`), table `pantry_ingredient` ;
liste de suggestions = ressource statique du classpath (pas de table).

**Testing**: JUnit 5 + MockMvc / `@DataJpaTest` / `@SpringBootTest` (back, `./mvnw test`) ; Vitest
via `ng test --watch=false` (front). Aucun appel à un LLM réel (le générateur reste mocké).

**Target Platform**: exécution locale uniquement (back `localhost:8080`, front `localhost:4200`)

**Project Type**: web-service + application web (backend + frontend)

**Performance Goals**: suggestions affichées en moins d'une seconde après le 2ᵉ caractère (SC-004) ;
liste de 150 à 500 noms filtrée en mémoire, donc négligeable.

**Constraints**: contrat 1.1.0 inchangé (toute évolution passe d'abord par `contract/CHANGELOG.md`) ;
architecture MVC par couche sans package par feature ; composants front « dumb » ; accessibilité
clavier et lecteur d'écran (FR-011, FR-016) ; identifiants en anglais, messages en français.

**Scale/Scope**: un seul garde-manger sans propriétaire, ~40 ingrédients de départ ; 4 user stories ;
3 endpoints d'écriture + 1 de suggestions.

**Dépendances d'ordre** (état constaté après rebase sur `origin/main`, PR #13 et #14 fusionnées) :

- La **spec 006 est livrée** : `contract/openapi.yaml` est en 1.1.0 (CRUD du garde-manger, `id`,
  suggestions, codes `INVALID_REQUEST` / `INGREDIENT_NOT_FOUND` / `INGREDIENT_ALREADY_EXISTS`),
  `contract/CHANGELOG.md` contient l'entrée 1.1.0 et les exemples sont dans `contract/examples/`.
  Cette feature n'a donc aucune modification de contrat à faire ; si un écart apparaît, il passe
  d'abord par `contract/CHANGELOG.md`.
- La **spec 010 est livrée** et cette feature réutilise : `API_BASE_URL` (`core/config/`),
  `createApiCall` / `toApiError` / `messageFor` (`core/api/`), `LoadingIndicatorComponent` et
  `ErrorMessageComponent` (`shared/`), la coque `ShellComponent` et la route lazy `/pantry`.
  `PANTRY_URL` n'existe plus : les URLs se construisent avec `${API_BASE_URL}${PATH}`.
- Les specs 008 et 009 touchent aussi `INVALID_REQUEST` côté front (génération, profil) : le
  changement de `core/api/` ci-dessous est commun ; la première feature livrée l'ajoute.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

- **I. Tranches verticales** — La feature livre back + front + tests d'un parcours complet
  (ajout, modification, suppression, autocomplétion), démontrable en local (SC-006) → **PASS**.
- **II. LLM derrière une interface** — Non concernée ; la génération n'est pas modifiée → **PASS (non concerné)**.
- **III. Réponses LLM non fiables / allergènes** — Non concernée (spec 009) → **PASS (non concerné)**.
- **IV. Tests et SDD** — Chaque règle (FR-004, FR-005, FR-006, FR-018, états d'interface) a un test
  planifié (voir quickstart.md et data-model.md) ; les tests existants contredits par la feature sont
  adaptés explicitement → **PASS**.
- **V. Code propre et conventions** — Couches partagées uniquement, identifiants en anglais,
  composants « dumb », état en signals avec mutations via le service → **PASS**.
- **Contraintes techniques / Workflow** — Aucun secret, aucune dépendance nouvelle, aucune
  exécution hors local ; pas de commit sans permission → **PASS**.

Post-conception (Phase 1) : aucune violation introduite → **PASS**.

## Project Structure

### Documentation (this feature)

```text
specs/007-pantry-crud-autocomplete/
├── plan.md              # This file
├── research.md          # Phase 0
├── data-model.md        # Phase 1
├── quickstart.md        # Phase 1
├── contracts/
│   └── pantry-crud-behavior.md   # Phase 1 : comportement serveur des échanges figés par la 006
├── checklists/          # existant
└── tasks.md             # Phase 2 (/speckit-tasks, non créé ici)
```

### Source Code (repository root)

```text
backend/src/main/java/com/gremlinkitchen/backend/
├── controller/
│   ├── PantryController.java              # MODIFIÉ : POST/PUT/DELETE /api/pantry/ingredients[/{id}]
│   ├── IngredientSuggestionController.java# NOUVEAU : GET /api/pantry/ingredients/suggestions
│   └── PantryExceptionHandler.java        # NOUVEAU : @RestControllerAdvice → {code, message} 400/404/409
├── service/
│   ├── PantryService.java                 # MODIFIÉ : create / update / delete, unicité, validation
│   ├── IngredientNameNormalizer.java      # NOUVEAU (package-private) : clé de comparaison des noms
│   ├── IngredientSuggestionService.java   # NOUVEAU : filtre la liste curée
│   └── (exceptions métier : InvalidIngredientException, IngredientNotFoundException,
│        DuplicateIngredientException)
├── repository/PantryIngredientRepository.java  # inchangé ou méthode de lecture triée si besoin
├── model/PantryIngredient.java            # MODIFIÉ : getId(), update(name, quantity, unit)
└── dto/
    ├── IngredientResponse.java            # MODIFIÉ : + id
    ├── IngredientRequest.java             # NOUVEAU : corps de POST et PUT (schémas identiques au contrat)
    └── IngredientSuggestionsResponse.java # NOUVEAU : { suggestions: string[] }

backend/src/main/resources/
├── data.sql                               # MODIFIÉ : DELETE en tête (FR-018)
└── ingredient-suggestions.txt             # NOUVEAU : liste curée maison, ~150–500 noms

backend/src/test/java/com/gremlinkitchen/backend/
├── controller/  PantryReadOnlyTest (adapté), nouveaux tests CRUD + suggestions + erreurs
├── service/     IngredientNameNormalizerTest, PantryServiceWriteTest, IngredientSuggestionServiceTest
└── repository/  StarterPantrySeedTest (adapté : reset), PantryReadsFromStorageTest (adapté : id)

frontend/src/app/
├── core/contract/recipe.models.ts         # MODIFIÉ : ApiErrorCode + 3 codes
├── core/api/api-error.ts                  # MODIFIÉ : reconnaît les 3 codes et les statuts 400/404/409
├── core/api/api-error-messages.ts         # MODIFIÉ : message commun pour chaque nouveau code
└── features/pantry/
    ├── models/pantry/pantry.model.ts      # MODIFIÉ : id, requêtes, suggestions
    ├── services/
    │   ├── pantry-api/                    # MODIFIÉ : create / update / delete / suggest (API_BASE_URL)
    │   ├── pantry-state/                  # MODIFIÉ : mutations, état d'enregistrement, erreurs
    │   ├── pantry-error-messages/         # NOUVEAU : surcharges `messageFor` propres au garde-manger
    │   ├── ingredient-form-validation/    # NOUVEAU : validation par champ (fonction pure)
    │   └── ingredient-suggestions/        # NOUVEAU : appel + antirebond + état des suggestions
    ├── components/
    │   ├── ingredient-form/               # NOUVEAU (dumb) : nom, quantité, unité, validation
    │   ├── ingredient-name-autocomplete/  # NOUVEAU (dumb) : combobox ARIA, clavier
    │   └── ingredient-row/                # NOUVEAU (dumb) : ligne + modifier / supprimer / confirmer
    └── pages/pantry/                      # MODIFIÉ : relie composants et services, suivi par id
                                           # (la page garde LoadingIndicator / ErrorMessage de la 010)
```

**Structure Decision** : on étend les cinq packages back partagés et la feature front existante
`features/pantry/` (`pages/`, `components/`, `services/`). Rien n'est ajouté hors de ces
emplacements ; `shared/` n'est pas utilisé tant qu'un second consommateur de l'autocomplétion
n'existe pas (réutilisation future par la spec 008 possible : à reconsidérer à ce moment-là).

## Tests existants à adapter (volontairement contredits par la feature)

| Test | Raison | Adaptation |
|------|--------|------------|
| `controller/PantryReadOnlyTest` | intention « lecture seule » obsolète | renommer ; conserver les 405 sur `/api/pantry` exact, retirer l'idée de lecture seule |
| `repository/StarterPantrySeedTest` | FR-018 | ajouter « modifications puis ré-exécution du script = jeu de départ exact » |
| `repository/PantryReadsFromStorageTest` | `id` ajouté au JSON | adapter l'assertion de chaîne exacte |
| `pantry.component.readonly.spec.ts` | contredit FR-001..003 (toujours présent après la 010) | supprimer, remplacé par des specs d'interaction |
| `pantry.component.spec.ts`, specs api/state | nouveaux comportements | étendre |
| `core/api/api-error.spec.ts` | nouveaux codes et statuts 400/404/409 | étendre |

Non modifié : `RecipesPantryService` relit `GET /api/pantry` à l'ouverture de la page Recettes ; le
garde-manger modifié est donc pris en compte sans changement (FR-008, côté front comme côté back).

## Complexity Tracking

Aucune violation de la constitution : section non applicable.
