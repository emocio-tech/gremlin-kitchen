# Plan — Refactor de la feature 004 (génération de recettes) vers l'architecture MVC par couche

Spec de référence : `specs/004-recipe-generation/spec.md` (exigences fonctionnelles inchangées —
ce plan ne touche qu'à l'organisation des packages et à la documentation d'architecture, jamais au
comportement).

## Contexte

Le code livré pour la feature 004 vit entièrement dans un package vertical
`com.gremlinkitchen.backend.generation` (et ses sous-packages `generation.model`, `generation.spi`,
`generation.llmproxy`), en violation de la règle d'architecture du projet (`CLAUDE.md`, section
« Back, architecture MVC par couche ») : **un package par couche, partagé par toutes les
fonctionnalités** — `controller/`, `service/`, `repository/`, `model/`, `dto/` — et jamais un
package par fonctionnalité qui duplique ces couches.

Toutes les autres features (001 à 003) respectent déjà cette règle. Ce plan déplace uniquement les
fichiers de la feature 004 dans les bons packages, met à jour les imports et les visibilités
(Effective Java item 15 : ne rendre `public` que ce qui traverse une frontière de package), sans
changer une seule ligne de logique métier.

## Global Constraints

- Aucun changement de comportement : chaque test existant doit continuer à vérifier exactement ce
  qu'il vérifiait avant, seul son package et ses imports changent. Ne pas renommer de méthode, ne
  pas changer de signature, ne pas changer un message ou une valeur.
- Ne JAMAIS recréer un sous-package par fonctionnalité (pas de `service.generation`, pas de
  `model.generation`, etc.). Les classes de la feature 004 rejoignent directement `controller/`,
  `service/`, `model/`, au même niveau que celles des features 001-003.
- Garder les visibilités au niveau le plus restrictif possible qui compile : package-private quand
  la classe n'est utilisée que par Spring (contrôleurs) ou uniquement au sein de sa nouvelle couche
  ; `public` seulement quand une autre couche (ou les tests, qui sont dans le même package miroir)
  en a besoin.
- Les tests suivent exactement le même déplacement de package que leur classe testée (déjà la
  convention du dépôt : les tests miroitent le découpage en couches).
- Build de référence à faire passer après CHAQUE tâche touchant le code (depuis `backend/`) :
  `./mvnw clean test`. Ne pas considérer une tâche terminée tant que cette commande échoue.
- Ne commiter que si l'utilisateur le demande explicitement (répété ici car cette règle est dans le
  `CLAUDE.md` du projet) — dans ce workflow, les agents implémenteurs committent leurs tâches
  (comportement normal de `subagent-driven-development`), mais aucun push, aucune PR.

## Task 1 — Déplacer le code backend de la feature 004 dans les couches partagées

### Mapping exact des fichiers (source -> destination, nouveau package)

Code principal (`backend/src/main/java/com/gremlinkitchen/backend/`) :

