# Gremlin Kitchen

Projet Java Spring Boot (backend) + Angular (frontend).

## Stack

- **Backend** : Java 25 / Spring Boot 4.1.x (Maven avec wrapper), base H2 embarquée
- **Frontend** : Angular 22 (standalone, signals), Node.js 24 LTS

## Lancer le projet en local

Prérequis : Java 25, Node.js 24 LTS. Aucun conteneur, service cloud ni base de données externe
n'est nécessaire (le wrapper Maven `./mvnw` et `npm install` suffisent).

1. **Backend** (`cd backend && ./mvnw spring-boot:run`) : démarre sur `http://localhost:8080` ;
   vérifier avec `curl http://localhost:8080/api/health` → `{"status":"UP"}`.
2. **Frontend** (`cd frontend && npm install && ng serve`) : ouvrir `http://localhost:4200` : la
   page d'accueil affiche le garde-manger (`/pantry`). La page d'état du serveur est sur
   `http://localhost:4200/health`.

Lancer les deux en parallèle (deux terminaux) : le frontend appelle le backend sur le port 8080.

### Build

| Partie | Commande (depuis le dossier indiqué) |
| --- | --- |
| Backend (`backend/`) | `./mvnw clean package` |
| Frontend (`frontend/`) | `ng build` |

### Tests

| Partie | Suite complète | Test seul |
| --- | --- | --- |
| Backend (`backend/`) | `./mvnw test` | `./mvnw test -Dtest=NomDeLaClasse#nomDuTest` (ex. `-Dtest=HealthControllerTest#returnsUpWhenServerIsHealthy`) |
| Frontend (`frontend/`) | `ng test --watch=false` | `ng test --watch=false --include=src/app/features/home/pages/home/home.component.spec.ts` |

Pour le frontend, toujours passer par `ng test --include=...` : `npx vitest run <chemin>` ne
fonctionne pas avec le builder Angular 22.

Procédure complète (build, tests, test seul, vérification hors-ligne) dans
`specs/001-technical-skeleton/quickstart.md`. Commandes de référence dans `CLAUDE.md`
("État du dépôt").

## Serveur MCP Gremlin Kitchen

Le module `mcp-server/` expose le garde-manger et les allergènes à un agent (Claude Code, Claude Desktop) via le protocole MCP. Build, déclaration dans un agent, outils et dépannage : voir [`mcp-server/README.md`](mcp-server/README.md).

## Outillage Claude Code : MCP Chrome DevTools

