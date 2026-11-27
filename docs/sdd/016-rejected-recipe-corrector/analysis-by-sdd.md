# Analyse : Correcteur de recettes rejetées

Document de travail (brouillon, jamais validé). Source : texte collé par l'utilisatrice. Rapport de `spec-analyst`, faits de code issus d'une exploration non revérifiée.

## Comportements
- B1 : le générateur actuel produit les recettes comme avant.
- B2 : les recettes invalides sont récupérées au lieu d'être perdues.
- B3 : elles sont envoyées au correcteur avec la raison du rejet.
- B4 : le correcteur renvoie des recettes corrigées.
- B5 : revalidation des recettes corrigées (absent de la source, trou T6).
- B6 : nombre de passes et échec du correcteur (trous).
- B7 : visibilité, contrat, journalisation (trous).

## Existant réutilisable
- `GenerationService` (`attemptGeneration`, `acceptConsistentRecipes`) : point d'insertion, les rejets y sont perdus.
- `RecipeGenerator` / `LlmProxyRecipeGenerator` / `RecipePromptBuilder` / `GenerationProperties`.
- `AllergenGuard`, `PantryConsistencyChecker`, `RecipeResponseValidator` à réappliquer sur la sortie du correcteur.

## Conventions
MVC par couche sans package par feature ; contrat figé (CHANGELOG d'abord) ; mocks de l'interface LLM, jamais le vrai ; allergènes côté back, fail-closed.

## Trous
T2 déclencheur ; T3 raisons corrigibles ; T4 nombre de passes ; T5 échec du correcteur ; T6 revalidation ; T7 modèle et config ; T8 plafond et budget ; T9 transparence et contrat ; T10 journalisation ; T11 forme du retour au correcteur ; T12 lien 012/014 ; T13 étendue de la correction ; T14 interface ; T15 hors périmètre ; T16 types de tests.
