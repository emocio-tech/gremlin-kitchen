# Contrat : interface `RecipeCorrector`

Contrat interne (le contrat HTTP `contract/openapi.yaml` v1.1.0 est inchangé, D10). Calqué sur `RecipeGenerator` (`specs/004-recipe-generation/contracts/recipe-generator-interface.md`).

## Signature

```java
public interface RecipeCorrector {
    RawCorrectionResult correct(List<RejectedRecipe> rejectedRecipes,
                                PantryResponse pantry,
                                GenerationContext context);
}
```

## Entrées

- `rejectedRecipes` : une ou plusieurs recettes rejetées, chacune avec sa raison et sa valeur fautive (D13).
- `pantry` : le garde-manger utilisé pour la génération.
- `context` : allergènes déclarés (et envie, jamais journalisée).

## Sorties

- `Success` : recettes corrigées au même format que le générateur, à revalider par l'appelant ; l'implémentation ne valide rien elle-même (comme `RecipeGenerator`).
- `Failure` : cause fournisseur (`ProviderErrorCause`) et détail technique journalisé seulement ; l'appelant dégrade selon D7.

## Garanties demandées au correcteur

- Modifications minimales, même recette (D11).
- Un seul appel par demande (D6) : c'est l'appelant, `GenerationService`, qui le garantit.

## Tests

Les tests de service utilisent un mock de `RecipeCorrector` (Mockito), jamais le vrai LLM (constitution II, FR-014).
