# Implementation Plan: Garde-manger de départ affiché

**Branch**: `003-starter-pantry` | **Date**: 2026-11-24 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/003-starter-pantry/spec.md`

## Summary

Afficher le contenu du garde-manger de l'utilisateur : un jeu de départ fixe de 40 ingrédients (nom, quantité, unité) chargé dans la base embarquée par un `data.sql` idempotent, lu via `GET /api/pantry` selon le contrat de la feature 002, et présenté sur une page Angular `/pantry` en lecture seule (états chargement / liste / vide / erreur avec « Réessayer »). Approche : back `pantry` (entité JPA, repository, service de lecture, DTOs, contrôleur GET seul) ; front `features/pantry` (service API, service d'état à signals lisible par la 005, composant de rendu, pipe de quantité) ; `/` redirige vers `/pantry`. Détails : [research.md](research.md).

## Technical Context

**Language/Version**: Java 25 (back), TypeScript ~6.0 / Angular 22 zoneless, standalone, `OnPush` (front), Node.js 24 LTS

**Primary Dependencies**: Spring Boot 4.1.3 (`starter-webmvc`, `starter-data-jpa`, H2) et Angular 22 déjà présents. **Aucune dépendance ajoutée.**

**Storage**: H2 embarquée via JPA ; table `pantry_ingredient` ; jeu de départ par `data.sql` idempotent (`MERGE … WHEN NOT MATCHED`). Mode mémoire ou fichier de la base : voir point ouvert 1.

**Testing**: back JUnit 5 + AssertJ (`@SpringBootTest(RANDOM_PORT)` + `TestRestTemplate` comme `HealthControllerTest`, `@WebMvcTest` avec `PantryService` simulé pour les cas vide/erreur, `@DataJpaTest` pour la base) ; front Vitest via `ng test` (`HttpTestingController`, faux service d'état). Aucun LLM concerné.

**Target Platform**: exécution locale uniquement (back `http://localhost:8080`, front `http://localhost:4200`)

**Project Type**: web (backend + frontend)

**Performance Goals**: liste visible en moins de 2 s en local (SC-001) ; 40 lignes, sans pagination (contrat 002)

