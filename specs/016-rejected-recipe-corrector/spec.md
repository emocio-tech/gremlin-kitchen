# Feature Specification: Correcteur de recettes rejetées

**Feature Branch**: `016-rejected-recipe-corrector`

**Created**: 2026-11-27

**Status**: Draft

**Input**: User description: « L'objectif de cette application est de générer des recettes à base de contraintes (sur le contenu des recettes, et sur les allergènes déclarés par l'utilisateur.ice). Le workflow actuel prévoit un appel à un LLM pour générer les recettes, et l'API rejette les recettes invalides selon plusieurs critères (ingrédients indisponibles nécessaires, ingrédient interdit par les allergies détecté…). L'objectif ici est de proposer un ajout dans le workflow : avoir le LLM actuel (dit "le générateur") qui envoie les recettes, on récupère celles qui sont invalides, et on envoie à un LLM plus performant (dit "le correcteur") les recettes invalides et pourquoi elles ont été rejetées pour qu'elles soient corrigées. »

**Source de vérité** : cette spec reprend à l'identique la spec et les décisions validées le 2026-11-27 dans `docs/sdd/016-rejected-recipe-corrector/` (`spec-by-analyst.md`, `decisions-by-sdd.md`, références `Dn`).

## Clarifications

### Session 2026-11-27

- Feature distincte de `specs/014-llm-guardrails` (retour correctif au même modèle), qui reste inchangée (D1).
- Le correcteur intervient dès qu'au moins une recette est rejetée et qu'il y a moins de `recipesPerRequest` recettes valides ; sinon il n'est pas appelé (D3).
- Toutes les raisons de rejet sont concernées : structure, ingrédient indisponible, quantité insuffisante, unité incompatible, allergène (D4).
- Revalidation complète des recettes corrigées ; encore invalide = écartée, sans nouvelle passe (D5) ; une seule passe par demande (D6).
- Échec du correcteur : on garde les recettes valides d'origine, sinon `GENERATION_IMPOSSIBLE`, aucun nouveau code d'erreur (D7).
- Modèle `claude-haiku-4-5-20251001` pour le moment, configurable comme `nova-2-lite` (D8).
- Une demande = une génération pour le plafond, correcteur inclus (D9) ; aucune indication utilisatrice, contrat inchangé (D10).
- Modifications minimales, même recette (D11) ; interface `RecipeCorrector` distincte de `RecipeGenerator` (D12) ; retour structuré (D13).
- Logs sans contenu de recette ni d'envie (D14) ; périmètre exclu et réconciliation avec 014 à plus tard (D15) ; tests unitaires avec mock et ordre des recettes (D16).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Récupérer des recettes rejetées grâce au correcteur (Priority: P1)

Quand le générateur produit des recettes que l'API rejette (structure, ingrédient indisponible, quantité insuffisante, unité incompatible, allergène) et qu'il manque des recettes valides, les recettes rejetées sont envoyées à un LLM plus performant (le correcteur) avec la raison de leur rejet, puis, une fois corrigées et revalidées, proposées avec les recettes valides d'origine.

**Why this priority**: c'est la demande d'origine ; aujourd'hui les recettes rejetées sont perdues et la demande peut aboutir à `GENERATION_IMPOSSIBLE` ou à moins de recettes que prévu.

**Independent Test**: avec `RecipeCorrector` mocké, simuler des recettes rejetées par le générateur et vérifier que le correcteur les reçoit avec leur raison, que les recettes corrigées sont revalidées et que la réponse contient les valides d'origine puis les corrigées.

**Acceptance Scenarios**:

1. **Given** au moins une recette rejetée et moins de `recipesPerRequest` recettes valides, **When** la génération a lieu, **Then** le correcteur reçoit pour chaque recette rejetée la recette, la raison du rejet, la valeur fautive (ingrédient ou allergène), le garde-manger et les allergènes déclarés (D13).
2. **Given** des recettes corrigées renvoyées par le correcteur, **When** elles sont reçues, **Then** elles repassent par tous les contrôles (structure, allergène, stock) et celles encore invalides sont écartées (D5).
3. **Given** des recettes valides d'origine et des recettes corrigées valides, **When** la réponse est composée, **Then** les valides d'origine précèdent les corrigées, dans la limite de `recipesPerRequest` (D16).
4. **Given** une recette rejetée, **When** le correcteur la corrige, **Then** il ne fait que des modifications minimales sur la même recette (D11).

---

### User Story 2 - Aucune régression quand le correcteur n'est pas utile ou échoue (Priority: P2)

Le correcteur n'est appelé que si nécessaire, une seule fois par demande, sans consommer de plafond supplémentaire ; s'il échoue, la demande se comporte comme aujourd'hui.

**Why this priority**: le correcteur est un bonus et ne doit pas dégrader le comportement existant ni le budget du proxy partagé.

**Independent Test**: avec `RecipeCorrector` mocké, vérifier le non-appel quand assez de recettes valides existent, l'appel unique, le comptage du plafond, et le comportement en cas d'échec.

**Acceptance Scenarios**:

