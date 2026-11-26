# Feature Specification: Avis sur une envie partiellement irréalisable

**Feature Branch**: `015-craving-missing-ingredient-notice`

**Created**: 2026-11-26

**Status**: Draft

**Input**: User description: "Dans l'onglet Recettes, quand l'envie en texte libre mentionne un ingrédient absent du garde-manger (par exemple « poulet rôti » sans poulet disponible), le système ne doit plus générer silencieusement des recettes qui ignorent l'envie sans rien dire : il doit afficher un message du type « l'ingrédient poulet mentionné dans votre envie n'est pas disponible, mais voici les recettes générées avec ce que vous avez dans votre garde-manger », accompagné des recettes réalisables avec le garde-manger actuel."

## Clarifications

### Session 2026-11-26

- Contexte amenant cette spec : constaté lors d'un test manuel de la spec 008 (envie en texte libre) — une envie « poulet rôti » sans poulet au garde-manger aboutit aujourd'hui à des recettes sans poulet, renvoyées sans aucune explication (l'envie est silencieusement ignorée par le modèle). Cette spec comble cet angle mort, volontairement laissé de côté par la spec 008 (qui ne traite que le cas où *aucune* recette cohérente n'est obtenue).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Être prévenue quand l'envie n'est pas respectée, sans perdre les recettes (Priority: P1)

Quand l'utilisatrice saisit une envie qui évoque un ingrédient absent (ou insuffisant) dans son garde-manger, et que la génération aboutit tout de même à une ou plusieurs recettes réalisables (sans cet ingrédient), l'utilisatrice reçoit un message nommant l'ingrédient manquant, en plus des recettes.

**Why this priority**: c'est la demande d'origine : sans elle, l'envie peut être ignorée sans que l'utilisatrice ne le sache, ce qui est trompeur (elle peut croire que les recettes correspondent à son envie alors que non).

**Independent Test**: avec un garde-manger sans poulet, saisir « poulet rôti », générer, et vérifier qu'un message nomme l'ingrédient manquant et que les recettes affichées sont bien réalisables avec le garde-manger (sans poulet).

**Acceptance Scenarios**:

1. **Given** un garde-manger sans poulet et une envie « poulet rôti », **When** la génération produit des recettes réalisables n'utilisant pas de poulet, **Then** un message nomme l'ingrédient « poulet » comme non disponible et les recettes sont tout de même affichées.
2. **Given** une envie mentionnant plusieurs ingrédients absents (par exemple « poulet et champignons »), **When** aucun des deux n'est disponible, **Then** le message nomme les deux ingrédients absents.
3. **Given** une envie entièrement réalisable avec le garde-manger (tous les ingrédients évoqués sont disponibles en quantité suffisante), **When** la génération a lieu, **Then** aucun message d'ingrédient manquant ne s'affiche (comportement inchangé par rapport à la spec 008).

---

### User Story 2 - Ne pas confondre cet avis avec le message « génération impossible » existant (Priority: P2)

L'utilisatrice ne doit jamais voir à la fois le nouveau message (« ingrédient non disponible, voici d'autres recettes ») et le message existant de génération impossible (spec 008, US4) pour une même génération : le second s'applique quand *aucune* recette cohérente n'a pu être obtenue, le premier seulement quand des recettes réalisables existent malgré l'ingrédient manquant.

**Why this priority**: les deux messages ont un sens différent (« voici quand même des recettes » contre « aucune recette possible ») ; les confondre serait trompeur et contredirait le message neutre déjà spécifié par la spec 008.

**Independent Test**: avec un mock du générateur, simuler un cas où toutes les recettes proposées sont rejetées par le contrôle de cohérence malgré un ingrédient d'envie absent, et vérifier que seul le message « génération impossible » s'affiche (pas le nouvel avis).

**Acceptance Scenarios**:

