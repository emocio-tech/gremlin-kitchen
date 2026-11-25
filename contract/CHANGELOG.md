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

## 1.1.0 : Gel du contrat 1.1.0 (jalon 48h) (2026-11-25)

Statut : gelé le 2026-11-25, après relecture et approbation des trois développeurs.

- Motif : extension du contrat MVP1 pour le jalon 48h (CRUD du garde-manger, profil allergènes/préférences, génération enrichie, autocomplétion).
- Nature : compatible.
- Parties impactées et adaptation attendue :
  - Interface (Angular) : implémenter les écrans de création/modification/suppression d'ingrédients
    du garde-manger en s'appuyant sur les nouveaux points d'accès et sur l'adressage par `id`
    (CRUD garde-manger, US2) ; implémenter un écran de réglages pour lire et remplacer la liste des
    allergènes du profil (Profil/allergènes, US3) ; envoyer un champ `craving` facultatif et afficher
    le cas échéant les `notices` renvoyées par la génération (Envie + notices, US4) ; appeler le
    point d'accès de suggestions pendant la saisie du nom d'un ingrédient (Autocomplétion, US5).
  - Serveur (Spring Boot) : exposer `POST`/`PUT`/`DELETE` sur `/api/pantry/ingredients[/{id}]`
    (CRUD garde-manger, US2) ; exposer `GET`/`PUT /api/profile` et exclure de la génération les
    recettes contenant un allergène déclaré (Profil/allergènes, US3) ; lire le champ `craving` pour
    l'intégrer au prompt du LLM et émettre des `notices` lorsque des ingrédients ou allergènes sont
    ignorés (Envie + notices, US4) ; exposer `GET /api/pantry/ingredients/suggestions`
    (Autocomplétion, US5).

## 1.0.0 : gel du contrat MVP1 (2026-11-24)

Statut : gelé le 2026-11-24, après relecture et approbation des trois développeurs.

- Motif : première version du contrat d'échange MVP1 (lecture du garde-manger, génération de recettes, trois erreurs).
- Nature : version initiale (sans objet pour la compatibilité).
- Parties impactées et adaptation attendue :
  - Interface (Angular) : implémenter les échanges et le traitement des trois erreurs conformément à `openapi.yaml`.
  - Serveur (Spring Boot) : exposer `GET /api/pantry` et `POST /api/recipes/generate` conformément à `openapi.yaml`.
