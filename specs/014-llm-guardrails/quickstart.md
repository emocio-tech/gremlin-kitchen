# Quickstart de validation — spec 014

Cette feature est purement back ; la validation se fait par les tests automatisés (pas de nouveau
scénario front à rejouer manuellement — Assumptions : « aucun nouvel écran, aucun nouveau message »).

## Prérequis

- Branche `014-llm-guardrails` (basée sur `009-allergen-rejection`), dépendances back déjà installées.
- Depuis `backend/` : `./mvnw test -Dtest=GenerationServiceTest`

## Scénarios à vérifier (correspondance avec spec.md)

1. **Rattrapage réussi (US1, SC-001)** : mock `RecipeGenerator` renvoyant d'abord des recettes avec un
   ingrédient allergène, puis des recettes sûres après retour correctif → `GenerationServiceTest`
   vérifie que seules les recettes sûres sont renvoyées et que le mock n'a été appelé que 2 fois.
2. **Échec répété (US1, AS2)** : mock renvoyant toujours des recettes rejetées → après
   `generation.max-attempts` essais, `GenerationOutcome.Failure(GENERATION_IMPOSSIBLE)`, aucune recette
   renvoyée.
3. **Essai mixte (US1, AS3)** : mock renvoyant un mélange sûr/rejeté dès le premier essai → une seule
   génération, recettes sûres renvoyées.
4. **Sans allergène déclaré (US1, AS4 / SC-004)** : profil sans allergène → même nombre d'appels
   qu'avant cette feature (1, sauf retry 004 pour réponse invalide).
5. **Allergène caché (US2, SC-005/SC-006)** : `AllergenMatcherTest` avec « sauce soja » et « gluten »
   déclaré → rejet ; avec « sauce soja sans gluten » → pas de rejet ; avec « arachide » déclaré → pas
   de rejet pour ce motif.
6. **Plafond d'essais (US3, SC-003)** : vérifier que le compteur d'appels au mock ne dépasse jamais
   `generation.max-attempts`, tous motifs de relance confondus.

Lancer la suite complète pour confirmer l'absence de régression : `./mvnw test` (depuis `backend/`).
