# Modèle de données : Avis sur une envie partiellement irréalisable

Aucune persistance : comme l'envie elle-même (spec 008), l'avis vit le temps d'une requête (back) ou d'un écran ouvert (front). Aucun changement de schéma de base, aucune migration, **aucun changement de `contract/`** (réutilise le champ `notices` déjà gelé en 1.1.0, voir research D3).

## Réponse interne du modèle (`LlmProxyRecipeGenerator.GeneratedRecipes`)

Enregistrement intermédiaire de désérialisation Spring AI, interne au back (jamais exposé tel quel) :

| Champ | Type | Règle |
|---|---|---|
| `recipes` | `List<RawRecipe>` | inchangé (spec 004) |
| `unavailableCravingIngredients` | `List<String>` | facultatif (absent/`null` → liste vide, même tolérance que `recipes`) ; noms bruts rapportés par le modèle, **non fiables**, revérifiés avant usage (voir ci-dessous) |

## Résultat brut (`RawGenerationResult.Success`)

Gagne un champ `unavailableCravingIngredients : List<String>` (même tolérance null-safe que `recipes` aujourd'hui), porté tel quel depuis `GeneratedRecipes` jusqu'à `GenerationService`.

## Vérification et mise en forme (`GenerationService`)

Appliquée uniquement quand une envie a été envoyée (research D6) et seulement sur la branche succès (research D5), après `acceptConsistentRecipes` :

| Étape | Règle |
|---|---|
| 1. Filtrage par longueur | un nom dépassant 100 points de code est ignoré (research D4) |
| 2. Déduplication | normalisation par `IngredientNameNormalizer.key` (même clé que la détection de doublon du garde-manger, spec 007) ; un nom déjà vu (même clé) n'est conservé qu'une fois |
| 3. Vérification de présence | un nom dont la clé normalisée correspond à un ingrédient du garde-manger (`PantryResponse` reçu pour cette génération) est écarté (faux positif du modèle, research D1/D2) |
| 4. Mise en forme | chaque nom restant devient `L'ingrédient « %s » mentionné dans votre envie n'est pas disponible dans votre garde-manger.` |
| 5. Troncature de sécurité | au-delà de 5 messages (limite du contrat `notices.maxItems`), les suivants sont abandonnés (research D4) |

## Résultat de génération (`GenerationOutcome.Success`)

Gagne un champ `notices : List<String>` (les messages déjà mis en forme par l'étape ci-dessus ; liste vide si aucun). `GenerationOutcome.Failure` n'en porte jamais (research D5).

## Réponse exposée (`GenerateRecipesResponse`, dto)

```java
record GenerateRecipesResponse(List<RawRecipe> recipes, List<String> notices)
```

`notices` omis de la sérialisation JSON quand vide (`@JsonInclude(NON_EMPTY)` ou équivalent), pour qu'une réponse sans avis reste **octet pour octet identique** à la forme 1.0.0 déjà figée par les exemples existants (`contract/examples/valid/generate-response-multiple-recipes.json`, qui ne porte pas la clé `notices`).

## État front (`RecipeGenerationStateService`)

| Signal | Type | Rôle |
|---|---|---|
| `notices` (privé, exposé en lecture seule) | `readonly string[]` | avis de la dernière génération réussie, dans l'ordre reçu ; remis à `[]` au lancement d'une nouvelle génération et sur erreur |

`RecipeGenerationApiService.generate()` retourne désormais `{ recipes: readonly Recipe[]; notices: readonly string[] }` (`notices` absent du corps → `[]`), au lieu de `readonly Recipe[]` seul.

## Contrat (rappel, inchangé)

`GenerateRecipesResponse.notices` (`contract/openapi.yaml`, depuis 1.1.0) : `array`, `maxItems: 5`, chaque élément `string` `maxLength: 200`. Exemple de conformité déjà présent : `contract/examples/valid/generate-response-with-notice.json`.
