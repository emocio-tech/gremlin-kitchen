# Suivi pour la présentation du vendredi 27/11/2026

_Dernière mise à jour : 27/11/2026 (jour de la présentation)_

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
- Contrat back/front **gelé** (v1.0.0 le 24/11, puis **v1.1.0** le 25/11 pour le jalon 48h) : `contract/openapi.yaml` source de vérité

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

## Contrat d'API (features 002 + 006, mergées)
- `contract/openapi.yaml` + page `contract/index.html` + exemples valides/invalides (`contract/examples/`)
- v1.0.0 : `GET /api/pantry`, `POST /api/recipes/generate`, 3 erreurs typées
- **v1.1.0 (gel du 25/11, jalon 48h)** : CRUD du garde-manger, autocomplétion d'ingrédients, envie en texte libre, profil/allergènes, avis de génération (ajouts compatibles)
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
- **Garde-manger modifiable (feature 007, mergée)** : ajout / modification / suppression d'ingrédients + suggestions d'autocomplétion ; gestion des doublons concurrents et des quantités ; revue de code corrigée
- **Envie en texte libre (feature 008, mergée)** : champ facultatif pris en compte dans le prompt, adapté au contrat et aux DTO
- **Refactor MVC par couche** : `controller/` `service/` `repository/` `model/` `dto/` (règle impérative dans CLAUDE.md)
- Collection **Bruno** (`bruno/`) pour tester l'API à la main
- **Benchmark LLM (feature 011, mergée)** : 5 modèles, ~120 appels, scénarios pièges allergènes
  - Défaut = `nova-2-lite` ; `nova-lite` et `nova-micro` éliminés
  - Constat clé : sans contrainte dans le prompt, 26 runs / 27 contiennent l'allergène ; aucun modèle ne détecte les allergènes cachés (sauce soja = gluten) → contrôle côté back indispensable

## Frontend (Angular 22, Node 24)
- Squelette (feature 001) : `core/` / `shared/` / `features/`, lazy loading, services d'état à signals, test santé API
- Page `/pantry` (feature 003) : service d'API, pipe quantité/unité, tests Vitest
- Refactor : features découpées en `pages` / `services` / `pipes` / `models`
- **Socle front (feature 010, mergée)** : coque d'app, navigation Garde-manger / Profil / Recettes en lazy loading, URL d'API par environnement, gestion partagée des erreurs
- **Garde-manger éditable (007)** : ajout / modification / suppression avec autocomplétion, boutons désactivés pendant une sauvegarde, aligné sur la maquette
- **Envie du moment (008)** : saisie libre avant génération, bouton « Générer sans envie »
- **Écran de génération (feature 005, mergée)** : bouton, chargement, affichage des recettes, gestion des erreurs, composants « dumb » + service d'état

## Avancement par jalon (spec-kit)
- **MVP1 « ça génère » (24h) livré** : features 001 → 005 mergées
- **Jalon 48h « ça s'adapte »** : 010 (socle front), 006 (contrat 1.1.0), 007 (garde-manger CRUD + autocomplétion), 008 (envie libre) **mergées**
- **009 profil et allergènes (mergée, PR #19)** : profil mémorisé `GET/PUT /api/profile` (persistant entre redémarrages), rejet des recettes à allergène côté back (table `allergen-table.txt` + `AllergenMatcher`, fail-closed 503), avis de génération, écran Profil
- **015 avis d'ingrédient manquant (mergée, PR #20)** : si l'envie cite un ingrédient absent du garde-manger, un avis est affiché au lieu d'une génération impossible ; affichage des avis côté front
- **012 concordance ingrédients/étapes** : spec mergée (contrôle structurel déterministe côté back, contrat inchangé)
- **013 serveur MCP garde-manger/allergènes (mergée, PR #18 et #21)** : module Maven séparé `mcp-server/` (stdio), expose garde-manger et allergènes à un agent via l'API du back ; journal en fichier
- **014 garde-fous LLM (PR #22 ouverte)** : relance avec retour correctif en cas d'allergène (ingrédients interdits transmis au prompt), plafond d'essais partagé, journalisation, sauce soja reconnue comme allergène caché du gluten
- **016 correcteur de recettes rejetées (PR #23 ouverte)** : second LLM plus performant (« correcteur », interface `RecipeCorrector`) qui corrige les recettes invalides avec la raison du rejet ; une seule passe, revalidation complète, contrat inchangé ; dossier `docs/sdd/` (analyse + décisions)
- À venir : MVP3 « ça se remplit » (72h)

## Workflow d'équipe
- Branches par feature + PR mergées (20 PR mergées + 3 ouvertes à ce jour), worktrees pour paralléliser (ex. `worktree-004-...`)
- Cahier des charges aligné au fil des specs (jalons 48h/72h)

## Points ouverts
- Coût réel des modèles du proxy (nova-2-lite jugé plus cher que nova-lite), budget partagé
- Dictionnaire d'allergènes cachés : amorcé (sauce soja, spec 014), à compléter ; toute ligne de `allergen-table.txt` = contenu sécurité alimentaire, relu par un autre développeur
- Réconciliation 014 (relance au même modèle) / 016 (correcteur) à trancher
- PR 014 et 016 à relire et merger avant/après la démo
- Liste d'ingrédients de départ (piste : `ingrds_500.txt`)
