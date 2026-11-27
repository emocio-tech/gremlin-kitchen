# Implementation Plan: Garde-fous de génération autour du LLM

**Branch**: `014-llm-guardrails` | **Date**: 2026-11-27 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/014-llm-guardrails/spec.md`

**Dépend de**: spec 009 (rejet des allergènes), implémentée sur la branche `009-allergen-rejection`
(PR #19, non fusionnée au moment de ce plan). Cette branche de travail (`014-llm-guardrails`) part de
`009-allergen-rejection` plutôt que de `main` : elle ne peut pas être fusionnée avant la 009.

## Summary

Deux ajouts ciblés sur le delta identifié par le benchmark (spec 011, Tour 3), sans réécrire la 009 :

- **Relance avec retour correctif (US1, FR-001 à FR-008)** : dans `GenerationService`, quand un essai
  de génération ne laisse aucune recette sûre parce que **toutes** ont été rejetées pour allergène
  (et qu'il en reste au moins une structurellement valide), le système redemande au modèle en lui
  transmettant les ingrédients interdits détectés, en réutilisant le compteur d'essais existant de la
  spec 004 (`generation.max-attempts`, défaut 3) — aucun second plafond. Si au moins une recette d'un
  essai est sûre, elle est renvoyée sans relance (009, FR-016 inchangé). Le détecteur côté back
  contrôle chaque essai de la même façon, y compris après un retour correctif.
- **Allergènes cachés (US2, FR-009 à FR-012)** : complément de la table de correspondances de la 009
  (`backend/src/main/resources/allergen-table.txt`) : ajout de `sauce soja` comme `term` du groupe
  `[gluten]` (contient du blé) et de l'exclusion `sauce soja sans gluten`. Pur ajout de données,
  aucune modification de code de `AllergenMatcher`/`AllergenTable` (le format le permet déjà).
- **Plafond et journalisation (US3, FR-005, FR-006, FR-015)** : le compteur de la boucle d'essais sert
  pour les deux motifs de relance (réponse invalide, rejet d'allergène) ; une demande compte toujours
  pour une seule génération dans le plafond par période (déjà le cas, aucun changement). Le nombre
  d'essais utilisés par demande est journalisé (niveau INFO, aucune donnée personnelle).
- **Aucun changement de contrat** (FR-013) : le retour correctif est interne à `GenerationContext`,
  jamais exposé au DTO de réponse ; `contracts/README.md` documente ce constat.

## Technical Context

**Language/Version**: Java 25 / Spring Boot 4.1.x (Maven) — back uniquement ; cette feature ne touche
pas le front (Assumptions : « aucun nouvel écran, aucun nouveau message »).

**Primary Dependencies**: aucune nouvelle dépendance. Mêmes briques que la 009 (`RecipeGenerator`,
`AllergenGuard`, `AllergenMatcher`, `GenerationProperties`).

**Storage**: aucun changement (pas de nouvelle table ; le retour correctif est éphémère, en mémoire
pour la durée d'une requête).

**Testing**: JUnit 5 + AssertJ + Mockito, `RecipeGenerator` mocké (constitution principe II, FR-014) ;
le mock doit pouvoir renvoyer des réponses différentes selon l'essai (ex. `Mockito.when(...).thenReturn(a).thenReturn(b)`
ou un stub maison à compteur) pour simuler les scénarios de rattrapage du benchmark.

**Target Platform**: exécution locale uniquement (inchangé).

**Project Type**: web-service (back seul pour cette feature).

**Performance Goals**: au plus `generation.max-attempts` (défaut 3) appels au modèle par demande, comme
aujourd'hui ; aucun nouvel appel réseau hors ceux déjà comptés par la boucle existante.

**Constraints**: contrat gelé (FR-013, aucune entrée `contract/CHANGELOG.md` nécessaire — à
constater, pas à produire) ; MVC par couche (pas de package dédié) ; aucun appel réel au LLM en test
(FR-014) ; aucun second plafond d'essais (Assumptions).

**Scale/Scope**: delta ciblé sur `GenerationService`, `GenerationContext`, `AllergenGuard`,
`RecipePromptBuilder`, `allergen-table.txt` ; aucun autre fichier de la 009 n'est réécrit.

## Constitution Check

*GATE: passe avant Phase 0 ; re-vérifiée après Phase 1.*

- **I. Tranches verticales démontrables** : OK — feature back uniquement, mais démontrable seule (un
  scénario de rattrapage observable via les tests d'intégration de `GenerationService`) ; le contrat
  front/back ne change pas.
- **II. LLM derrière une interface** : OK — `RecipeGenerator` garde la même signature ; le retour
  correctif voyage dans `GenerationContext`, déjà le point d'extension prévu à cet effet. Tests par
  mocks uniquement (FR-014).
- **III. Réponses LLM non fiables, sécurité alimentaire côté back** : c'est l'objet même de cette
  feature — le retour correctif n'est jamais une garantie, le détecteur recontrôle chaque essai
  (FR-003). OK.
- **IV. Tests et spec-driven development** : OK — chaque FR a au moins un test prévu dans tasks.md ;
  chaque ligne ajoutée à `allergen-table.txt` a son cas dans `AllergenMatcherTest` (CLAUDE.md, relue
  par un autre développeur avant livraison).
- **V. Code propre et conventions** : OK — reste dans `service/`, `model/` (pas de nouveau package) ;
  noms en anglais.

Aucune violation → pas de Complexity Tracking.

**Re-check post-design** : inchangé, OK (voir data-model.md, contracts/README.md).

## Project Structure

### Documentation (this feature)

```text
specs/014-llm-guardrails/
├── plan.md                        # ce fichier
├── data-model.md                  # Phase 1 : ForbiddenIngredient, extension de GenerationContext
├── contracts/
│   └── README.md                  # constat : aucun changement de contrat (FR-013)
├── quickstart.md                  # Phase 1 : scénario de validation manuelle
├── checklists/requirements.md     # déjà présent (spec)
└── tasks.md                       # produit par /speckit-tasks
```

Pas de `research.md` séparé : les inconnues techniques sont déjà résolues par le benchmark (spec 011,
cité dans le Contexte du spec.md) et par le code existant de la 009 lu pour ce plan ; les décisions
sont documentées directement ci-dessus et dans data-model.md.

### Source Code (repository root)

```text
backend/src/main/java/com/gremlinkitchen/backend/
├── model/
│   ├── GenerationContext.java        # étendu : forbiddenIngredients (défaut vide), constructeur de compatibilité
│   └── ForbiddenIngredient.java      # nouveau : (ingredientName, allergen), immuable
├── service/
│   ├── GenerationService.java        # étendu : boucle d'essais distingue rejet d'allergène vs réponse
│   │                                  invalide, cumule les ingrédients interdits, journalise le nombre d'essais
│   ├── AllergenGuard.java            # étendu : matchingIngredients(recipe, allergens) -> List<ForbiddenIngredient>
│   └── RecipePromptBuilder.java      # étendu : décrit le retour correctif dans le prompt utilisateur
└── resources/
    └── allergen-table.txt            # [gluten] : + term "sauce soja", + exclude "sauce soja sans gluten"

