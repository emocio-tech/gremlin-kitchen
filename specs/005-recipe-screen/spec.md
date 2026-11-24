# Feature Specification: Écran de génération de recettes

**Feature Branch**: `005-recipe-screen`

**Created**: 2026-11-23

**Status**: Draft

**Input**: User description: "L'utilisateur obtient des recettes en un clic. Sur la page principale, sous son garde-manger, un bouton « Générer des recettes » lance la génération. Pendant l'attente, un indicateur de chargement est visible et le bouton ne peut pas être utilisé une seconde fois. Une fois la génération terminée, la liste des recettes s'affiche avec, pour chacune, son titre, le nombre de couverts, les temps, les ingrédients avec quantités et les étapes. Si la génération échoue, un message compréhensible s'affiche et l'utilisateur peut réessayer. Relancer la génération remplace la liste précédente."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Générer et lire des recettes en un clic (Priority: P1)

L'utilisateur, sur la page principale, voit son garde-manger puis un bouton « Générer des recettes ». Il clique : après une attente signalée, une liste de recettes s'affiche. Chaque recette montre son titre, le nombre de couverts, le temps de préparation et de cuisson, les ingrédients avec leurs quantités et les étapes.

**Why this priority**: c'est la démonstration du critère de sortie du MVP1 : « un clic produit des recettes cohérentes avec le contenu des placards ».

**Independent Test**: ouvrir la page, cliquer sur le bouton et vérifier l'affichage complet des recettes renvoyées (avec une réponse simulée conforme aux exemples du contrat).*

**Acceptance Scenarios**:

1. **Given** la page principale affichée avec le garde-manger, **When** l'utilisateur clique sur « Générer des recettes », **Then** une liste de recettes s'affiche après la fin de la génération.
2. **Given** une liste de recettes affichée, **When** l'utilisateur lit une recette, **Then** il y voit le titre, le nombre de couverts, le temps de préparation, le temps de cuisson, les ingrédients avec quantités et unités, et les étapes dans l'ordre.
3. **Given** des recettes affichées, **When** l'utilisateur clique de nouveau sur le bouton et que la génération réussit, **Then** la nouvelle liste remplace la précédente.

---

### User Story 2 - Être informé pendant l'attente et ne pas déclencher deux générations (Priority: P1)

Pendant la génération, qui peut durer plusieurs secondes, l'utilisateur voit un indicateur de chargement clair et ne peut pas relancer la génération tant qu'elle n'est pas terminée.

**Why this priority**: la génération par modèle de langage est lente ; sans retour visuel, l'utilisateur croit que l'application est bloquée et clique plusieurs fois.

**Independent Test**: déclencher une génération avec une réponse simulée lente et vérifier la présence de l'indicateur et l'impossibilité de relancer.

**Acceptance Scenarios**:

1. **Given** une génération en cours, **When** l'utilisateur regarde la page, **Then** un indicateur de chargement est visible.
2. **Given** une génération en cours, **When** l'utilisateur tente de cliquer de nouveau, **Then** le bouton est désactivé et aucune seconde génération n'est lancée.
3. **Given** une génération terminée (succès ou échec), **When** l'attente prend fin, **Then** l'indicateur disparaît et le bouton redevient utilisable.

---

### User Story 3 - Comprendre un échec et réessayer (Priority: P2)

Quand la génération échoue (génération impossible, réponse du modèle invalide, service indisponible), l'utilisateur voit un message compréhensible, adapté à la cause, et peut réessayer d'un clic.

**Why this priority**: les échecs sont fréquents avec un modèle de langage ; l'expérience reste acceptable si l'utilisateur sait quoi faire.

**Independent Test**: provoquer chacune des trois erreurs du contrat avec des réponses d'erreur simulées et vérifier le message affiché et la possibilité de réessayer.

**Acceptance Scenarios**:

1. **Given** une génération qui échoue, **When** l'erreur est reçue, **Then** un message compréhensible et propre à la cause s'affiche, sans détail technique.
2. **Given** un message d'erreur affiché, **When** l'utilisateur clique sur « Générer des recettes », **Then** une nouvelle génération est lancée et le message disparaît.
3. **Given** des recettes déjà affichées, **When** une nouvelle génération échoue, **Then** l'erreur est affichée sans faire disparaître silencieusement les recettes précédentes, ou, si elles sont retirées, l'utilisateur en est informé (règle précisée au plan).
4. **Given** le serveur arrêté, **When** l'utilisateur clique sur le bouton, **Then** le message « service indisponible » s'affiche.

---

### Edge Cases