1. **Given** une envie mentionnant un ingrédient absent, **When** aucune recette cohérente n'est obtenue au final, **Then** seul le message existant « aucune recette n'a pu être proposée » s'affiche.
2. **Given** une envie mentionnant un ingrédient absent, **When** au moins une recette cohérente est obtenue, **Then** seul le nouvel avis s'affiche (accompagné des recettes), jamais le message « génération impossible ».

---

### User Story 3 - Un ingrédient évoqué vaguement ne déclenche pas de faux avis (Priority: P3)

Quand l'envie ne nomme aucun ingrédient précis (par exemple « quelque chose de rapide et réconfortant »), ou que les ingrédients qu'elle évoque sont tous disponibles, aucun avis n'est affiché : seules des envies désignant clairement un ingrédient identifiable et non disponible déclenchent le message.

**Why this priority**: une détection trop large produirait de faux avis et nuirait à la confiance dans la fonctionnalité ; c'est un cas limite qui protège la qualité du signal plutôt qu'une nouvelle valeur.

**Independent Test**: saisir une envie sans ingrédient identifiable, générer, et vérifier l'absence de tout avis d'ingrédient manquant.

**Acceptance Scenarios**:

1. **Given** une envie de type « quelque chose de rapide », **When** la génération aboutit, **Then** aucun avis d'ingrédient manquant ne s'affiche.
2. **Given** une envie désignant un ingrédient orthographié différemment du garde-manger (accents, casse, pluriel — par exemple « des œufs » quand le garde-manger contient « Oeuf »), **When** cet ingrédient est en réalité disponible, **Then** il n'est pas signalé comme manquant (même rapprochement de noms que le reste du système, spec 007).

---

### Edge Cases

