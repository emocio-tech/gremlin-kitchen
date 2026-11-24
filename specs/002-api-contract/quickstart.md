# Quickstart : valider le contrat

Guide de validation de la feature 002. Les contrats et le modèle sont décrits dans [contracts/openapi.yaml](contracts/openapi.yaml) et [data-model.md](data-model.md) ; ils ne sont pas répétés ici.

## Prérequis

- Les livrables de `contract/` sont en place (voir « Source Code » dans [plan.md](plan.md)).
- Pour la lecture avec Swagger UI : Node.js (pour `npx`). Facultatif.
- Pour les tests de conformité : la structure back/front de la feature 001 doit exister.

## Scénario 1 : lire le contrat avec Swagger UI (facultatif)

1. Depuis la racine du dépôt : `npx http-server contract -p 8090`.
2. Ouvrir `http://localhost:8090/index.html`.
3. Attendu : les deux opérations (`GET /api/pantry`, `POST /api/recipes/generate`), les schémas et les trois erreurs sont affichés.

## Scénario 2 : conformité mécanique des exemples (User Story 2)

1. Lancer le test de conformité de chaque partie (commande documentée par la feature 001 ; un test seul par côté).
2. Attendu : tous les exemples `valid/` sont acceptés, tous les exemples `invalid/` sont refusés, et la raison correspond à `violatedRule` du manifeste ; résultat identique côté Java et côté TypeScript.
3. Vérifier qu'aucun exemple n'est copié hors de `contract/examples/`.

## Scénario 3 : relecture à froid (User Story 1, SC-001)

1. Un développeur qui n'a pas rédigé le contrat produit, depuis `contract/README.md` et `openapi.yaml` seuls, une requête et une réponse pour chacun des trois échanges.
2. Attendu : 3 relecteurs sur 3 sans blocage.

## Scénario 4 : évolution simulée (User Story 3)

1. Simuler l'ajout d'un champ facultatif : ajouter une entrée dans `contract/CHANGELOG.md` (version 1.1.0, date, motif, compatible, parties impactées) avant toute modification.
2. Attendu : l'historique permet de retrouver quoi, quand, pourquoi et qui est concerné ; un changement non compatible incrémente le MAJOR. Annuler la simulation ensuite.

## Résultat du déroulé (2026-11-24)

| Scénario | Résultat |
|---|---|
| 1. Swagger UI | OK : `index.html` et `openapi.yaml` servis par `http-server` ; contrat affiché correctement dans un navigateur (confirmé par l'utilisateur, 2026-11-24). |
| 2. Conformité mécanique | OK : back `ContractExamplesTest` (6 tests) et front `contract-examples.spec.ts` (23 tests) passent ; suites complètes vertes (back 8 tests, front 34 tests) ; aucun exemple dupliqué hors de `contract/examples/`. |
| 3. Relecture à froid | OK : les trois développeurs ont relu le contrat et l'approuvent (confirmé par l'utilisateur, 2026-11-24). |
| 4. Évolution simulée | OK : entrée 1.1.0 fictive (compatible, motif, parties impactées) lisible à côté de la 1.0.0 ; simulation annulée (`contract/CHANGELOG.md` inchangé). |
