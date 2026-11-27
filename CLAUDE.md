# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## État du dépôt

Le squelette technique (backend Spring Boot + frontend Angular) est en place : voir `specs/001-technical-skeleton/`. Détails et procédure complète dans `quickstart.md` de cette feature ; résumé des commandes ci-dessous.

### Backend (`backend/`, Java 25, Spring Boot 4.1.x, Maven avec wrapper)

- Build : `./mvnw clean package` (depuis `backend/`)
- Lancement : `./mvnw spring-boot:run` → `http://localhost:8080` (vérification : `curl http://localhost:8080/api/health`)
- Tests (suite complète) : `./mvnw test`
- Test seul : `./mvnw test -Dtest=NomDeLaClasse#nomDuTest` (ex. `./mvnw test -Dtest=HealthControllerTest#returnsUpWhenServerIsHealthy`)

### Frontend (`frontend/`, Angular 22, Node.js 24 LTS)

- Installation : `npm install` (une fois, depuis `frontend/`)
- Build : `ng build`
- Lancement : `ng serve` → `http://localhost:4200`
- Tests (suite complète) : `ng test --watch=false`
- Test seul : `ng test --watch=false --include=chemin/vers/le.spec.ts` (ex. `ng test --watch=false --include=src/app/features/home/pages/home/home.component.spec.ts`). **Attention** : `npx vitest run <chemin>` ne fonctionne pas directement avec le builder `@angular/build:unit-test` d'Angular 22 (erreur `describe is not defined`, car Vitest doit être invoqué via le builder CLI qui injecte sa config et les globals de test) — toujours passer par `ng test --include=...`.

### Serveur MCP (`mcp-server/`, spec 013)

Module Maven **séparé** de `backend/` (serveur MCP stdio exposant garde-manger et allergènes à un agent, en appelant l'API du back). Aucune classe ne doit être ajoutée dans `backend/` pour lui. Le journal va dans un fichier (`mcp-server.log`), jamais sur stdout.

- Build : `./mvnw clean package` (depuis `mcp-server/`) → `target/mcp-server-0.0.1-SNAPSHOT.jar`
- Tests : `./mvnw test` (depuis `mcp-server/`)
- Déclaration dans un agent : voir `mcp-server/README.md`

Aucune commande de lint n'est encore outillée (pas de `ng lint`/ESLint ni Checkstyle configurés à ce stade).

## Projet

Gremlin Kitchen : assistant culinaire qui propose des recettes réalisables avec le contenu du garde-manger de l'utilisateur (goûts, restrictions, nombre de couverts). Projet d'apprentissage à 3 développeurs avec Claude Code, sur une semaine. Le README et le cahier des charges sont en français : code et identifiants en anglais, documentation et messages de commit en français.

Décisions actées (détail dans `CAHIER_DES_CHARGES.md`) :
- Application web, **Angular + Spring Boot**, exécution **en local uniquement** (pas de Docker, déploiement ni AWS).
- Recettes **générées uniquement par un LLM** (Nova Lite a priori, non définitif). Aucune API de catalogue de recettes.
- L'appel au LLM doit passer par **une interface** pour changer de modèle sans toucher au reste, avec des **mocks de cette interface dans les tests** (jamais d'appel au vrai LLM, pas de stub).
- Base de données embarquée (H2 proposée, à confirmer).
- Découpage en **tranches verticales** : chaque jalon (24h, 48h, 72h) est une appli complète et démontrable.

Contraintes d'architecture à garder en tête :
- Les réponses du LLM sont non fiables : prévoir validation du JSON structuré et nouvelle tentative.
- Le contrôle des allergènes se fait **côté back**, sans se fier au seul LLM (une recette contenant un allergène déclaré est rejetée).
- Contrôle des allergènes (spec 009) : le profil (`/api/profile`, table `profile_allergen`) est **persistant** entre redémarrages, contrairement au garde-manger rechargé par `data.sql` (ne jamais ajouter `profile_allergen` à son `DELETE`). La correspondance ingrédient/allergène est pilotée par `backend/src/main/resources/allergen-table.txt` (synonymes + exclusions, mots entiers) : tout ajout ou retrait d'une ligne est un contenu de sécurité alimentaire, il doit avoir son test dans `AllergenMatcherTest` et être relu par un autre développeur. Profil illisible = génération refusée (503, fail-closed).
- Le contrat back/front vit dans `contract/` (source de vérité : `contract/openapi.yaml`, exemples dans `contract/examples/`) et doit être figé au début du jalon 24h. Règle de gel : toute modification passe d'abord par une entrée de `contract/CHANGELOG.md`, avant de toucher au code. Test de conformité : back `./mvnw test -Dtest=ContractExamplesTest` (depuis `backend/`), front `ng test --watch=false --include=src/app/core/contract/contract-examples.spec.ts` (depuis `frontend/`).

## Conventions de code

