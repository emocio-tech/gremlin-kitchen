# Quickstart : valider la génération de recettes par LLM

## Prérequis

- Backend démarrable (feature 001) et garde-manger de départ disponible (feature 003).
- Une clé API pour le proxy LLM interne du projet (AWS App Runner,
  `https://g3jnmn4dyf.eu-west-3.awsapprunner.com`, swagger des endpoints sur `/#/`) pour le parcours
  « avec vrai modèle » (FR-024). Sans clé, le parcours « sans clé » (US3) reste démontrable.

## Configuration locale de la clé

1. Copier `backend/.env.example` vers `backend/.env` (ignoré par git, cf. `.gitignore` à la racine).
2. Renseigner :
   - `LLM_PROXY_API_KEY=<votre clé>`
3. Démarrer le backend (`./mvnw spring-boot:run` depuis `backend/`) : le fournisseur, le modèle et
   le `base-url` sont déjà fixés (non secrets) dans `backend/src/main/resources/application.properties`.

## Scénario 1 — Génération réussie avec le vrai modèle (US1, SC-001)

1. Démarrer le backend avec une clé valide configurée.
2. Déclencher une demande de génération :

   ```bash
   curl -i -X POST http://localhost:8080/api/recipes/generate
   ```

3. **Attendu** : `200 OK` avec un corps conforme au contrat (`GenerateRecipesResponse`), par exemple :

   ```json
   {
     "recipes": [
       {
         "title": "Omelette aux champignons et au fromage",
         "servings": 2,
         "prepTimeMinutes": 10,
         "cookTimeMinutes": 8,
         "ingredients": [
           { "name": "œuf", "quantity": 4, "unit": "unit" },
           { "name": "champignon de Paris", "quantity": 150, "unit": "g" }
         ],
         "steps": ["Émincer les champignons.", "Battre les œufs et cuire."]
       }
     ]
   }
   ```

   1 à 3 recettes, chacune réalisable avec le garde-manger de départ (feature 003).

## Scénario 2 — Nouvelle tentative puis succès (US2, SC-005)

1. Remplacer temporairement le générateur réel par un mock Mockito programmé pour renvoyer une
   réponse structurellement invalide au premier appel, puis valide au second (test automatisé, pas
   de manipulation manuelle nécessaire).
2. **Attendu** : le test vérifie une seule nouvelle tentative et un succès final, sans erreur
   visible pour l'appelant.

## Scénario 3 — Échec après le nombre maximal de tentatives (US2, SC-005)

1. Mock programmé pour renvoyer uniquement des réponses invalides.
2. **Attendu** : après le nombre configuré de tentatives (défaut 3), l'erreur `MODEL_RESPONSE_INVALID`
   (HTTP 502, contrat 002 v1.0.0) est renvoyée.

## Scénario 4 — Sans clé configurée (US3, SC-007)

1. Démarrer le backend sans `LLM_PROXY_API_KEY` (ou avec une valeur vide).
2. **Attendu** : le backend démarre normalement, un message de journal signale l'absence de clé,
   et toute demande de génération renvoie `503` avec un corps `ApiError` :

   ```bash
   curl -i -X POST http://localhost:8080/api/recipes/generate
   ```

   ```json
   {
     "code": "SERVICE_UNAVAILABLE",
     "message": "Le service est momentanément indisponible. Veuillez réessayer plus tard."
   }
   ```

## Scénario 5 — Recette incohérente écartée (US1, SC-003/SC-004)

1. Mock programmé pour renvoyer une réponse contenant une recette valide et une recette utilisant
   un ingrédient absent du garde-manger.
2. **Attendu** : seule la recette cohérente est renvoyée ; si aucune recette ne reste cohérente,
   l'erreur `GENERATION_IMPOSSIBLE` est renvoyée (jamais une liste vide en succès).

## Scénario 6 — Garde-manger vide (edge case)

1. Simuler un garde-manger vide (mock du service de la feature 003, ou jeu de données de test).
2. **Attendu** : `GENERATION_IMPOSSIBLE` est renvoyée immédiatement, sans appel au générateur
   (vérifiable par une interaction Mockito `verifyNoInteractions`).

## Vérification « aucun secret versionné » (SC-008)

```bash
git log -p --all | grep -i "openrouter\|awsapprunner\|llm_proxy\|api_key\|sk-" || echo "aucune clé trouvée"
```

## Vérification « aucun appel réseau réel dans les tests » (SC-009)

Lancer la suite de tests backend sans variable d'environnement de clé configurée et vérifier
qu'elle passe entièrement :

```bash
./mvnw test
```
