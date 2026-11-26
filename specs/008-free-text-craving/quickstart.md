# Quickstart : valider l'envie du moment

Guide de validation, pas d'implémentation. Contrats : [contracts/craving-contracts.md](contracts/craving-contracts.md) ; modèle : [data-model.md](data-model.md).

## Prérequis

- Java 25 et Node.js 24 LTS ; `npm install` fait dans `frontend/`.
- Pour les scénarios manuels (3 et 4) : clé du proxy LLM dans `.env` à la racine (`LLM_PROXY_API_KEY`, non commitée), voir le README. Les tests automatisés n'en ont pas besoin (mocks uniquement).

## 1. Tests automatisés back (depuis `backend/`)

```bash
./mvnw test
./mvnw test -Dtest=CravingTest
./mvnw test -Dtest=GenerationServiceCravingTest
./mvnw test -Dtest=GenerationControllerCravingTest
./mvnw test -Dtest=RecipePromptBuilderTest
./mvnw test -Dtest=ContractExamplesTest
```

Attendu : tout vert, y compris `ContractExamplesTest` (contrat non modifié). Les cas couverts : envie absente/vide/blanche, 200 accepté et 201 refusé en points de code (émoji composite), envie d'injection avec ingrédient absent rejeté, caractères spéciaux, prompt en français, aucune trace de l'envie dans les journaux.

## 2. Tests automatisés front (depuis `frontend/`)

```bash
ng test --watch=false
ng test --watch=false --include=src/app/features/recipes/services/recipe-generation-state/recipe-generation-state.service.spec.ts
ng test --watch=false --include=src/app/core/contract/contract-examples.spec.ts
```

Attendu : tout vert ; la spec de conformité vérifie que `CRAVING_MAX_LENGTH` égale le `maxLength` du contrat.

## 3. Parcours de bout en bout (SC-007, moins de 2 minutes)

1. `./mvnw spring-boot:run` (depuis `backend/`) puis `ng serve` (depuis `frontend/`) ; ouvrir `http://localhost:4200`, onglet « Recettes ».
2. Sans rien saisir : « Générer des recettes » → comportement MVP1 (SC-003).
3. Saisir « je veux un gâteau », générer → recettes cohérentes avec le garde-manger (SC-001 : refaire sur un jeu d'environ 10 envies de démonstration, noter combien proposent une recette conforme ; objectif ≥ 8 sur 10).
4. Saisir « un gâteau au chocolat » avec un garde-manger sans chocolat, farine ni œufs → message « Aucune recette n'a pu être proposée. » et bouton « Générer sans envie » ; cliquer le bouton → génération sans envie, champ vidé.
5. Coller un texte de 201 caractères → compteur dépassé, message clair, bouton « Générer des recettes » désactivé ; à 200 caractères il est de nouveau actif.

## 4. Vérification HTTP directe (serveur lancé, sans valeur de clé nécessaire pour les 400)

```bash
curl -i -X POST http://localhost:8080/api/recipes/generate -H "Content-Type: application/json" -d '{"craving":"'"$(printf 'a%.0s' $(seq 201))"'"}'
```

Attendu : `400` et corps `{"code":"INVALID_REQUEST","message":"…"}`.

```bash
curl -i -X POST http://localhost:8080/api/recipes/generate -H "Content-Type: application/json" -d '{"craving":42}'
```

Attendu : `400` `INVALID_REQUEST` (et aucun extrait de la requête dans la console du serveur).

## 5. Vérification d'architecture (avant PR)

- Aucune classe ajoutée hors `controller/`, `service/`, `repository/`, `model/`, `dto/` (+ `errors/` préexistant, constante ajoutée seulement).
- Aucun fichier modifié dans `contract/`.
- Côté front, rien ajouté hors de `features/recipes/` et de `core/contract/recipe.models.ts` ; aucun import d'une autre feature.
- `grep -rn "craving" backend/src/main | grep -i "log"` : aucune ligne de journal ne contient l'envie.

## Dépendance de test

Le scénario « un gâteau aux noix avec allergie aux noix » (US3-3, FR-011) n'est testable qu'une fois la spec 009 livrée ; il n'est pas bloquant pour cette feature.
