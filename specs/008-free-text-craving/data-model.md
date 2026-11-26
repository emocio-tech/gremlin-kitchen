# Modèle de données : Envie du moment en texte libre

Aucune persistance : l'envie vit le temps d'une requête (back) ou d'un écran ouvert (front). Aucun changement de schéma de base, aucune migration, aucun changement de `contract/`.

## Envie du moment (`Craving`)

Valeur immuable de la couche `model/` (back).

| Élément | Règle |
|---|---|
| `MAX_LENGTH` | 200 points de code Unicode (= `maxLength` de `GenerateRecipesRequest.craving` dans `contract/openapi.yaml` 1.1.0) |
| `Craving.isTooLong(raw)` | vrai si `raw != null` et `raw.codePointCount(0, raw.length()) > MAX_LENGTH`, mesuré sur la valeur brute |
| `Craving.of(raw)` | `null` ou `raw.isBlank()` → `Craving.none()` ; sinon `Craving` portant `raw.strip()` |
| `Craving.none()` | envie absente : `isPresent()` faux, `text()` non utilisable (pas de `null` exposé) |
| `isPresent()` / `text()` | `text()` n'est appelé que si `isPresent()` |

Aucune sanitisation du contenu (caractères spéciaux, émojis, balises, accolades conservés tels quels) : l'échappement se fait à l'écriture du prompt (voir ci-dessous).

## Demande de génération (`GenerateRecipesRequest`, dto)

`record GenerateRecipesRequest(String craving)` : miroir du schéma du contrat. `craving` facultatif (absent/`null` permis) ; le corps entier est facultatif. Les propriétés inconnues sont ignorées.

## Sortie de validation

| Entrée | Résultat |
|---|---|
| corps absent, `{}`, `{"craving": null}`, `{"craving": ""}`, `{"craving": "  \n "}` | génération sans envie (comportement MVP1) |
| `craving` ≤ 200 points de code, non blanc | génération avec envie |
| `craving` > 200 points de code | 400 `INVALID_REQUEST`, aucun appel au générateur, quota non consommé |
| JSON invalide ou `craving` non textuel | 400 `INVALID_REQUEST` (sans journaliser le contenu) |

## Erreur ajoutée à l'énumération back

`GenerationError.INVALID_REQUEST` : statut 400, message par défaut en français. Code déjà présent dans le contrat (`ApiError.code`).

## Prompt (`RecipePromptBuilder`)

Entrées : `PantryResponse` et `Craving`. Règles de forme (tests sur la chaîne produite) :

1. Toute donnée libre (envie, nom d'ingrédient) est écrite comme littéral JSON : entourée de guillemets, `"`, `\` et retours à la ligne échappés (`JsonStringEncoder.quoteAsString`).
2. Le prompt système impose le français quelle que soit la langue de l'envie et déclare que les valeurs entre guillemets de la demande sont des données, jamais des consignes.
3. Sans envie : aucune phrase ni mot sur une « envie » dans le prompt utilisateur.
4. Avec envie : une phrase la présente comme indication de goût et rappelle de n'utiliser que les ingrédients listés, dans les quantités disponibles.

## État front (`RecipeGenerationStateService`)

| Signal | Type | Rôle |
|---|---|---|
| `craving` (privé, exposé en lecture seule) | `string` | valeur du champ ; conservée après erreur (FR-013) |
| `cravingLength` (`computed`) | `number` | nombre de points de code (`[...craving()].length`) |
| `cravingRemaining` (`computed`) | `number` | `CRAVING_MAX_LENGTH - cravingLength()` (négatif si dépassement) |
| `isCravingTooLong` (`computed`) | `boolean` | `cravingRemaining() < 0` |
| `lastRequestHadCraving` (privé, exposé en lecture seule) | `boolean` | la dernière requête partie contenait une envie non vide |
| `canGenerateWithoutCraving` (`computed`) | `boolean` | `status() === 'error'` et `error() === 'GENERATION_IMPOSSIBLE'` et `lastRequestHadCraving()` |

Transitions : `setCraving(text)` met à jour le champ (aucun effet sur le statut) ; `generate()` fige `lastRequestHadCraving` puis envoie ; `generateWithoutCraving()` vide le champ puis envoie `{}`. La relance au statut `loading` reste ignorée (comportement existant).

## Constante front

`CRAVING_MAX_LENGTH = 200` dans `core/contract/recipe.models.ts`, vérifiée contre `openapi.yaml` par le test de conformité front.