- Tous les noms (variables, méthodes, classes, tests) sont en **anglais**.
- Back (Java / Spring Boot) : respecter les principes du **Clean Code** (noms explicites, fonctions courtes, une seule responsabilité) et les bonnes pratiques d'**Effective Java** (3e édition, Joshua Bloch).
- Back, architecture **MVC par couche** : sous `com.gremlinkitchen.backend`, un package par couche, partagé par toutes les fonctionnalités. Les tests miroitent ce découpage.
  - `controller/` : contrôleurs REST (package-private, seul Spring les appelle).
  - `service/` : logique métier (`public`, injectée par les contrôleurs et les autres services).
  - `repository/` : accès aux données (Spring Data).
  - `model/` : entités JPA et types du domaine (enums…).
  - `dto/` : objets exposés par l'API (contrat `contract/openapi.yaml`).
  - Ne rendre `public` que ce qui traverse une frontière de package (Effective Java, item 15).

  **Règle impérative, à ne jamais contourner** : chaque nouvelle fonctionnalité rejoint les couches
  partagées existantes (`controller/`, `service/`, `repository/`, `model/`, `dto/`). Il est
  **interdit** de créer un package dédié à une fonctionnalité qui duplique ces couches (par exemple
  `nomdelafeature/`, `nomdelafeature/model`, `nomdelafeature/service`…) : c'est une violation de
  l'architecture MVC par couche de ce projet, même si cela isole mieux une fonctionnalité en
  apparence. Avant d'ouvrir une pull request ou de considérer une tâche terminée, vérifier qu'aucune
  classe n'a été ajoutée en dehors de ces cinq packages (hors classe de démarrage Spring Boot et
  utilitaires de test transverses comme `contract/`).

### Front (Angular)

Inspiré de l'article « Best Practices for Architecting Large-Scale Angular Applications » (wslisam, Medium), adapté : l'état est géré par des services à base de **signals Angular**.

- **Architecture modulaire** : découper l'app en *features* autonomes, chacune responsable d'un domaine (ex. pantry, recipes, preferences). Les features restent faiblement couplées et testables isolément.
- **Dossiers** (`src/app/`) :
  - `core/` : services singletons, configuration globale, logique transverse. Chargé une seule fois, jamais importé ailleurs.
  - `shared/` : composants, pipes et directives réutilisables par plusieurs features (sans logique métier).
  - `features/<feature>/` : code propre à la feature, découpé en trois sous-dossiers, chacun contenant **un dossier par élément** (ex. `components/recipe-card/recipe-card.component.ts`) :
    - `pages/` : composants routables (point d'entrée des routes) ; ils injectent les services d'état et relient les composants.
    - `components/` : composants « dumb » (entrées/sorties uniquement, aucun service injecté).
    - `services/` : services de la feature (appels HTTP, état à signals, logique).
    - Un sous-dossier n'est créé que s'il est utile (une feature sans page routable n'a pas de `pages/`).
  - `assets/` et `environments/` (configuration par environnement).
- **Lazy loading** : chaque feature est chargée à la demande via `loadChildren` / `loadComponent` (jamais d'import eager d'une feature dans les routes racine).
- **Architecture orientée services** : les composants ne font que le rendu et les interactions utilisateur (composants « dumb »). La logique métier et les appels HTTP vivent dans des services.
  - Service global : `providedIn: 'root'` (dans `core/`).
  - Service propre à une feature : fourni au niveau de la feature (routes) pour rester encapsulé.
- **Gestion d'état par services à signals** :
  - Un service d'état par feature, source de vérité unique de son état.
  - État privé en `signal()`, exposé en lecture seule (`asReadonly()`) ; valeurs dérivées avec `computed()` ; effets de bord avec `effect()` uniquement si nécessaire.
  - Mutations uniquement via des méthodes du service (`set` / `update`), jamais depuis les composants.
  - Pour des états simples et locaux, `@Input()` / `@Output()` suffisent (pas de service d'état inutile).
- **Performance** : tree shaking et compilation AOT (par défaut au build), lazy loading, et stratégie de préchargement (`PreloadAllModules`) à envisager après le chargement initial.
- **Tests** : tests unitaires des composants, services et pipes ; tests d'intégration/e2e des parcours utilisateur ;

**Règle impérative, à ne jamais contourner** : respecter strictement le découpage
`core/` / `shared/` / `features/<feature>/` décrit ci-dessus pour toute nouvelle fonctionnalité.
Ne pas mélanger logique métier et rendu dans un composant (les composants restent « dumb », la
logique vit dans les services), ne pas créer de service d'état en dehors de la feature qu'il sert
sans raison documentée, et ne pas importer une feature directement dans une autre pour contourner
le lazy loading. Avant d'ouvrir une pull request ou de considérer une tâche terminée, vérifier que
l'arborescence créée respecte cette organisation.

## Gestion de versions

- Les agents ne doivent **jamais commiter sans la permission explicite de leur utilisateur** (cela vaut aussi pour les sous-agents).

## Workflow spec-driven (spec-kit)

Le développement suit GitHub spec-kit, via les skills de `.claude/skills/speckit-*` : `constitution` → `specify` → `clarify` (optionnel) → `plan` → `tasks` → `checklist`/`analyze` (optionnels) → `implement`, plus `converge` pour ajouter les tâches restantes après évaluation du code.

- Configuration : `.specify/init-options.json` (intégration `claude`, scripts PowerShell, numérotation de features séquentielle).
- Templates dans `.specify/templates/`, scripts dans `.specify/scripts/powershell/`.
- `.specify/memory/constitution.md` est encore le **template vide** (placeholders non remplis) : lancer `/speckit-constitution` avant de s'appuyer dessus.

