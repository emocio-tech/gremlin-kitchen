# Contrat interne : interface `RecipeGenerator`

Ce document décrit l'interface Java que toute implémentation d'accès à un modèle de langage doit
respecter (principe II de la constitution : « LLM derrière une interface »). Ce n'est pas le
contrat HTTP back/front (celui-ci relève de la feature 002) : c'est le contrat entre le service
d'orchestration de la génération et le composant qui parle au fournisseur réel.

## Signature

```java
package com.gremlinkitchen.backend.service;

public interface RecipeGenerator {
    RawGenerationResult generate(Pantry pantry, Craving craving);
}
```

- `Pantry` : le garde-manger tel qu'exposé par la feature 003 (liste d'ingrédients nom/quantité/
  unité). En entrée uniquement, jamais modifié par le générateur.
- `Craving` (ajouté par la feature 008, `model/Craving`) : envie du moment en texte libre, valeur
  immuable ; l'absence d'envie est `Craving.none()`.
- `RawGenerationResult` : union (classe scellée Java) entre un succès et un échec technique.

```java
public sealed interface RawGenerationResult {

    record Success(List<RawRecipe> recipes) implements RawGenerationResult {}

    record Failure(ProviderErrorCause cause, String technicalDetail)
        implements RawGenerationResult {}
}

public enum ProviderErrorCause {
    INVALID_KEY, QUOTA_EXCEEDED, UNAVAILABLE, TIMEOUT
}
```

- `RawRecipe` : structure brute, potentiellement incomplète ou invalide (voir data-model.md,
  section « Recette candidate ») — l'implémentation ne doit **pas** filtrer ou valider elle-même ;
  c'est le rôle du service d'orchestration (responsabilité unique, SOLID).
- `technicalDetail` : réservé aux journaux (jamais renvoyé à l'interface, jamais une clé).

## Règles

1. Une implémentation **MUST** renvoyer `Failure` plutôt que de laisser une exception technique
   (réseau, désérialisation) remonter telle quelle : elle traduit toute erreur bas niveau du
   fournisseur vers l'une des quatre causes de `ProviderErrorCause`.
2. Une implémentation **MUST NOT** valider la cohérence avec le garde-manger ni rejeter de recette
   elle-même : cela reste dans le service d'orchestration, commun à tous les générateurs.
3. Une implémentation **MUST NOT** avoir connaissance du contrat HTTP (feature 002) : elle ne
   construit aucune réponse d'erreur destinée à l'interface, uniquement ce type interne.
4. Le service d'orchestration **MUST** pouvoir invoquer plusieurs fois `generate` (nouvelle
   tentative) sans état partagé entre appels côté implémentation (pas d'effet de bord cumulatif).

5. (Feature 008, voir `specs/008-free-text-craving/contracts/craving-contracts.md` §2.)
   `craving` n'est jamais `null` ; l'absence d'envie est `Craving.none()`.
6. Une implémentation **MUST** traiter le texte de l'envie comme une **donnée** : elle ne
   l'interprète pas comme consigne, ne le valide pas et ne le journalise pas.
7. Une implémentation **MUST NOT** assouplir ni contourner la cohérence avec le garde-manger :
   celle-ci reste appliquée par le service d'orchestration à chaque recette retournée.
8. La même valeur `Craving` est transmise à chaque nouvelle tentative (aucun état conservé entre
   appels).

## Implémentations attendues

- `LlmProxyRecipeGenerator` (production) : utilise Spring AI (`spring-ai-openai`) configuré sur
  le proxy LLM interne du projet (AWS App Runner, voir research.md).
- Mocks Mockito de `RecipeGenerator` (tests automatisés) : aucune implémentation de test dans le
  code de production, conformément à l'amendement constitution v2.0.0.