**Constraints**: lecture seule (aucune route ni contrôle d'écriture) ; forme exposée conforme à la 002 sans `id` ; aucun secret ; une seule media query CSS (`max-width: 640px`) ; liste lisible et défilable sur petit écran

**Scale/Scope**: un garde-manger sans propriétaire, 40 ingrédients ; une page, trois services front, un contrôleur back

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principe | Verdict | Justification |
|---|---|---|
| I. Tranches verticales démontrables | ✅ | Back + base + front livrés ensemble ; démontrable via [quickstart.md](quickstart.md). Contrat figé par la 002 et réutilisé sans le redéfinir. **Prérequis** : 002 fusionnée avant l'implémentation. |
| II. LLM derrière une interface | ✅ N/A | Aucun appel LLM. |
| III. Réponses LLM non fiables / sécurité alimentaire | ✅ N/A | Aucun LLM ni allergène ; le `PantryService` de lecture est prévu pour être injecté par la 004. |
| IV. Tests et spec-driven | ✅ | Chaque FR/SC est mappé à un test ou à une vérification manuelle justifiée ([data-model.md](data-model.md) §Règles de la spec → vérification) ; parcours couvert par composant + intégration back. |
| V. Code propre et conventions | ✅ | Identifiants en anglais, doc en français ; back Clean Code / Effective Java (records immuables, constructeur d'injection, entité non exposée, enum) ; front : feature lazy, composant sans logique, état en signals lecture seule. Une dérogation mineure (service d'état `providedIn: 'root'`) est justifiée en [research.md](research.md) §8. |
| Contraintes techniques | ✅ | Base embarquée, aucun Docker/déploiement, aucun secret, aucune dépendance installée. |

**Post-design** : toujours conforme. Aucune violation, la table Complexity Tracking reste vide.

## Project Structure

### Documentation (this feature)

```text
specs/003-starter-pantry/
├── plan.md              # Ce fichier
├── research.md          # Décisions (Phase 0)
├── data-model.md        # Entités, jeu de départ, traçabilité des règles (Phase 1)
├── quickstart.md        # Validation de bout en bout (Phase 1)
├── contracts/
│   └── pantry-read.md   # Renvoi au contrat 002 + garanties propres à 003 (Phase 1)
├── checklists/
│   └── requirements.md
└── tasks.md             # Phase 2 (/speckit-tasks, non créé ici)
```

### Source Code (repository root)

```text
backend/
├── src/main/java/com/gremlinkitchen/backend/pantry/
│   ├── Unit.java                       # enum G, KG, ML, L, TSP, TBSP, UNIT (JSON en minuscules)
│   ├── PantryIngredient.java           # entité JPA (id interne, name unique, quantity > 0, unit)
│   ├── PantryIngredientRepository.java # Spring Data JPA
│   ├── PantryService.java              # lecture (ordre stable) ; point d'entrée de la 004
│   ├── PantryResponse.java             # record DTO { ingredients }
│   ├── IngredientResponse.java         # record DTO { name, quantity, unit }
│   └── PantryController.java           # GET /api/pantry seul, @CrossOrigin http://localhost:4200
├── src/main/resources/
│   ├── data.sql                        # jeu de départ (40 lignes), insertion idempotente
│   └── application.properties          # à compléter si besoin (voir points ouverts)
└── src/test/java/com/gremlinkitchen/backend/pantry/
    ├── PantryControllerTest.java       # @SpringBootTest : 200, forme, 40 lignes, sans id, lectures identiques, 405
    ├── PantryControllerEmptyAndErrorTest.java # @WebMvcTest : liste vide → 200 []
    └── StarterPantrySeedTest.java      # @DataJpaTest : 35–45, unicité, quantité > 0, catégories, idempotence

frontend/src/
├── app/
│   ├── app.routes.ts                   # + /pantry et /health (loadComponent), '' → redirectTo 'pantry'
│   └── features/pantry/
│       ├── pantry.model.ts             # Unit, PantryIngredient, PantryResponse, PantryStatus
│       ├── pantry-api.service.ts       # HTTP seul ; PANTRY_URL, timeout
│       ├── pantry-state.service.ts     # signals + computed + load/retry ; providedIn 'root'
│       ├── ingredient-quantity.pipe.ts # « 500 g », « 1,5 kg », « 1 L », « 6 »
│       ├── pantry.component.{ts,html,css} # rendu des 4 états, aucune logique métier
│       └── *.spec.ts                   # api, state, pipe, composant (4 états, aucun contrôle d'écriture)
└── styles.css                          # variables CSS (tokens Emocio), police par défaut
```

**Structure Decision**: application web existante (`backend/` + `frontend/`). Back en package par fonctionnalité `…backend.pantry` (comme `…backend.health`) ; front en `features/pantry/` calqué sur `core/health` (API + état + composant simple), avec lazy loading `loadComponent`.

## Étapes d'implémentation proposées (pour /speckit-tasks)

1. **Back — stockage et seed** : entité, enum, repository, `data.sql`, propriétés Spring ; `StarterPantrySeedTest`.
2. **Back — lecture** : service, DTOs, contrôleur ; tests d'intégration et 405.
3. **Front — données et état** : modèle, service API, service d'état (tri, vide, retry), pipe ; tests unitaires.
4. **Front — page** : composant (4 états, table/flex ≤ 640 px), route `/pantry` + redirection, styles ; tests de composant.
5. **Parcours complet** : quickstart (back + front), relecture du jeu de départ.

Chaque étape reste démontrable séparément (curl pour le back, page pour le front) ; elles suivent la discipline test d'abord du projet.

## Points ouverts (à confirmer par l'équipe)

1. **`application.properties` non lu** (lecture interdite aux agents) : vérifier la config H2 (en mémoire ou fichier) et `ddl-auto` ; ajouter `spring.jpa.defer-datasource-initialization=true` (et `spring.sql.init.mode=always` si base fichier).
2. **Fusion de la 002** : faite (PR #7), contrat gelé en 1.0.0 dans `contract/openapi.yaml` ; surveiller `contract/CHANGELOG.md` d'ici l'implémentation.
3. ~~Page Home / health de la 001~~ : tranché, la Home est déplacée sur `/health` ; `/` redirige vers `/pantry`.
4. ~~Écart 005 / design~~ : tranché par l'équipe, pour le MVP1 le bouton « Générer des recettes » est placé **au-dessus** du garde-manger (ni sous la liste comme dans la spec 005, ni sur une page Recettes comme dans le design). À reporter dans la spec 005 lors de son implémentation.
5. ~~Police Quicksand~~ : tranché, police par défaut (gain de temps), aucune ressource externe.
6. **Jeu de départ** : liste de `data-model.md` à relire/ajuster.
7. **Header / navigation** du design : non inclus (autres pages inexistantes).
8. **Sachets** (levure, sucre vanillé) en `unit` faute d'unité dédiée dans le contrat 002.
9. **Jalon 72h** : ne pas rejouer `data.sql` sur une base persistante modifiable (voir [research.md](research.md) §3).

## Complexity Tracking

Aucune violation de la constitution à justifier.
