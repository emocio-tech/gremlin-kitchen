# Suivi pour la présentation du vendredi 27/11/2026

_Dernière mise à jour : 25/11/2026_

## Contexte
- Gremlin Kitchen : assistant culinaire qui propose des recettes réalisables avec le garde-manger de l'utilisateur
- Projet d'apprentissage : 3 développeurs + Claude Code, 1 semaine
- Recettes générées uniquement par un LLM (via un proxy interne ; modèle par défaut `nova-2-lite` depuis le benchmark du 25/11), aucune API de catalogue

## Décisions d'architecture actées
- Application web **Angular + Spring Boot**, exécution 100 % locale (pas de Docker, déploiement ni AWS)
- Appel LLM derrière une **interface** + **mocks** de cette interface dans les tests (jamais d'appel au vrai LLM) (changer de modèle sans toucher au reste)
- Base embarquée H2 (utilisée de fait)
- Réponses LLM non fiables : validation du JSON structuré + nouvelle tentative
- Allergènes contrôlés **côté back** : recette avec allergène déclaré = rejetée
- **Tranches verticales** : chaque jalon (24h / 48h / 72h) = appli complète et démontrable
- Contrat back/front **gelé** (v1.0.0, 24/11) : `contract/openapi.yaml` source de vérité

## Méthodologie
- **Spec-driven development** avec GitHub spec-kit : constitution → specify → clarify → plan → tasks → checklist/analyze → implement (+ converge)
- 10 skills `speckit-*` disponibles dans `.claude/skills/`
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
- Garde-manger de départ (feature 003, mergée) : `GET /api/pantry`, ~40 ingrédients chargés en base H2, lecture seule, 7 classes de tests
- **Génération de recettes par LLM (feature 004, mergée)** : `POST /api/recipes/generate`
  - LLM derrière l'interface `RecipeGenerator` ; implémentation via proxy interne (Spring AI OpenAI) ; mocks dans les tests
  - Validation du JSON structuré, unités normalisées, éléments null rejetés, **nouvelle tentative** si réponse inutilisable
  - Contrôle de cohérence avec le garde-manger (ingrédients hors stock rejetés)
  - Limite de générations par période, validation des propriétés de config, clé fournie par `.env` (jamais versionnée)
  - Erreurs typées conformes au contrat
- **Refactor MVC par couche** : `controller/` `service/` `repository/` `model/` `dto/` (règle impérative dans CLAUDE.md)
- Collection **Bruno** (`bruno/`) pour tester l'API à la main
- **Benchmark LLM (feature 011, mergée)** : 5 modèles, ~120 appels, scénarios pièges allergènes
  - Défaut = `nova-2-lite` ; `nova-lite` et `nova-micro` éliminés
  - Constat clé : sans contrainte dans le prompt, 26 runs / 27 contiennent l'allergène ; aucun modèle ne détecte les allergènes cachés (sauce soja = gluten) → contrôle côté back indispensable

## Frontend (Angular 22, Node 24)
- Squelette (feature 001) : `core/` / `shared/` / `features/`, lazy loading, services d'état à signals, test santé API
- Page `/pantry` (feature 003) : service d'API, pipe quantité/unité, tests Vitest
- Refactor : features découpées en `pages` / `services` / `pipes` / `models`
- **Écran de génération (feature 005, mergée)** : bouton, chargement, affichage des recettes, gestion des erreurs, composants « dumb » + service d'état

## Specs rédigées (spec-kit)
- 001 → 005 : spec + plan + tasks, **implémentées et mergées** → **MVP1 « ça génère » (24h) livré**
- Jalon 48h « ça s'adapte » : specs rédigées (PR #11), avec checklists
  - 010 socle front (coque, navigation, config d'URL d'API, erreurs partagées), à livrer en premier
  - 006 gel du contrat 1.1.0 (plan + tâches faits)
  - 007 garde-manger modifiable + autocomplétion ; 008 envie en texte libre ; 009 profil et allergènes (rejet côté back)
- À venir : implémentation 010 → 006 → 007/008/009, puis MVP3 « ça se remplit » (72h)

## Workflow d'équipe
- Branches par feature + PR mergées (12 PR à ce jour), worktrees pour paralléliser (ex. `worktree-004-...`)
- Cahier des charges aligné au fil des specs (jalons 48h/72h)

## Points ouverts
- Coût réel des modèles du proxy (nova-2-lite jugé plus cher que nova-lite), budget partagé
- Dictionnaire d'allergènes cachés (à bâtir pour la 009)
- Liste d'ingrédients de départ (piste : `ingrds_500.txt`)
