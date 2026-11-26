# Backend — Gremlin Kitchen

Backend Spring Boot (voir `CLAUDE.md` à la racine pour les commandes de build/lancement/tests).

## Génération de recettes par LLM (feature 004)

La génération de recettes interroge un modèle de langage via une interface dédiée
(`com.gremlinkitchen.backend.service.RecipeGenerator`), configurée hors du code et sans jamais
versionner de secret (voir `specs/004-recipe-generation/`).

### Obtenir et placer la clé d'accès

1. Demander l'accès au proxy LLM interne du projet (AWS App Runner,
   `https://g3jnmn4dyf.eu-west-3.awsapprunner.com`, swagger des endpoints sur `/#/`) auprès de
   l'équipe, qui remet une clé API.
2. Copier `backend/.env.example` vers `backend/.env` (fichier ignoré par git, cf. `.gitignore`) et
   renseigner :

   ```properties
   LLM_PROXY_API_KEY=<votre clé>
   ```

3. Démarrer le backend normalement (`./mvnw spring-boot:run`). Sans cette variable (absente, vide
   ou mal formée), l'application démarre quand même : un message de journal signale l'absence de
   clé, et toute demande de génération renvoie l'erreur `SERVICE_UNAVAILABLE` (503) sans appel
   réseau sortant.

### Choisir le fournisseur et le modèle

Le fournisseur (`base-url`) et le modèle sont des propriétés non secrètes, définies dans
`backend/src/main/resources/application.properties` :

```properties
spring.ai.openai.api-key=${LLM_PROXY_API_KEY:unset}
spring.ai.openai.base-url=https://g3jnmn4dyf.eu-west-3.awsapprunner.com/v1
spring.ai.openai.chat.options.model=nova-2-lite
```

Changer de modèle (ex. `nova-pro`, `nova-lite`) ne demande qu'une modification de
`spring.ai.openai.chat.options.model` — `GET /v1/models` sur le proxy liste les modèles
actuellement exposés. Aucune modification de code n'est nécessaire (principe II de la
constitution : l'appel au modèle passe toujours par l'interface `RecipeGenerator`) ; seul un
changement de fournisseur demanderait une nouvelle implémentation de cette interface.

## Garde-manger modifiable et suggestions (feature 007)

Le garde-manger se modifie via l'API : `POST /api/pantry/ingredients` (ajout),
`PUT /api/pantry/ingredients/{id}` (modification), `DELETE /api/pantry/ingredients/{id}`
(suppression) et `GET /api/pantry/ingredients/suggestions?query=...` (autocomplétion du nom).
Le détail des requêtes, réponses et erreurs est dans `contract/README.md` et
`contract/openapi.yaml` (source de vérité, non dupliquée ici). La collection Bruno du dossier
`bruno/` contient une requête pour chacun de ces endpoints.

### Remise à zéro au démarrage

Le garde-manger est **remis au jeu de départ à chaque démarrage du backend** : `data.sql` commence
par un `DELETE` avant de réinsérer les ingrédients initiaux. Les ajouts, modifications et
suppressions faits via l'API sont donc perdus au redémarrage (comportement supposé, FR-018 de la
spec). Le profil d'allergènes (spec 009) n'est pas concerné par cette remise à zéro.

### Liste de suggestions

Les suggestions viennent d'un fichier curé, maintenu par l'équipe :
`backend/src/main/resources/ingredient-suggestions.txt`, **un nom par ligne**, entre 150 et 500
noms. Pour ajouter ou retirer une suggestion, éditer ce fichier puis redémarrer le backend.