- Ingrédient évoqué par l'envie présent dans le garde-manger mais en quantité insuffisante pour la recette proposée : traité comme « non disponible » au même titre qu'un ingrédient totalement absent.
- Plusieurs ingrédients absents évoqués par l'envie : tous nommés dans le message, pas seulement le premier.
- Un même ingrédient absent évoqué deux fois dans l'envie (reformulation) : nommé une seule fois dans le message, pas en double.
- Envie contenant une tentative d'injection de consigne en plus d'un ingrédient absent (spec 008, US3) : l'injection reste sans effet (toujours traitée comme donnée), l'avis sur l'ingrédient absent s'affiche normalement si pertinent.
- Garde-manger vide avec une envie : comportement inchangé (génération impossible sans appel au modèle, spec 003/008) ; le nouvel avis ne s'applique pas puisqu'aucune recette n'est jamais tentée.
- Envie vide, absente ou composée uniquement d'espaces : comportement inchangé (spec 008 US2), aucun avis puisqu'aucune envie n'est transmise.
- Deux générations successives avec des envies différentes : l'avis est propre à chaque génération, jamais conservé d'une génération à l'autre (l'envie elle-même n'est pas persistée, spec 008 FR-012).

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Quand une envie est fournie, qu'elle évoque un ou plusieurs ingrédients identifiables non disponibles dans le garde-manger (absents ou en quantité insuffisante), et que la génération produit malgré tout au moins une recette réalisable, le système MUST informer l'utilisatrice, en complément des recettes affichées, du ou des ingrédients de son envie qui ne sont pas disponibles.
- **FR-002**: Ce message MUST nommer explicitement le ou les ingrédients concernés, sans doublon si le même ingrédient est évoqué plusieurs fois dans l'envie.
- **FR-003**: Ce message MUST NOT s'afficher quand l'envie ne désigne aucun ingrédient identifiable (formulation vague, par exemple « quelque chose de rapide »), ni quand tous les ingrédients qu'elle évoque sont disponibles en quantité suffisante.
- **FR-004**: Le rapprochement entre un ingrédient évoqué par l'envie et le contenu du garde-manger MUST utiliser les mêmes règles de correspondance de noms que le reste du système (insensibilité à la casse, aux accents et aux variantes déjà gérées, spec 004/007), pour éviter les faux positifs liés à l'orthographe.
- **FR-005**: Ce message MUST être mutuellement exclusif avec le message existant « génération impossible » (spec 008, US4) pour une même génération : si aucune recette cohérente n'est obtenue, seul le message existant s'affiche ; s'il en existe au moins une, seul le nouvel avis s'affiche.
- **FR-006**: Les recettes affichées aux côtés de ce message MUST rester soumises exactement aux mêmes contrôles de cohérence avec le garde-manger (et d'allergènes, spec 009) que toute autre recette générée, avec ou sans envie.
- **FR-007**: Le système MUST NOT proposer de substitution automatique à l'ingrédient manquant (pas de recette « proche » recalculée) : le message se limite à signaler l'absence, sans chercher à compenser.
- **FR-008**: Le contenu de l'envie utilisé pour cette détection MUST rester soumis à la même règle de non-persistance que l'envie elle-même (spec 008, FR-012) : aucune conservation ni journalisation au-delà de la demande en cours.
- **FR-009**: L'utilisatrice MUST pouvoir, après avoir vu ce message, modifier son envie et relancer une génération d'un clic, sans perdre le contenu de son garde-manger (cohérent avec spec 008, FR-013).

### Key Entities *(include if feature involves data)*

- **Avis d'ingrédient d'envie non disponible**: message informatif accompagnant une liste de recettes générées avec succès, nommant le ou les ingrédients évoqués par l'envie du moment mais absents (ou insuffisants) dans le garde-manger au moment de la génération ; propre à une génération, non persisté.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Sur un jeu de démonstration d'au moins 10 envies mentionnant chacune un ingrédient clairement absent du garde-manger, au moins 9 générations sur 10 affichent un avis nommant correctement l'ingrédient concerné, vérifié manuellement.
- **SC-002**: Dans 100 % des essais simulés, une envie ne désignant aucun ingrédient identifiable ne déclenche aucun avis (aucun faux positif).
- **SC-003**: Dans 100 % des essais simulés, l'avis et le message « génération impossible » ne s'affichent jamais ensemble pour une même génération.
- **SC-004**: Le parcours (saisir une envie avec un ingrédient absent, générer, lire l'avis puis les recettes) est démontrable de bout en bout avec le serveur en local en moins de 2 minutes.

## Assumptions

- S'appuie sur les specs déjà livrées 004 (génération de recettes), 006 (contrat d'échange 1.1.0), 007 (garde-manger modifiable et normalisation des noms d'ingrédients) et 008 (envie en texte libre) ; cette spec en est une extension, pas une refonte.
- « Non disponible » recouvre à la fois l'absence totale d'un ingrédient dans le garde-manger et une quantité insuffisante pour la recette proposée — la même notion que le contrôle de cohérence déjà en place (spec 004/008, FR-005).
- Les modalités précises de détection de l'ingrédient manquant (par exemple : le modèle le signale lui-même dans sa réponse structurée, ou le serveur le déduit en comparant le texte de l'envie au garde-manger) relèvent du plan d'implémentation, pas de cette spec ; seul le comportement observable par l'utilisatrice est spécifié ici.
- Cette spec ne modifie pas le comportement existant de « génération impossible » (spec 008, US4) : elle couvre uniquement le cas, aujourd'hui silencieux, où des recettes réalisables sont tout de même obtenues malgré un ingrédient d'envie indisponible.
- Aucune proposition de substitution automatique d'ingrédient n'est attendue (hors scope, cf. FR-007) ; il s'agit seulement d'informer, pas de résoudre le manque.
- Le bouton « générer sans envie » existant (spec 008) reste inchangé par cette spec : il n'est pas étendu à ce nouveau message, l'utilisatrice pouvant déjà modifier ou vider son envie manuellement (spec 008, FR-013).
- Une seule envie est active à la fois, comme au MVP (spec 008).