backend/src/test/java/com/gremlinkitchen/backend/
├── service/
│   ├── GenerationServiceTest.java    # scénarios US1 (rattrapage, échec répété, mixte, sans allergène, retour insuffisant) et US3 (plafond, 1 génération comptée)
│   ├── AllergenGuardTest.java        # matchingIngredients : un ou plusieurs allergènes, pas de mélange
│   ├── AllergenMatcherTest.java      # cas « sauce soja » -> gluten, exclusion « sauce soja sans gluten », non-rejet pour arachide
│   └── RecipePromptBuilderTest.java  # prompt contient le retour correctif quand non vide, absent sinon
```

Aucun nouveau package : tout reste dans les couches `model/` et `service/` déjà en place (CLAUDE.md,
règle impérative MVC par couche).

## Design Decisions (Phase 0, condensé)

- **Où porter le retour correctif ?** Dans `GenerationContext` (déjà le canal entre `GenerationService`
  et `RecipeGenerator`/`RecipePromptBuilder`), plutôt qu'un paramètre supplémentaire sur
  `RecipeGenerator.generate` : évite de changer la signature de l'interface (constitution II) et reste
  cohérent avec la façon dont `allergens`/`craving` y voyagent déjà.
- **Comment distinguer « aucune recette sûre » de « aucune recette du tout » ?** Seul un essai qui
  contient au moins une recette structurellement valide ET dont *toutes* sont rejetées pour allergène
  déclenche le retour correctif. Un essai sans aucune recette structurellement valide relève déjà de
  la relance existante (004, réponse globalement invalide) ; les deux motifs partagent le même
  compteur d'essais (FR-005), jamais cumulés en parallèle.
- **Cumul des ingrédients interdits entre essais** (edge case « même ingrédient rejeté plusieurs
  fois ») : `GenerationService` accumule dans un `Set` ordonné (`LinkedHashSet`) les
  `ForbiddenIngredient` détectés à chaque essai ; le retour correctif de l'essai suivant est l'union,
  jamais seulement le dernier essai.
- **Regroupement par allergène** (edge case « allergènes multiples ») : `ForbiddenIngredient` porte
  l'allergène qui l'a fait matcher (réutilise la forme de `AllergenGuard.DiscardedIngredient`) ;
  `RecipePromptBuilder` groupe le texte du prompt par allergène sans les mélanger.
- **FR-002 (pas de donnée personnelle)** : le retour correctif ne contient que des noms d'ingrédients
  et d'allergènes déjà transmis au modèle par ailleurs (FR-003 de la 009) ; rien côté utilisatrice.
- **Table de correspondances** : complément minimal réclamé par FR-009/FR-010/FR-011 (un seul produit
  caché, `sauce soja` → `gluten`, avec son exclusion) ; la spec documente elle-même que la liste
  n'est pas exhaustive (Edge Cases, Assumptions 009) — pas d'extension au-delà de ce cas démontré par
  le benchmark.

## Complexity Tracking

*Aucune entrée : Constitution Check sans violation.*