| Source | Destination | Nouveau package |
|---|---|---|
| `generation/GenerationController.java` | `controller/GenerationController.java` | `com.gremlinkitchen.backend.controller` |
| `generation/GenerationConfiguration.java` | `service/GenerationConfiguration.java` | `com.gremlinkitchen.backend.service` |
| `generation/GenerationProperties.java` | `service/GenerationProperties.java` | `com.gremlinkitchen.backend.service` |
| `generation/GenerationService.java` | `service/GenerationService.java` | `com.gremlinkitchen.backend.service` |
| `generation/PantryConsistencyChecker.java` | `service/PantryConsistencyChecker.java` | `com.gremlinkitchen.backend.service` |
| `generation/PantryReaderAdapter.java` | `service/PantryReaderAdapter.java` | `com.gremlinkitchen.backend.service` |
| `generation/ProviderKeyValidator.java` | `service/ProviderKeyValidator.java` | `com.gremlinkitchen.backend.service` |
| `generation/RecipeResponseValidator.java` | `service/RecipeResponseValidator.java` | `com.gremlinkitchen.backend.service` |
| `generation/llmproxy/LlmProxyRecipeGenerator.java` | `service/LlmProxyRecipeGenerator.java` | `com.gremlinkitchen.backend.service` |
| `generation/spi/PantryReader.java` | `service/PantryReader.java` | `com.gremlinkitchen.backend.service` |
| `generation/spi/RecipeGenerator.java` | `service/RecipeGenerator.java` | `com.gremlinkitchen.backend.service` |
| `generation/GenerationError.java` | `model/GenerationError.java` | `com.gremlinkitchen.backend.model` |
| `generation/GenerationOutcome.java` | `model/GenerationOutcome.java` | `com.gremlinkitchen.backend.model` |
| `generation/model/RawRecipe.java` | `model/RawRecipe.java` | `com.gremlinkitchen.backend.model` |
| `generation/model/RecipeIngredient.java` | `model/RecipeIngredient.java` | `com.gremlinkitchen.backend.model` |
| `generation/model/RecipeValidationResult.java` | `model/RecipeValidationResult.java` | `com.gremlinkitchen.backend.model` |
| `generation/spi/ProviderErrorCause.java` | `model/ProviderErrorCause.java` | `com.gremlinkitchen.backend.model` |
| `generation/spi/RawGenerationResult.java` | `model/RawGenerationResult.java` | `com.gremlinkitchen.backend.model` |

Tests (`backend/src/test/java/com/gremlinkitchen/backend/`) :

| Source | Destination | Nouveau package |
|---|---|---|
| `generation/GenerationControllerContractTest.java` | `controller/GenerationControllerContractTest.java` | `com.gremlinkitchen.backend.controller` |
| `generation/GenerationServiceTest.java` | `service/GenerationServiceTest.java` | `com.gremlinkitchen.backend.service` |
| `generation/PantryConsistencyCheckerTest.java` | `service/PantryConsistencyCheckerTest.java` | `com.gremlinkitchen.backend.service` |
| `generation/ProviderKeyValidatorTest.java` | `service/ProviderKeyValidatorTest.java` | `com.gremlinkitchen.backend.service` |
| `generation/RecipeResponseValidatorTest.java` | `service/RecipeResponseValidatorTest.java` | `com.gremlinkitchen.backend.service` |
| `generation/llmproxy/LlmProxyRecipeGeneratorTest.java` | `service/LlmProxyRecipeGeneratorTest.java` | `com.gremlinkitchen.backend.service` |
| `generation/ContractConformanceTest.java` | `model/RecipeContractConformanceTest.java` | `com.gremlinkitchen.backend.model` |

Après le déplacement, les packages `generation`, `generation.model`, `generation.spi`,
`generation.llmproxy` (main ET test) doivent être entièrement vides et supprimés.

### Détail par fichier