Le serveur MCP [chrome-devtools-mcp](https://github.com/ChromeDevTools/chrome-devtools-mcp) permet à Claude Code de piloter et d'inspecter un navigateur Chrome (console, réseau, captures d'écran, performance). Il est configuré dans `.mcp.json`, à la racine du dépôt.

### Prérequis

- [Node.js](https://nodejs.org/) `^20.19.0`, `^22.12.0` ou `>=23`
- [Chrome](https://www.google.com/chrome/) en version stable (ou plus récente)

### Activation

1. Lancer Claude Code à la racine du dépôt.
2. Approuver le serveur `chrome-devtools` quand Claude Code le propose au premier lancement.
3. Vérifier qu'il est connecté avec la commande `/mcp`.

### Configuration retenue

- Version fixée (`chrome-devtools-mcp@1.13.0`) pour que toute l'équipe ait le même comportement. Pour la mettre à jour, modifier `.mcp.json`.
- `--isolated=true` : Chrome utilise un profil temporaire, supprimé à la fermeture. Vos cookies et sessions personnels ne sont pas utilisés.
- `--no-usage-statistics` : désactive l'envoi de statistiques d'usage à Google.

## Développement piloté par les spécifications (Spec-Driven Development)

Ce projet utilise [GitHub spec-kit](https://github.com/github/spec-kit) pour un workflow de développement piloté par les spécifications, intégré à Claude Code via des skills dédiées :

| Skill | Rôle |
| --- | --- |
| `/speckit-constitution` | Établir les principes du projet |
| `/speckit-specify` | Créer la spécification de base d'une fonctionnalité |
| `/speckit-clarify` *(optionnel)* | Lever les ambiguïtés avant la planification |
| `/speckit-plan` | Créer le plan d'implémentation |
| `/speckit-tasks` | Générer les tâches actionnables |
| `/speckit-checklist` *(optionnel)* | Générer des checklists qualité |
| `/speckit-analyze` *(optionnel)* | Vérifier la cohérence entre les artefacts |
| `/speckit-implement` | Exécuter l'implémentation |
| `/speckit-converge` | Évaluer le code existant et ajouter les tâches restantes |

Les artefacts générés (constitution, specs, plans, tâches) sont stockés dans `.specify/`.

## Skills Superpowers vendorisées

En complément de spec-kit, 7 skills du plugin [Superpowers](https://github.com/obra/superpowers) sont vendorisées dans `.claude/skills/` pour que toute l'équipe puisse les utiliser sans installer le plugin :

| Skill | Rôle |
| --- | --- |
| `using-git-worktrees` | Isoler un développement dans un worktree Git dédié |
| `subagent-driven-development` | Exécuter un plan multi-tâches via un contrôleur qui délègue un subagent implémenteur + un subagent relecteur par tâche |
| `dispatching-parallel-agents` | Répartir 2 problèmes indépendants ou plus sur des agents concurrents |
| `test-driven-development` | Développer en TDD (test avant code) |
| `systematic-debugging` | Déboguer de façon méthodique avant de proposer un correctif |
| `verification-before-completion` | Vérifier par des preuves avant d'annoncer qu'un travail est terminé |
| `finishing-a-development-branch` | Décider comment intégrer une branche une fois le développement terminé |

Les 4 dernières sont vendorisées car elles sont invoquées par nom depuis `subagent-driven-development` pendant son déroulement et doivent pouvoir fonctionner de façon autonome.

### Comment utiliser ces skills

Ce sont des skills Claude Code : tu n'as pas besoin de les invoquer explicitement par leur nom, Claude les déclenche lui-même quand le contexte de la conversation correspond à leur description. Tu peux aussi les nommer directement pour forcer leur usage, par exemple :

```
Utilise la skill using-git-worktrees pour isoler ce développement, puis implémente la fonctionnalité en suivant subagent-driven-development.
```

Quelques exemples concrets sur ce projet :

| Tu dis | Skill déclenchée | Ce qu'elle fait |
| --- | --- | --- |
| « Implémente le plan dans `.specify/.../tasks.md` » | `subagent-driven-development` | Découpe le plan en tâches, délègue chaque tâche à un subagent implémenteur puis à un subagent relecteur, et fait une revue finale sur toute la branche |
| « Corrige le bug d'authentification sur l'API » | `systematic-debugging` | Cherche la cause racine avant de proposer un correctif, plutôt que de patcher le symptôme |
| « Ajoute l'endpoint de calcul de recette » (sans test existant) | `test-driven-development` | Écrit le test en échec avant d'écrire le code qui le fait passer |
| « Corrige ces 3 tests qui échouent dans 3 modules différents » | `dispatching-parallel-agents` | Lance un agent par échec indépendant, en parallèle |
| « C'est bon, la fonctionnalité est prête » | `verification-before-completion` | Exige de lancer les tests/vérifications et d'en montrer le résultat avant d'affirmer que c'est fait |
| « La fonctionnalité est terminée, que fait-on de la branche ? » | `finishing-a-development-branch` | Vérifie les tests, détecte l'environnement (PR, merge direct...) et propose les options d'intégration |

### Cycle de développement sur le projet

Le cycle recommandé combine le workflow spec-kit (que documenter/spécifier) et les skills Superpowers (comment développer) :

1. **Spécifier** : `/speckit-specify` pour décrire la fonctionnalité, puis `/speckit-plan` et `/speckit-tasks` pour produire le plan et la liste de tâches dans `.specify/`.
2. **Isoler** : `using-git-worktrees` crée un worktree Git dédié pour ne pas polluer la branche de travail en cours.
3. **Implémenter** : `subagent-driven-development` exécute `tasks.md` tâche par tâche, en appliquant `test-driven-development` (test avant code) sur chaque tâche et `systematic-debugging` dès qu'un test échoue de façon inattendue.
4. **Paralléliser si besoin** : pour des tâches vraiment indépendantes (ex. plusieurs bugs dans des modules différents), `dispatching-parallel-agents` permet de les traiter en même temps.
5. **Vérifier** : avant d'annoncer la fonctionnalité terminée, `verification-before-completion` impose de lancer les tests et de montrer leur résultat.
6. **Clôturer** : `finishing-a-development-branch` vérifie une dernière fois les tests et propose comment intégrer la branche (pull request, merge, etc.).

`/speckit-converge` et `/speckit-analyze` peuvent être utilisés en complément pour vérifier la cohérence entre les artefacts spec-kit et le code produit.

## Hooks Claude Code automatiques

Deux hooks sont configurés dans `.claude/settings.json` (scripts dans `.claude/hooks/`) pour éviter les oublis récurrents en review :

| Hook | Déclencheur | Rôle |
| --- | --- | --- |
| `format-after-edit.sh` | `PostToolUse` sur `Write`/`Edit` | Formate automatiquement le fichier modifié : `mvn spotless:apply` côté Java (si un `pom.xml` est trouvé en remontant depuis le fichier), `prettier --write` puis `ng lint --fix` côté Angular (si un `angular.json` est trouvé) |
| `block-sensitive-commit.sh` | `PreToolUse` sur `Bash` | Bloque un `git commit` si l'index contient un fichier `.env`, une clé/certificat (`.pem`, `.key`, `id_rsa`...), un fichier d'identifiants (`credentials*.json`, `.npmrc`, `.netrc`...), ou un fichier normalement ignoré par `.gitignore` mais ajouté en force |

Le hook de formatage ne fait rien tant que le squelette technique (backend/frontend) n'existe pas : il s'activera automatiquement dès que `pom.xml` et `angular.json` seront créés, au jalon 24h.

## Structure du dépôt

```
.
├── .claude/
│   ├── hooks/     # Scripts des hooks Claude Code (formatage auto, blocage des commits sensibles)
│   └── ...        # Skills Claude Code (dont les skills spec-kit et les skills Superpowers vendorisées)
├── .specify/      # Templates, scripts et mémoire du workflow spec-kit
├── .mcp.json      # Serveurs MCP partagés (chrome-devtools)
└── .gitignore
```
