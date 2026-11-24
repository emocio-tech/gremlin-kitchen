# Historique du contrat

Chaque modification de `openapi.yaml` ou des exemples passe d'abord par une entrée ci-dessous, avant toute modification du code concerné (règle de gel, voir [README.md](README.md)).

## Règle de versionnement

Version `MAJOR.MINOR.PATCH`, portée par `info.version` dans `openapi.yaml`.

- **MAJOR** : changement non compatible (champ obligatoire ajouté, champ ou valeur supprimé, type ou règle durci, code d'erreur ou statut HTTP modifié). Un changement non compatible incrémente toujours le MAJOR.
- **MINOR** : ajout compatible (champ facultatif, nouvelle valeur ignorable par un client existant).
- **PATCH** : précision ou correction sans effet sur les échanges (description, exemple corrigé).

## Modèle d'entrée

```
## X.Y.Z : titre court (AAAA-MM-JJ)

- Motif : pourquoi ce changement
- Nature : compatible | non compatible
- Parties impactées et adaptation attendue :
  - Interface (Angular) : ce qu'elle doit adapter, ou « aucune »
  - Serveur (Spring Boot) : ce qu'il doit adapter, ou « aucune »
```

## Entrées

## 1.0.0 : gel du contrat MVP1 (2026-11-24, en attente d'approbation)

Statut : proposition de gel, non approuvée à ce stade. La date de gel définitive sera consignée à la tâche T022.

- Motif : première version du contrat d'échange MVP1 (lecture du garde-manger, génération de recettes, trois erreurs).
- Nature : version initiale (sans objet pour la compatibilité).
- Parties impactées et adaptation attendue :
  - Interface (Angular) : implémenter les échanges et le traitement des trois erreurs conformément à `openapi.yaml`.
  - Serveur (Spring Boot) : exposer `GET /api/pantry` et `POST /api/recipes/generate` conformément à `openapi.yaml`.
