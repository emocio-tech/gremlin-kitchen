# Spec : Correcteur de recettes rejetées

Branche : `016-rejected-recipe-corrector`. Décisions : `decisions-by-sdd.md`.

## Contexte & objectif

Source : « L'objectif de cette application est de générer des recettes à base de contraintes (sur le contenu des recettes, et sur les allergènes déclarés par l'utilisateur.ice). Le workflow actuel prévoit un appel à un LLM pour générer les recettes, et l'API rejette les recettes invalides selon plusieurs critères (ingrédients indisponibles nécessaires, ingrédient interdit par les allergies détecté…). »

État actuel (code, `backend/src/main/java/com/gremlinkitchen/backend/service/GenerationService.java`, l.121-169) : `attemptGeneration` rappelle le générateur jusqu'à `maxAttempts` fois ; `acceptConsistentRecipes` filtre la structure, les allergènes (`AllergenGuard.rejectsRecipe`) puis la cohérence avec le garde-manger (`PantryConsistencyChecker.check`), et les recettes rejetées sont abandonnées. Si aucune ne reste : `GENERATION_IMPOSSIBLE`.

Objectif (source) : « proposer un ajout dans le workflow : avoir le LLM actuel (dit "le générateur") qui envoie les recettes, on récupère celles qui sont invalides, et on envoie à un LLM plus performant (dit "le correcteur") les recettes invalides et pourquoi elles ont été rejetées pour qu'elles soient corrigées. »

Feature distincte de `specs/014-llm-guardrails`, qui reste inchangée (D1).

## Comportements attendus

- B1 : Le générateur actuel produit les recettes comme aujourd'hui (source).
- B2 : Les recettes invalides (rejetées par l'API) sont récupérées au lieu d'être perdues (source). Toutes les raisons de rejet sont concernées : structure, ingrédient indisponible, quantité insuffisante, unité incompatible, allergène (D4). Le correcteur intervient dès qu'au moins une recette est rejetée et qu'il y a moins de `recipesPerRequest` recettes valides ; sinon il n'est pas appelé (D3).
- B3 : Les recettes invalides sont envoyées au correcteur, avec la raison de leur rejet (source). Le retour est structuré, par recette : la recette, la raison et la valeur fautive (ingrédient ou allergène), plus le garde-manger et les allergènes déclarés ; le prompt est construit dans `RecipePromptBuilder` (D13). Le correcteur est une interface `RecipeCorrector` distincte de `RecipeGenerator` (D12), avec un modèle configurable, `claude-haiku-4-5-20251001` pour le moment (D8).
- B4 : Le correcteur renvoie des recettes corrigées au même format que le générateur (source, D13). Modifications minimales : même recette (titre et esprit conservés), retrait ou substitution de l'ingrédient fautif, ajustement des quantités, unités et étapes concernées, rien de plus (D11).
- B5 : Les recettes corrigées repassent par tous les contrôles du back (structure, allergène, stock) ; si elles sont encore invalides, elles sont écartées, sans nouvelle passe (D5).
- B6 : Une seule passe du correcteur par demande (D6). Si le correcteur échoue (timeout, erreur du fournisseur, quota, JSON illisible), on garde les recettes valides d'origine ; s'il n'y en a aucune, `GENERATION_IMPOSSIBLE` comme aujourd'hui ; aucun nouveau code d'erreur (D7).
- B7 : L'appel au correcteur ne consomme pas de plafond supplémentaire : une demande = une génération (D9). Aucune indication pour l'utilisateur·ice, contrat d'API inchangé (D10). Journalisation sans contenu de recette ni d'envie (D14). Ordre des recettes : originales valides d'abord, corrigées ensuite, dans la limite de `recipesPerRequest` (D16).

## Hors périmètre

- Front et contrat d'API (D10).
- Modification des specs 014 (D1) et 012 ; réconciliation avec 014 (relance du même modèle vs correcteur) : décision future (D15).
- Changement du générateur ou de son modèle (D15).

## Critères d'acceptation

- CA1 (B2) : Une recette rejetée est conservée avec sa raison de rejet (dont la raison allergène, à ajouter) et la valeur fautive, au lieu d'être abandonnée (D4, D13).
- CA2 (B3) : Une recette rejetée est transmise au correcteur avec sa raison, la valeur fautive, le garde-manger et les allergènes déclarés (D13).
- CA3 (B3) : Le correcteur est un modèle configurable, distinct du générateur, derrière l'interface `RecipeCorrector` (D8, D12).
- CA4 (B2) : Le correcteur est appelé si et seulement si au moins une recette est rejetée et qu'il y a moins de `recipesPerRequest` recettes valides (D3).
- CA5 (B5) : Une recette corrigée est revalidée par tous les contrôles (structure, allergène, stock) (D5).
- CA6 (B6) : Si le correcteur échoue, les recettes valides d'origine sont renvoyées ; s'il n'y en a aucune, `GENERATION_IMPOSSIBLE` (D7).
- CA7 (B5) : Une recette corrigée encore invalide est écartée, sans nouvelle passe (D5).
- CA8 (B6) : Le correcteur est appelé au plus une fois par demande (D6).
- CA9 (B7) : Une demande avec correction compte pour une seule génération dans le plafond (D9).
- CA10 (B7) : La réponse HTTP est identique en forme au contrat 1.1.0, sans avis ni champ liés à la correction (D10).
- CA11 (B7) : Un log par demande où le correcteur est appelé : modèle, nombre de recettes envoyées, raisons de rejet, nombre de recettes récupérées, cause technique en cas d'échec ; aucun contenu de recette ni d'envie (D14).
- CA12 (B4) : Le correcteur est instruit de ne faire que des modifications minimales sur la même recette (D11).
- CA13 (B7) : Les recettes originales valides précèdent les recettes corrigées dans la réponse, dans la limite de `recipesPerRequest` (D16).

## Plan de test

Tests unitaires JUnit/Mockito (`./mvnw test`), avec `RecipeCorrector` mocké, jamais d'appel au vrai LLM ; pas de test d'intégration réel (D16).

| Cas | Critère | Description | Type |
|---|---|---|---|
| CT1 | CA1 | Une recette rejetée est conservée avec sa raison et la valeur fautive | Unitaire |
| CT2 | CA2 | Le correcteur (mock) reçoit la recette, la raison, la valeur fautive, le garde-manger et les allergènes | Unitaire |
| CT3 | CA3 | Le correcteur est configurable et distinct du générateur | Unitaire |
| CT4 | CA4 | Le correcteur est appelé selon la règle de déclenchement, et pas appelé si assez de recettes valides | Unitaire |
| CT5 | CA5 | Une recette corrigée passe par la revalidation complète | Unitaire |
| CT6 | CA6 | Échec du correcteur : recettes valides d'origine, ou `GENERATION_IMPOSSIBLE` s'il n'y en a aucune | Unitaire |
| CT7 | CA7 | Recette corrigée encore invalide : écartée, sans nouvel appel | Unitaire |
| CT8 | CA8 | Un seul appel au correcteur par demande | Unitaire |
| CT9 | CA9 | Une demande avec correction compte pour une génération | Unitaire |
| CT10 | CA10 | La réponse ne contient ni avis ni champ de correction | Unitaire |
| CT11 | CA11 | Le log ne contient aucun contenu de recette ni d'envie | Unitaire |
| CT12 | CA12 | Le prompt du correcteur demande des modifications minimales | Unitaire |
| CT13 | CA13 | Ordre : originales valides puis corrigées, plafond respecté | Unitaire |
