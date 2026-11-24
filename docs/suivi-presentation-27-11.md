# Suivi pour la présentation du vendredi 27/11/2026

_Dernière mise à jour : 24/11/2026_

## Contexte
- Gremlin Kitchen : assistant culinaire qui propose des recettes réalisables avec le garde-manger de l'utilisateur
- Projet d'apprentissage : 3 développeurs + Claude Code, 1 semaine
- Recettes générées uniquement par un LLM (Nova Lite a priori), aucune API de catalogue

## Décisions d'architecture actées
- Application web **Angular + Spring Boot**, exécution 100 % locale (pas de Docker, déploiement ni AWS)
- Appel LLM derrière une **interface** + **mocks** de cette interface dans les tests (jamais d'appel au vrai LLM) (changer de modèle sans toucher au reste)
- Base embarquée (H2 proposée, à confirmer)
- Réponses LLM non fiables : validation du JSON structuré + nouvelle tentative
- Allergènes contrôlés **côté back** : recette avec allergène déclaré = rejetée
- **Tranches verticales** : chaque jalon (24h / 48h / 72h) = appli complète et démontrable
- Contrat back/front **gelé** (v1.0.0, 24/11) : `contract/openapi.yaml` source de vérité

## Méthodologie
- **Spec-driven development** avec GitHub spec-kit : constitution → specify → clarify → plan → tasks → checklist/analyze → implement (+ converge)
- 9 skills `speckit-*` disponibles dans `.claude/skills/`
- **Constitution v2.0.0** (amendement validé par les 3 développeurs le 24/11) : principes + contraintes techniques
  - tranches verticales, LLM derrière interface (non négociable), LLM non fiable / sécurité alimentaire côté back, tests + SDD, code propre
- Cycle de dev documenté : spécifier → isoler (worktree) → implémenter (TDD) → vérifier → clôturer
- Règle : jamais de commit sans permission explicite de l'utilisateur (sous-agents compris)

## Outillage Claude Code
- **Skills Superpowers vendorisées** (7), partagées sans installer le plugin :
  - `using-git-worktrees`, `subagent-driven-development`, `dispatching-parallel-agents`
  - `test-driven-development`, `systematic-debugging`
  - `verification-before-completion`, `finishing-a-development-branch`
- **Hooks** (`.claude/settings.json` + `.claude/hooks/`) :
  - `format-after-edit.sh` (PostToolUse Write/Edit) : spotless (Java), prettier + ng lint --fix (Angular) ; inactif tant que `pom.xml`/`angular.json` n'existent pas
  - `block-sensitive-commit.sh` (PreToolUse Bash) : bloque un commit contenant `.env`, clés/certificats, identifiants, ou fichiers ignorés ajoutés en force
- **Permissions** : lecture/écriture des `.env*` interdites (sauf `.env.example`)
- **MCP chrome-devtools** (`.mcp.json`) : pilotage/inspection de Chrome ; version fixée 1.13.0, profil isolé, statistiques désactivées

## Conventions
- Code et identifiants en anglais ; documentation et commits en français
- Back : Clean Code + Effective Java (3e éd.)
- Front : features autonomes en lazy loading, composants « dumb », services d'état à signals, structure `core/` / `shared/` / `features/`
- Commits conventionnels (`feat:`, `docs:`, `chore:`)

## Documentation
- `CAHIER_DES_CHARGES.md` : contexte, décisions, périmètre, jalons, risques, points à trancher
- `CLAUDE.md` : guide partagé pour les agents (architecture, conventions, workflow)
- `README.md` : stack, MCP, spec-kit, skills Superpowers, hooks, structure du dépôt

## Contrat d'API (feature 002, mergée)
- `contract/openapi.yaml` + page `contract/index.html` + exemples valides/invalides (`contract/examples/`)
- Endpoints : `GET /api/pantry`, `POST /api/recipes/generate`, 3 erreurs typées
- **Règle de gel** : toute modif passe d'abord par `contract/CHANGELOG.md` (versionnement sémantique)
- **Tests de conformité** des deux côtés : `ContractExamplesTest` (back), `contract-examples.spec.ts` (front)

## Backend (Java 25, Spring Boot 4.1, Maven)
- Squelette technique (feature 001, mergée) : `GET /api/health` + tests
- Garde-manger de départ (feature 003, branche `003-starter-pantry`, PR à merger) :
  - `GET /api/pantry` ; jeu d'une quarantaine d'ingrédients chargé en base embarquée, lecture seule
  - Modèle extensible (modifiable plus tard sans refonte) ; 7 classes de tests (seed, contraintes, lecture seule, erreurs, contrat)

## Frontend (Angular 22, Node 24)
- Squelette (feature 001) : structure `core/` / `shared/` / `features/`, lazy loading, services d'état à signals, test santé API
- Page `/pantry` (feature 003) : service d'API + pipe de formatage quantité/unité, tests Vitest

## Specs rédigées (spec-kit)
- 001 squelette, 002 contrat : spec + plan + tasks, implémentées
- 003 garde-manger : spec → plan → tasks → implémentée (branche dédiée)
- 004 génération de recettes par LLM (spec 006 fusionnée dedans) : spec + checklist, validation allergènes/ingrédients côté back
- 005 écran de génération (bouton, chargement, affichage) : spec + checklist
- À venir : implémentation 004/005 (MVP1 « ça génère »), puis MVP2 « ça s'adapte » (48h), MVP3 « ça se remplit » (72h)

## Points ouverts
- Fournisseur/accès Nova Lite, propriétaire de la clé, budget
- Confirmation de H2 (utilisée de fait dans le garde-manger)
- Liste d'ingrédients de départ (piste : `ingrds_500.txt`)
