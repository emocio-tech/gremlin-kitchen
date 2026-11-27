# Quickstart : valider le correcteur de recettes rejetées

Guide de validation ; les détails d'implémentation sont dans `tasks.md`.

## Prérequis

- Java 25, backend dans `backend/` ; clé du proxy fournie par `../.env` (jamais lue ni commitée).

## Validation automatique (sans vrai LLM)

Depuis `backend/` :

- Suite complète : `./mvnw test` (doit rester verte : non-régression, SC-002).
- Une classe : `./mvnw test -Dtest=NomDeLaClasse`.
- Conformité du contrat inchangé : `./mvnw test -Dtest=ContractExamplesTest`.

Résultat attendu : les tests du service (déclenchement, échec, revalidation, ordre, plafond, logs) passent avec `RecipeCorrector` mocké.

## Validation manuelle (optionnelle, vrai proxy)

1. Lancer `./mvnw spring-boot:run` puis `curl -X POST http://localhost:8080/api/recipes/generate`.
2. Avec un profil déclarant un allergène et un garde-manger qui le contient dans certaines recettes proposées, vérifier dans les logs la ligne du correcteur (modèle, compteurs, raisons, sans contenu de recette) et que la réponse reste au format du contrat 1.1.0, sans champ de correction.
3. Résultat non vérifié tant qu'un test manuel n'a pas été fait : le coût et le rate limit du proxy partagé ne sont pas vérifiés.
