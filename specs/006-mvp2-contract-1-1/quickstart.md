# Quickstart — Validation du contrat 1.1.0 (jalon 48h)

Cette feature ne livre pas de code applicatif : la validation se fait sur `contract/` lui-même, à
l'aide des deux suites de conformité déjà en place (features 001/002).

## Prérequis

- `contract/CHANGELOG.md` contient l'entrée `1.1.0` (FR-001), rédigée avant toute modification de
  `contract/openapi.yaml` ou des exemples.
- `contract/openapi.yaml` est mis à jour avec les ajouts de
  `specs/006-mvp2-contract-1-1/contracts/openapi-additions.yaml` et `info.version: 1.1.0`.
- `contract/examples/manifest.json` référence les nouveaux fichiers d'exemples (voir FR-019 pour
  la liste minimale de cas à couvrir).
- `contract/README.md` est mis à jour (nouveaux échanges, champs, erreurs, cas limites, périmètre
  48h du profil).

## Étapes de validation

1. **Backend** (depuis `backend/`) :

   ```powershell
   ./mvnw test -Dtest=ContractExamplesTest
   ```

   Résultat attendu : tous les exemples du manifeste (1.0.0 et 1.1.0) passent — les exemples
   valides sont acceptés, les invalides sont refusés pour la règle indiquée.

2. **Frontend** (depuis `frontend/`) :

   ```powershell
   ng test --watch=false --include=src/app/core/contract/contract-examples.spec.ts
   ```

   Résultat attendu : même verdict que le test backend pour chaque exemple (SC-003).

3. **Non-régression 1.0.0** : vérifier que les 15 exemples existants (7 valides, 8 invalides)
   restent acceptés/refusés sans modification (SC-002) — ils ne doivent pas être touchés par cette
   feature, seul le manifeste grossit.

4. **Compatibilité ascendante manuelle** (SC-006) : rejouer l'exemple `generate-request-valid.json`
   (corps `{}` ou minimal 1.0.0) contre le schéma 1.1.0 et vérifier qu'il reste accepté sans
   modification.

## Vérification de contenu (sans exécution)

- Relire `contract/openapi.yaml` : chaque nouveau champ est facultatif ou porté par un nouveau
  schéma/endpoint ; aucun champ, valeur ou règle 1.0.0 existants n'est modifié ou durci (FR-003).
- Relire `contract/CHANGELOG.md` : l'entrée `1.1.0` suit le modèle (motif, nature, impacts
  interface/serveur) et porte la mention de gel (date, relecture des trois développeurs) une fois
  approuvée (SC-001).
- Compter, dans `contract/examples/manifest.json`, au moins un exemple valide et un invalide pour
  chacun des quatre blocs (CRUD, envie, profil, autocomplétion), et un exemple par erreur du CRUD
  (SC-003).

## Ce que cette feature ne couvre pas

- L'implémentation serveur des nouveaux points d'accès (feature 007/008).
- L'affichage des avis de génération dans l'écran Recettes (feature 009).
- Les champs facultatifs du profil complet du jalon 72h.
