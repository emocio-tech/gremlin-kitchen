# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## État du dépôt

Pour l'instant, le dépôt ne contient **aucun code applicatif** : ni projet Spring Boot, ni projet Angular, ni commandes de build/test. Il ne contient que le cahier des charges (`CAHIER_DES_CHARGES.md`), le README et l'outillage spec-kit. Le squelette technique (backend + frontend) est prévu au jalon 24h. Quand il existera, ajouter ici les commandes de build, de lint et de test (dont l'exécution d'un test seul).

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
- Le contrat back/front doit être figé au début du jalon 24h.

## Conventions de code

- Tous les noms (variables, méthodes, classes, tests) sont en **anglais**.
- Back (Java / Spring Boot) : respecter les principes du **Clean Code** (noms explicites, fonctions courtes, une seule responsabilité) et les bonnes pratiques d'**Effective Java** (3e édition, Joshua Bloch).

### Front (Angular)

Inspiré de l'article « Best Practices for Architecting Large-Scale Angular Applications » (wslisam, Medium), adapté : l'état est géré par des services à base de **signals Angular**.

- **Architecture modulaire** : découper l'app en *features* autonomes, chacune responsable d'un domaine (ex. pantry, recipes, preferences). Les features restent faiblement couplées et testables isolément.
- **Dossiers** (`src/app/`) :
  - `core/` : services singletons, configuration globale, logique transverse. Chargé une seule fois, jamais importé ailleurs.
  - `shared/` : composants, pipes et directives réutilisables par plusieurs features (sans logique métier).
  - `features/<feature>/` : composants, services et routes propres à la feature.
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

## Gestion de versions

- Les agents ne doivent **jamais commiter sans la permission explicite de leur utilisateur** (cela vaut aussi pour les sous-agents).

## Workflow spec-driven (spec-kit)

Le développement suit GitHub spec-kit, via les skills de `.claude/skills/speckit-*` : `constitution` → `specify` → `clarify` (optionnel) → `plan` → `tasks` → `checklist`/`analyze` (optionnels) → `implement`, plus `converge` pour ajouter les tâches restantes après évaluation du code.

- Configuration : `.specify/init-options.json` (intégration `claude`, scripts PowerShell, numérotation de features séquentielle).
- Templates dans `.specify/templates/`, scripts dans `.specify/scripts/powershell/`.
- `.specify/memory/constitution.md` est encore le **template vide** (placeholders non remplis) : lancer `/speckit-constitution` avant de s'appuyer dessus.