- Que se passe-t-il si le garde-manger n'a pas pu être chargé ? Le bouton est désactivé et la page explique pourquoi.
- Que se passe-t-il si le garde-manger est vide ? Le bouton est désactivé et un message invite à constater que le garde-manger est vide.
- Que se passe-t-il si l'utilisateur quitte la page pendant la génération ? Aucune erreur visible ; le résultat est abandonné.
- Que se passe-t-il quand une recette a beaucoup d'étapes ou un long titre ? L'affichage reste lisible et ne casse pas la mise en page.
- Que se passe-t-il sur un petit écran ? La liste des recettes reste lisible et utilisable.
- Que se passe-t-il quand la réponse ne contient aucune recette ? Elle est traitée comme l'erreur « génération impossible », pas comme une liste vide.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: La page principale MUST afficher, sous le garde-manger, un bouton « Générer des recettes ».
- **FR-002**: Un clic sur le bouton MUST lancer la demande de génération définie par le contrat (feature 002) et servie par la feature 004.
- **FR-003**: Pendant la génération, la page MUST afficher un indicateur de chargement et MUST désactiver le bouton pour empêcher toute seconde demande simultanée.
- **FR-004**: À la réussite, la page MUST afficher la liste des recettes reçues ; chaque recette MUST montrer son titre, son nombre de couverts, son temps de préparation, son temps de cuisson, ses ingrédients avec quantités et unités, et ses étapes dans l'ordre.
- **FR-005**: Relancer la génération MUST remplacer la liste précédente par la nouvelle en cas de réussite.
- **FR-006**: En cas d'échec, la page MUST afficher un message compréhensible propre à la cause (génération impossible, réponse invalide, service indisponible), sans détail technique, et MUST permettre de réessayer.
- **FR-007**: La page MUST désactiver le bouton et en expliquer la raison quand le garde-manger est vide ou indisponible.
- **FR-008**: La page MUST distinguer visuellement les états : prêt, chargement, succès, erreur.
- **FR-009**: L'interface MUST NOT contenir de logique métier de génération ni de validation des recettes ; elle affiche ce que le serveur renvoie, conformément au contrat.
- **FR-010**: L'interface MUST tolérer une réponse non conforme au contrat (par exemple un champ manquant) sans planter : elle affiche une erreur générique et permet de réessayer.
- **FR-011**: Le bouton et les messages MUST être accessibles au clavier et lisibles par un lecteur d'écran (libellés, annonce de l'état de chargement et des erreurs).
- **FR-012**: Les textes affichés à l'utilisateur MUST être en français.

### Key Entities *(include if feature involves data)*

- **État de la génération**: prêt, en cours, réussi (avec liste de recettes), en erreur (avec l'une des trois erreurs du contrat).
- **Recette affichée**: titre, couverts, temps, ingrédients avec quantités, étapes, tels que définis par le contrat.
- **Message d'erreur affiché**: texte compréhensible associé à chacune des trois erreurs du contrat.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: L'utilisateur obtient des recettes en un seul clic, sans autre saisie ni étape intermédiaire.
- **SC-002**: L'indicateur de chargement apparaît en moins d'une seconde après le clic et disparaît à la fin de la génération dans 100 % des essais.
- **SC-003**: Avec une réponse simulée conforme au contrat, 100 % des champs de recette définis par le contrat sont visibles à l'écran.
- **SC-004**: Dans 100 % des essais, un double clic rapide ne déclenche qu'une seule génération.
- **SC-005**: Chacune des trois erreurs du contrat produit un message distinct et compréhensible, et l'utilisateur peut relancer d'un clic.
- **SC-006**: Les 4 états (prêt, chargement, succès, erreur) ainsi que les cas « garde-manger vide » et « réponse non conforme » sont chacun couverts par un test automatisé.
- **SC-007**: Le parcours complet (ouvrir la page, cliquer, lire les recettes) est démontrable de bout en bout avec le serveur en local en moins de 2 minutes.

## Assumptions

- Les features 001 (squelette), 002 (contrat), 003 (garde-manger) et 004 (génération) sont des prérequis ; l'écran peut être développé en parallèle de la 004 à partir des exemples du contrat.
- Le nombre de recettes affichées est celui fixé par le contrat ; l'affichage se fait sous forme de cartes ; le choix replié/déplié des étapes est tranché au plan.
- Les messages d'erreur exacts sont rédigés au plan en cohérence avec les messages types du contrat.
- Aucune préférence, aucun profil et aucune saisie libre n'existent au MVP1 : le seul contrôle est le bouton.
- Aucune persistance des recettes n'est prévue : un rechargement de la page efface la liste (les favoris sont des jalons ultérieurs).
- L'interface est utilisée par un seul utilisateur, sans compte.
- Le comportement en cas d'échec avec des recettes déjà affichées (conserver ou retirer) est tranché au plan, avec par défaut la conservation de la liste précédente accompagnée du message d'erreur.
