# Backend — Gremlin Kitchen

Backend Spring Boot (voir `CLAUDE.md` à la racine pour les commandes de build/lancement/tests).

## Génération de recettes par LLM (feature 004)

La génération de recettes interroge un modèle de langage (Nova Lite a priori, non définitif) via
une interface dédiée (`com.gremlinkitchen.backend.generation.spi.RecipeGenerator`), configurée hors
du code et sans jamais versionner de secret (voir `specs/004-recipe-generation/`).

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
spring.ai.openai.chat.options.model=nova-lite
```

Changer de modèle (ex. `nova-pro`, `nova-2-lite`) ne demande qu'une modification de
`spring.ai.openai.chat.options.model` — `GET /v1/models` sur le proxy liste les modèles
actuellement exposés. Aucune modification de code n'est nécessaire (principe II de la
constitution : l'appel au modèle passe toujours par l'interface `RecipeGenerator`) ; seul un
changement de fournisseur demanderait une nouvelle implémentation de cette interface.
