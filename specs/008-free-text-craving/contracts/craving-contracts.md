# Contrats : Envie du moment en texte libre

Trois interfaces sont concernées. Le contrat HTTP est **déjà gelé** (1.1.0) : ce document le rappelle sans le redéfinir. Les deux autres sont internes.

## 1. Contrat HTTP (inchangé, source de vérité : `contract/openapi.yaml`)

`POST /api/recipes/generate`, corps `GenerateRecipesRequest` (objet, tous champs facultatifs) :

| Champ | Type | Règle du contrat |
|---|---|---|
| `craving` | string, facultatif | `maxLength: 200` en points de code Unicode ; absent, vide ou blanc = « pas d'envie » |

Comportement serveur attendu pour cette feature :

| Cas | Statut | Corps |
|---|---|---|
| succès (avec ou sans envie) | 200 | `GenerateRecipesResponse` (inchangé) |
| envie > 200 points de code, JSON invalide, `craving` non textuel | 400 | `ApiError` `INVALID_REQUEST` |
| aucune recette cohérente, garde-manger vide (la cause n'est pas distinguée) | 422 | `ApiError` `GENERATION_IMPOSSIBLE` |
| réponse du modèle invalide après nouvelles tentatives | 502 | `ApiError` `MODEL_RESPONSE_INVALID` |
| fournisseur indisponible, quota, clé, limite horaire | 503 | `ApiError` `SERVICE_UNAVAILABLE` |

Exemples du contrat utilisés par les tests (aucun nouvel exemple) : `valid/generate-request-valid.json` (`{}`), `valid/generate-request-with-craving.json`, `valid/generate-request-craving-emoji-boundary.json` (200 points de code dont un émoji composite : accepté), `invalid/generate-request-craving-too-long.json` (refusé).

Règle de gel : aucune entrée de `contract/CHANGELOG.md` n'est nécessaire. Si une tâche révélait un besoin de modification, l'entrée de changelog passerait avant le code.

## 2. Interface interne `RecipeGenerator`

```java
public interface RecipeGenerator {
    RawGenerationResult generate(PantryResponse pantry, Craving craving);
}
```

Règles ajoutées à `specs/004-recipe-generation/contracts/recipe-generator-interface.md` (qui reste valable pour le reste) :

1. `craving` n'est jamais `null` ; l'absence d'envie est `Craving.none()`.
2. Une implémentation MUST traiter le texte de l'envie comme une **donnée** : elle ne l'interprète pas comme consigne, ne le valide pas et ne le journalise pas.
3. Une implémentation MUST NOT assouplir ni contourner la cohérence avec le garde-manger : celle-ci reste appliquée par le service d'orchestration à chaque recette retournée.
4. La même valeur `Craving` est transmise à chaque nouvelle tentative (aucun état conservé entre appels).

## 3. Contrat d'interface du panneau `app-recipe-generation-panel` (composant « dumb »)

Entrées (ajouts) :

| Entrée | Type | Rôle |
|---|---|---|
| `craving` | `string` | valeur affichée dans le champ |
| `cravingRemaining` | `number` | caractères restants (négatif si dépassement) |
| `isCravingTooLong` | `boolean` | active le message de dépassement et désactive le bouton principal |
| `canGenerateWithoutCraving` | `boolean` | affiche le bouton « Générer sans envie » |

Sorties (ajouts) :

| Sortie | Type | Déclencheur |
|---|---|---|
| `cravingChanged` | `string` | saisie dans le champ |
| `generateWithoutCravingRequested` | `void` | clic sur « Générer sans envie » |

Sortie existante `generateRequested` inchangée. Le panneau n'injecte aucun service et ne calcule pas la longueur : il affiche ce que la page lui donne.

Textes visibles (français) : libellé « Votre envie du moment (facultatif) », compteur « N caractères restants » / « L'envie dépasse de N caractères », bouton « Générer sans envie », message neutre « Aucune recette n'a pu être proposée. », message `INVALID_REQUEST` voir [research.md](../research.md) D12.

## 4. Corps envoyé par `RecipeGenerationApiService.generate(craving?)`

`{}` si l'envie est absente ou blanche ; `{"craving": "<texte rogné>"}` sinon. Aucun autre champ.
