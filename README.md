# Gremlin Kitchen

Projet Java Spring Boot (backend) + Angular (frontend).

## Stack

- **Backend** : Java / Spring Boot
- **Frontend** : Angular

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

## Structure du dépôt

```
.
├── .claude/       # Skills Claude Code (dont les skills spec-kit)
├── .specify/      # Templates, scripts et mémoire du workflow spec-kit
├── .mcp.json      # Serveurs MCP partagés (chrome-devtools)
└── .gitignore
```
