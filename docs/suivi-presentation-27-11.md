# Suivi pour la présentation du vendredi 27/11/2026

_Dernière mise à jour : 23/11/2026_

## Contexte
- Gremlin Kitchen : assistant culinaire qui propose des recettes réalisables avec le garde-manger de l'utilisateur
- Projet d'apprentissage : 3 développeurs + Claude Code, 1 semaine
- Recettes générées uniquement par un LLM (Nova Lite a priori), aucune API de catalogue

## Décisions d'architecture actées
- Application web **Angular + Spring Boot**, exécution 100 % locale (pas de Docker, déploiement ni AWS)
- Appel LLM derrière une **interface** + **stub** pour les tests (changer de modèle sans toucher au reste)
- Base embarquée (H2 proposée, à confirmer)
- Réponses LLM non fiables : validation du JSON structuré + nouvelle tentative
- Allergènes contrôlés **côté back** : recette avec allergène déclaré = rejetée
- **Tranches verticales** : chaque jalon (24h / 48h / 72h) = appli complète et démontrable
- Contrat back/front à figer au début du jalon 24h

## Méthodologie
- **Spec-driven development** avec GitHub spec-kit : constitution → specify → clarify → plan → tasks → checklist/analyze → implement (+ converge)
- 9 skills `speckit-*` disponibles dans `.claude/skills/`
- **Constitution v1.0.0** ratifiée (23/11) : 5 principes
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

## Fonctionnalités (backend / frontend)
- Pas encore de code applicatif : squelette Spring Boot + Angular prévu au jalon 24h
- À venir : MVP1 « ça génère » (24h), MVP2 « ça s'adapte » (48h), MVP3 « ça se remplit » (72h)

## Points ouverts
- Fournisseur/accès Nova Lite, propriétaire de la clé, budget
- Confirmation de H2
- Liste d'ingrédients de départ (piste : `ingrds_500.txt`)
