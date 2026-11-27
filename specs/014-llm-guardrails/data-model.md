# Data Model: Garde-fous de génération autour du LLM

## Nouvelle entité

### `ForbiddenIngredient` (`com.gremlinkitchen.backend.model`)

Ingrédient interdit détecté dans une recette rejetée pour allergène, destiné au retour correctif
transmis au modèle lors d'une relance (FR-001, FR-002).

| Champ            | Type   | Règle                                                                 |
|------------------|--------|------------------------------------------------------------------------|
| `ingredientName` | String | nom tel que renvoyé par le modèle dans la recette rejetée              |
| `allergen`       | String | allergène déclaré qui a provoqué le rejet (FR-010 : un allergène précis par correspondance) |

Immuable (`record`). Jamais exposé à un DTO : vit uniquement entre `GenerationService`,
`AllergenGuard` et `RecipePromptBuilder`.

## Entité étendue

### `GenerationContext` (existant, spec 009)

Ajout d'un champ `List<ForbiddenIngredient> forbiddenIngredients` (défaut : liste vide), au même
titre que `allergens` et `craving` : transmis à chaque appel de `RecipeGenerator.generate`, jamais
muté entre deux relances d'un même essai (seule `GenerationService` construit un nouveau contexte
entre deux essais, avec l'union cumulée — voir plan.md « Cumul des ingrédients interdits »).

Un constructeur de compatibilité `GenerationContext(allergens, craving)` délègue à
`forbiddenIngredients = List.of()`, pour ne pas changer les appels existants (009, 008) qui ne
connaissent pas cette notion.

## Pas de changement de schéma de persistance

Aucune nouvelle table, aucune colonne modifiée : le retour correctif est éphémère (durée d'une seule
requête HTTP), jamais mémorisé (cohérent avec spec.md, clé « Retour correctif » : « éphémère, jamais
exposé à l'utilisatrice »).

## Table de correspondances (donnée, pas de schéma)

Ajout au groupe `[gluten]` de `backend/src/main/resources/allergen-table.txt` (format documenté dans
`specs/009-allergen-rejection/contracts/allergen-table-format.md`, inchangé) :

```text
term: ... | sauce soja
exclude: ... | sauce soja sans gluten
```