1. **Given** au moins `recipesPerRequest` recettes valides, **When** la génération a lieu, **Then** le correcteur n'est pas appelé (D3).
2. **Given** un correcteur qui échoue (timeout, erreur fournisseur, quota, JSON illisible), **When** des recettes valides d'origine existent, **Then** elles sont renvoyées ; **When** il n'y en a aucune, **Then** la réponse est `GENERATION_IMPOSSIBLE`, sans nouveau code d'erreur (D7).
3. **Given** une demande avec correction, **When** le plafond de générations est évalué, **Then** elle compte pour une seule génération (D9).
4. **Given** une demande, **When** elle est traitée, **Then** le correcteur est appelé au plus une fois (D6).

---

### User Story 3 - Contrat inchangé et traçabilité sans fuite de données (Priority: P3)

L'utilisatrice ne voit aucune différence de contrat ; l'équipe peut mesurer l'usage du correcteur par des logs sans contenu de recette ni d'envie.

**Why this priority**: évite un changement de contrat et de front, tout en gardant la traçabilité.

**Independent Test**: vérifier que la réponse HTTP reste conforme au contrat 1.1.0 sans avis ni champ lié à la correction, et que les logs ne contiennent ni recette ni envie.

**Acceptance Scenarios**:

1. **Given** une demande avec correction, **When** la réponse est renvoyée, **Then** sa forme est identique au contrat 1.1.0, sans avis ni champ lié à la correction (D10).
2. **Given** une demande où le correcteur est appelé, **When** le log est écrit, **Then** il contient le modèle, le nombre de recettes envoyées, les raisons de rejet, le nombre de recettes récupérées et la cause technique en cas d'échec, sans contenu de recette ni d'envie (D14).

---

### Edge Cases

- Échec du correcteur avec zéro recette valide d'origine : `GENERATION_IMPOSSIBLE` comme aujourd'hui (D7).
- Recette corrigée encore invalide : écartée, pas de nouvelle passe (D5, D6).
- Plus de recettes valides (originales + corrigées) que `recipesPerRequest` : plafond respecté, originales d'abord (D16).
- Rejet pour structure : le retour au correcteur est moins précis, `validateStructure` n'indiquant pas le champ fautif (D4).

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Le système MUST conserver une recette rejetée avec sa raison de rejet (dont la raison allergène, à ajouter) et la valeur fautive, au lieu de l'abandonner (D4, D13).
- **FR-002**: Le système MUST transmettre au correcteur, pour chaque recette rejetée, la recette, la raison, la valeur fautive, le garde-manger et les allergènes déclarés (D13).
- **FR-003**: Le correcteur MUST être un modèle configurable, distinct du générateur, derrière une interface `RecipeCorrector` distincte de `RecipeGenerator` (D8, D12).
- **FR-004**: Le système MUST appeler le correcteur si et seulement si au moins une recette est rejetée et qu'il y a moins de `recipesPerRequest` recettes valides (D3).
- **FR-005**: Le système MUST revalider les recettes corrigées par tous les contrôles (structure, allergène, stock) (D5).
- **FR-006**: Le système MUST écarter une recette corrigée encore invalide, sans nouvelle passe (D5).
- **FR-007**: Le système MUST appeler le correcteur au plus une fois par demande (D6).
- **FR-008**: En cas d'échec du correcteur, le système MUST renvoyer les recettes valides d'origine, ou `GENERATION_IMPOSSIBLE` s'il n'y en a aucune, sans nouveau code d'erreur (D7).
- **FR-009**: Une demande avec correction MUST compter pour une seule génération dans le plafond (D9).
- **FR-010**: La réponse HTTP MUST rester conforme au contrat 1.1.0, sans avis ni champ de correction (D10).
- **FR-011**: Le système MUST journaliser, par demande où le correcteur est appelé : modèle, nombre de recettes envoyées, raisons de rejet, nombre de recettes récupérées, cause technique en cas d'échec ; il MUST NOT journaliser de contenu de recette ni d'envie (D14).
- **FR-012**: Le correcteur MUST être instruit de ne faire que des modifications minimales sur la même recette (D11).
- **FR-013**: Les recettes originales valides MUST précéder les recettes corrigées dans la réponse, dans la limite de `recipesPerRequest` (D16).
- **FR-014**: Les tests MUST utiliser un mock de `RecipeCorrector`, jamais le vrai LLM (D16).

### Key Entities *(include if feature involves data)*

- **Recette rejetée** : recette du générateur écartée par les contrôles, conservée avec sa raison de rejet et la valeur fautive.
- **Raison de rejet** : structure, ingrédient indisponible, quantité insuffisante, unité incompatible, allergène (à ajouter).
- **Recette corrigée** : sortie du correcteur, au même format que celle du générateur, revalidée avant d'être proposée.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Chaque critère d'acceptation CA1 à CA13 de `docs/sdd/016-rejected-recipe-corrector/spec-by-analyst.md` est couvert par au moins un test unitaire (CT1 à CT13).
- **SC-002**: La suite de tests backend existante reste verte (non-régression).
- **SC-003**: Aucun appel au vrai LLM dans les tests.

## Assumptions

- Hors périmètre : front et contrat d'API (D10) ; modification des specs 014 et 012 ; changement du générateur ou de son modèle ; réconciliation avec 014 (décision future) (D1, D15).
- Le coût du modèle correcteur n'est pas vérifié ; le budget du proxy est partagé et un rate limit a déjà été atteint.
- Le contrôle allergène ne regarde aujourd'hui que les noms d'ingrédients, pas les étapes.
- Nom exact de la propriété de configuration du modèle correcteur : laissé au plan (D8).
