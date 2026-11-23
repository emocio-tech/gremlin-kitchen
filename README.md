# Gremlin Kitchen

Projet Java Spring Boot (backend) + Angular (frontend).

## Stack

- **Backend** : Java / Spring Boot
- **Frontend** : Angular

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
└── .gitignore
```