1. **`controller/GenerationController.java`** : package → `controller`. Reste `class`
   package-private (comme `PantryController`/`HealthController`). Imports à ajuster :
   `com.gremlinkitchen.backend.service.GenerationService` (au lieu d'implicite même-package),
   `com.gremlinkitchen.backend.model.GenerationOutcome` pour le `switch` sur
   `GenerationOutcome.Success`/`GenerationOutcome.Failure`. `dto.ApiErrorResponse` et
   `dto.GenerateRecipesResponse` restent inchangés (déjà dans `dto`).

2. **`service/GenerationConfiguration.java`** : package → `service`. Supprimer les imports
   `com.gremlinkitchen.backend.generation.llmproxy.LlmProxyRecipeGenerator` et
   `com.gremlinkitchen.backend.generation.spi.RecipeGenerator` (les deux classes sont maintenant
   dans le même package `service`, donc plus besoin d'import — mais garder le Javadoc qui les
   référence, adapté au nouveau nom simple).

3. **`service/GenerationProperties.java`** : package → `service` uniquement, aucun autre
   changement (record sans dépendance externe au package `generation`).

4. **`service/GenerationService.java`** : package → `service`. Les imports
   `com.gremlinkitchen.backend.generation.model.RawRecipe` et
   `...generation.model.RecipeValidationResult` deviennent
   `com.gremlinkitchen.backend.model.RawRecipe` / `...model.RecipeValidationResult`. Les imports
   `com.gremlinkitchen.backend.generation.spi.PantryReader`, `...spi.ProviderErrorCause`,
   `...spi.RawGenerationResult`, `...spi.RecipeGenerator` : `PantryReader` et `RecipeGenerator`
   rejoignent le même package `service` (plus d'import nécessaire) ; `ProviderErrorCause` et
   `RawGenerationResult` rejoignent `model` (import à mettre à jour vers
   `com.gremlinkitchen.backend.model.ProviderErrorCause` / `...model.RawGenerationResult`).
   `GenerationOutcome`, `GenerationError` sont désormais dans `model` : ajouter les imports
   correspondants (actuellement implicites car même package que `GenerationOutcome.java` et
   `GenerationError.java` dans `generation/`).

5. **`service/PantryConsistencyChecker.java`** : package → `service`. Imports
   `generation.model.RawRecipe`, `...model.RecipeIngredient`, `...model.RecipeValidationResult`
   (+ `RecipeValidationResult.RejectionReason`) → `com.gremlinkitchen.backend.model.*`. L'import
   `com.gremlinkitchen.backend.model.Unit` ne change pas (déjà dans `model`). `GenerationProperties`
   devient même-package (plus d'import).

6. **`service/PantryReaderAdapter.java`** : package → `service`. Rester `class` package-private.
   Import `com.gremlinkitchen.backend.generation.spi.PantryReader` → supprimé (même package
   désormais). `com.gremlinkitchen.backend.service.PantryService` devient même-package (supprimer
   l'import, PantryService est déjà dans `service/`).

7. **`service/ProviderKeyValidator.java`** : package → `service` uniquement, aucun autre
   changement.

8. **`service/RecipeResponseValidator.java`** : package → `service`. Imports
   `generation.model.RawRecipe`, `...model.RecipeIngredient`, `...model.RecipeValidationResult` (+
   `RejectionReason`) → `com.gremlinkitchen.backend.model.*`.

9. **`service/LlmProxyRecipeGenerator.java`** (déplacé depuis `generation/llmproxy/`) : package →
   `service`. La classe passe de `public final class` à **package-private `final class`** (elle
   n'est plus utilisée que par `GenerationConfiguration`, dans le même package désormais — item 15
   Effective Java). Imports : `generation.GenerationProperties` → supprimé (même package) ;
   `generation.model.RawRecipe` → `com.gremlinkitchen.backend.model.RawRecipe` ; `generation.spi.*`
   (`ProviderErrorCause`, `RawGenerationResult`) → `com.gremlinkitchen.backend.model.*` ;
   `generation.spi.RecipeGenerator` → supprimé (même package, l'implémentation `implements
   RecipeGenerator` reste). Le record imbriqué `GeneratedRecipes` ne change pas.

10. **`service/PantryReader.java`** (déplacé depuis `generation/spi/`) : package → `service`.
    Interface publique (implémentée par `PantryReaderAdapter`, référencée par `GenerationService` —
    les deux dans le même package désormais, mais garder `public` : c'est un port destiné à être
    implémentable par d'autres classes à l'avenir). Import `dto.PantryResponse` inchangé.

11. **`service/RecipeGenerator.java`** (déplacé depuis `generation/spi/`) : package → `service`.
    Reste `public interface` (implémentée par `LlmProxyRecipeGenerator`, consommée par
    `GenerationService`/`GenerationConfiguration`, c'est le port LLM que la constitution impose de
    garder remplaçable). Import `dto.PantryResponse` inchangé. Mettre à jour le Javadoc qui
    mentionne « feature 002 » si besoin (inchangé sinon).

12. **`model/GenerationError.java`**, **`model/GenerationOutcome.java`** : package → `model`
    uniquement. `GenerationOutcome` référence `RawRecipe`, qui rejoint le même package `model` :
    supprimer l'import `com.gremlinkitchen.backend.generation.model.RawRecipe`.

13. **`model/RawRecipe.java`**, **`model/RecipeIngredient.java`**, **`model/RecipeValidationResult.java`** :
    package → `model` uniquement. Le Javadoc de `RawRecipe` référence
    `com.gremlinkitchen.backend.generation.spi.RecipeGenerator` : mettre à jour vers
    `com.gremlinkitchen.backend.service.RecipeGenerator`.

14. **`model/ProviderErrorCause.java`**, **`model/RawGenerationResult.java`** : package → `model`.
    `RawGenerationResult` référence `RawRecipe`, même package désormais (supprimer l'import).
    Javadoc de `RawGenerationResult` qui référence `RecipeGenerator#generate` : mettre à jour le
    chemin vers `com.gremlinkitchen.backend.service.RecipeGenerator`.

### Tests — ajustements spécifiques

- **`controller/GenerationControllerContractTest.java`** : package → `controller`. Ajouter les
  imports `com.gremlinkitchen.backend.service.GenerationService`,
  `com.gremlinkitchen.backend.model.GenerationOutcome`, `com.gremlinkitchen.backend.model.GenerationError`
  (utilisés sans import aujourd'hui car même package que les classes testées). Les imports
  `generation.model.RawRecipe`/`RecipeIngredient` → `model.RawRecipe`/`model.RecipeIngredient`.
  `@WebMvcTest(GenerationController.class)` reste identique une fois l'import du contrôleur réglé
  par le nouveau package.

- **`service/GenerationServiceTest.java`** : package → `service`. Imports `generation.model.*` →
  `model.*`. Import `generation.spi.PantryReader` → supprimé (même package). Vérifier s'il importe
  aussi `ProviderErrorCause`/`RawGenerationResult`/`RecipeGenerator` depuis `generation.spi` : les
  deux premiers → `model.*`, le dernier → supprimé (même package). `GenerationOutcome`/
  `GenerationError` deviennent même-package avec le service testé : ajouter les imports depuis
  `model`.

- **`service/PantryConsistencyCheckerTest.java`**, **`service/RecipeResponseValidatorTest.java`** :
  package → `service`. Imports `generation.model.*` → `model.*`.

- **`service/ProviderKeyValidatorTest.java`** : package → `service` uniquement.

- **`service/LlmProxyRecipeGeneratorTest.java`** (déplacé depuis `generation/llmproxy/`) : package →
  `service`. Import `generation.GenerationProperties` → supprimé (même package). Imports
  `generation.spi.*` → `model.*` pour `ProviderErrorCause`/`RawGenerationResult`, supprimé pour
  `RecipeGenerator` (même package, sauf si le test type explicitement `RecipeGenerator` en variable
  — dans ce cas garder un import simple vers `com.gremlinkitchen.backend.service.RecipeGenerator`
  si nécessaire pour la lisibilité, sinon l'omettre puisque même package suffit).

- **`model/RecipeContractConformanceTest.java`** (renommé depuis `ContractConformanceTest.java`,
  déplacé depuis `generation/`) : package → `model`. Import `contract.ContractSchemas` inchangé.
  Imports `generation.model.RawRecipe`/`RecipeValidationResult` → supprimés (même package
  `model` désormais). Garder le même nom de classe interne au Javadoc si besoin, seul le nom de
  fichier/classe publique change en `RecipeContractConformanceTest`.

### Critères d'acceptation

- Le package `com.gremlinkitchen.backend.generation` (et ses sous-packages) n'existe plus, ni dans
  `src/main/java` ni dans `src/test/java`.
- `./mvnw clean test` (depuis `backend/`) passe intégralement, y compris
  `./mvnw test -Dtest=ContractExamplesTest` et le test de conformité renommé
  `RecipeContractConformanceTest`.
- `git mv` (ou déplacement équivalent) est utilisé quand c'est commode pour préserver l'historique
  Git des fichiers ; sinon un déplacement simple (nouveau fichier + suppression de l'ancien) est
  acceptable.
- Aucune classe ne reste `public` sans qu'une autre couche ou un test dans un autre package en ait
  besoin (vérifier en particulier `LlmProxyRecipeGenerator`, qui doit redevenir package-private).

## Task 2 — Documenter la contrainte d'architecture MVC pour les prochains développeurs

Cette tâche est indépendante de la Task 1 (fichiers différents, aucune dépendance de compilation) et
peut être exécutée par un agent qui n'a pas besoin d'attendre la fin de la Task 1.

### Fichier 1 : `CLAUDE.md` à la racine du dépôt (`C:\Users\Maki\Desktop\Formation IA Sparks\gremlin-kitchen\CLAUDE.md`)

Dans la section « ### Back (Java / Spring Boot), architecture MVC par couche », juste après la
liste à puces des packages (`controller/`, `service/`, `repository/`, `model/`, `dto/`, « Ne rendre
`public`… »), ajouter un paragraphe (pas une nouvelle section, pour rester dans le même bloc que les
règles qu'il complète) :

> **Règle impérative, à ne jamais contourner** : chaque nouvelle fonctionnalité rejoint les couches
> partagées existantes (`controller/`, `service/`, `repository/`, `model/`, `dto/`). Il est
> **interdit** de créer un package dédié à une fonctionnalité qui duplique ces couches (par exemple
> `nomdelafeature/`, `nomdelafeature/model`, `nomdelafeature/service`…) : c'est une violation de
> l'architecture MVC par couche de ce projet, même si cela isole mieux une fonctionnalité en
> apparence. Avant d'ouvrir une pull request ou de considérer une tâche terminée, vérifier qu'aucune
> classe n'a été ajoutée en dehors de ces cinq packages.

Dans la section « ### Front (Angular) », juste après la puce « **Architecture modulaire** » (ou à la
fin de la liste à puces, selon ce qui s'intègre le mieux sans casser la numérotation/structure
Markdown existante), ajouter un paragraphe équivalent côté front :

> **Règle impérative, à ne jamais contourner** : respecter strictement le découpage
> `core/` / `shared/` / `features/<feature>/` décrit ci-dessus pour toute nouvelle fonctionnalité.
> Ne pas mélanger logique métier et rendu dans un composant (les composants restent « dumb », la
> logique vit dans les services), ne pas créer de service d'état en dehors de la feature qu'il sert
> sans raison documentée, et ne pas importer une feature directement dans une autre pour contourner
> le lazy loading. Avant d'ouvrir une pull request ou de considérer une tâche terminée, vérifier que
> l'arborescence créée respecte cette organisation.

### Fichier 2 : `backend/CLAUDE.md` ou `frontend/CLAUDE.md`

Vérifier d'abord avec `Glob` si de tels fichiers existent (`backend/CLAUDE.md`,
`frontend/CLAUDE.md`). S'ils existent, ajouter la contrainte correspondante (back ou front) au bon
endroit de ces fichiers aussi, avec la même formulation que ci-dessus adaptée au contexte local.
S'ils n'existent pas, ne rien créer : le `CLAUDE.md` racine suffit (ne pas introduire de nouveaux
fichiers de config non demandés).

### Critères d'acceptation

- `CLAUDE.md` racine contient les deux nouveaux paragraphes, chacun dans la section pertinente
  (back et front), sans dupliquer ou contredire le contenu existant, sans casser le formatage
  Markdown environnant.
- Si des `CLAUDE.md` par sous-projet existent, ils portent la même contrainte ; sinon, aucun fichier
  n'est créé.
- Aucun changement de code, uniquement de la documentation.
