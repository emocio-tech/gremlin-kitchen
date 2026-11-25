# Quickstart : validation de l'écran de génération

## Prérequis

- Node.js 24 LTS, `npm install` fait dans `frontend/`.
- Pour la démo de bout en bout : back lancé (`./mvnw spring-boot:run` depuis `backend/`, features 003 et 004 livrées).

## 1. Tests automatisés (sans back, sans LLM)

Depuis `frontend/` :

```bash
ng test --watch=false
ng test --watch=false --include=src/app/features/recipes/services/recipe-generation-state/recipe-generation-state.service.spec.ts
```

Les tests utilisent `HttpTestingController` et les exemples de `contract/examples/valid/` comme réponses simulées. Couverture attendue (SC-006) :

| Cas | Exigences |
|---|---|
| prêt → chargement → succès, tous les champs affichés | FR-001..004, SC-001, SC-003 |
| relance remplace la liste | FR-005 |
| chargement visible, bouton désactivé, double clic = 1 seul appel | FR-003, SC-002, SC-004 |
| 3 erreurs du contrat → 3 messages distincts + réessai | FR-006, SC-005 |
| échec avec recettes déjà affichées → liste conservée + erreur | research §1 |
| serveur arrêté (statut 0) → « service indisponible » | story 3, scénario 4 |
| 200 avec `recipes` vide → « génération impossible » | edge case |
| réponse non conforme (`contract/examples/invalid/`) → erreur générique sans plantage | FR-010 |
| garde-manger vide / indisponible → bouton désactivé + explication | FR-007 |
| libellés, `aria-live`, `role="alert"`, accès clavier | FR-011 |
| textes en français | FR-012 |

Conformité du contrat (inchangée) :

```bash
ng test --watch=false --include=src/app/core/contract/contract-examples.spec.ts
```

## 2. Démonstration de bout en bout (SC-007)

1. Lancer le back puis `ng serve` dans `frontend/` → `http://localhost:4200`.
2. Vérifier : garde-manger affiché, bouton « Générer des recettes » dessous.
3. Cliquer : indicateur visible, bouton désactivé.
4. À la fin : 1 à 3 cartes avec titre, couverts, temps, ingrédients avec quantités, étapes.
5. Recliquer : la liste est remplacée.
6. Arrêter le back, cliquer : message « service indisponible », bouton de nouveau utilisable.

Résultat attendu : parcours complet en moins de 2 minutes.
