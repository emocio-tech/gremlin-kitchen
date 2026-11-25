# Feature Specification: Concordance entre les ingrédients et les étapes d'une recette

**Feature Branch**: `012-ingredient-step-consistency`

**Created**: 2026-11-25

**Status**: Draft

**Input**: User description: "Vérifier la concordance entre les ingrédients d'une recette générée et ses étapes : une recette dont un ingrédient listé n'est utilisé par aucune étape, ou dont une étape invoque un ingrédient absent de la liste, est écartée côté back. Le contrôle est purement structurel et déterministe, fondé sur des identifiants d'ingrédients déclarés par le modèle, jamais sur le texte des étapes. La structure d'association est interne au back : le contrat back/front et le front ne changent pas."

## Clarifications

### Session 2026-11-25

- Q : que se passe-t-il quand une recette est incohérente au sein d'une réponse du modèle ? → R : la recette fautive est écartée seule et les autres sont conservées, sans relancer le modèle (même politique que la 004, FR-013/FR-014, et la 009, FR-016) ; une relance n'a lieu que selon le parcours existant de la 004
- Q : le contrôle porte-t-il sur le texte des étapes ? → R : non, jamais ; il ne s'appuie que sur les identifiants d'ingrédients déclarés par le modèle, pour rester factuel et mesurable (aucune comparaison de texte, dans aucun sens)
- Q : la structure d'association est-elle exposée par le contrat ? → R : non, elle reste interne au back (type renvoyé par l'interface du modèle) ; le contrat `contract/openapi.yaml`, ses exemples et le front ne changent pas, donc aucune entrée de `contract/CHANGELOG.md`
- Q : où le motif d'écart est-il consigné ? → R : dans les journaux du serveur, avec un motif distinct par cause (ingrédient inutilisé, identifiant inconnu) ; le format exact est fixé au plan

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Ne jamais voir un ingrédient listé que la recette n'utilise jamais (Priority: P1)

L'utilisateur·rice demande des recettes. Aucune des recettes proposées ne contient d'ingrédient listé que les étapes n'utilisent à aucun moment : une telle recette, même générée par erreur par le modèle, est écartée avant d'arriver à l'écran. L'utilisateur·rice n'achète ni ne sort donc jamais un ingrédient pour rien.

**Why this priority**: c'est la moitié du besoin à l'origine de la feature. Une liste d'ingrédients qui ne correspond pas aux étapes fait perdre confiance dans l'application et peut conduire à une course inutile.

**Independent Test**: avec un modèle simulé qui renvoie une recette dont un ingrédient n'est déclaré utilisé par aucune étape, parmi des recettes cohérentes, vérifier que seule la recette fautive est absente de la réponse.

**Acceptance Scenarios**:

1. **Given** un modèle simulé qui renvoie une recette de quatre ingrédients dont un n'est déclaré utilisé par aucune étape, **When** l'utilisateur·rice demande des recettes, **Then** cette recette n'est pas renvoyée.
2. **Given** une recette où chaque ingrédient est déclaré utilisé par au moins une étape, **When** l'utilisateur·rice demande des recettes, **Then** cette recette est renvoyée normalement.
3. **Given** un même ingrédient déclaré utilisé par plusieurs étapes, **When** le contrôle s'applique, **Then** la recette n'est pas écartée (un seul usage suffit, plusieurs sont permis).

---

### User Story 2 - Ne jamais voir une étape qui invoque un ingrédient hors liste (Priority: P1)

L'utilisateur·rice ne reçoit jamais de recette dont une étape déclare utiliser un ingrédient absent de la liste d'ingrédients de cette recette. Une telle recette est écartée avant l'écran : l'utilisateur·rice ne découvre donc pas en cours de préparation qu'il manque un ingrédient.

**Why this priority**: c'est l'autre moitié du besoin. Un ingrédient invoqué mais absent de la liste fait échouer la préparation en plein milieu.

**Independent Test**: avec un modèle simulé qui renvoie une recette dont une étape référence un identifiant d'ingrédient inexistant dans la liste, vérifier que cette recette n'est pas renvoyée.

**Acceptance Scenarios**:

1. **Given** un modèle simulé qui renvoie une recette dont une étape déclare un ingrédient absent de la liste, **When** l'utilisateur·rice demande des recettes, **Then** cette recette n'est pas renvoyée.
2. **Given** une étape qui ne déclare aucun ingrédient (par exemple « laisser reposer 10 minutes »), **When** le contrôle s'applique, **Then** cette étape ne provoque aucun écart.
3. **Given** une recette dont toutes les étapes ne déclarent que des ingrédients présents dans sa liste, **When** l'utilisateur·rice demande des recettes, **Then** cette recette est renvoyée normalement.

---

### User Story 3 - Mesurer et comprendre les écarts côté développement (Priority: P2)

Les développeur·euse·s peuvent compter, à partir des journaux du serveur, combien de recettes ont été écartées par ce contrôle et pour quel motif : ingrédient inutilisé ou identifiant inconnu. Cela permet de juger factuellement la fiabilité du modèle sur ce point, par exemple lors d'un changement de modèle.

**Why this priority**: l'application fonctionne sans cette traçabilité, mais sans elle on ne peut pas chiffrer le problème ni comparer deux modèles. D'où P2.

**Independent Test**: faire écarter un nombre connu de recettes de chaque motif par un modèle simulé, puis relire les journaux et retrouver ces nombres exacts, motif par motif.

**Acceptance Scenarios**:

1. **Given** une recette écartée parce qu'un ingrédient n'est utilisé par aucune étape, **When** on consulte les journaux, **Then** une entrée distincte indique le motif « ingrédient inutilisé » et l'ingrédient concerné.
2. **Given** une recette écartée parce qu'une étape référence un identifiant absent de la liste, **When** on consulte les journaux, **Then** une entrée distincte indique le motif « identifiant inconnu » et l'identifiant concerné.
3. **Given** une génération sans aucune recette écartée par ce contrôle, **When** on consulte les journaux, **Then** aucune entrée d'écart de ce type n'apparaît.

---

### User Story 4 - Aucun changement visible pour l'utilisateur·rice (Priority: P2)

Le contrôle ne change rien à ce que voit l'utilisateur·rice : les recettes gardent la même forme, les étapes restent du texte naturel sans balisage ni identifiant visible, et l'écran « Recettes » se comporte comme avant. Seule la fiabilité de la cohérence progresse.

**Why this priority**: la décision actée est de garder le contrat et le front intacts. Cette story protège cette décision et évite une régression d'affichage.

**Independent Test**: comparer la réponse renvoyée avec les exemples de `contract/examples/` et vérifier que les tests de conformité du contrat passent sans modification, côté back comme côté front.

**Acceptance Scenarios**:

1. **Given** une recette cohérente, **When** elle est renvoyée à l'interface, **Then** elle respecte exactement le contrat existant et ne contient aucun identifiant d'association ni balisage dans ses étapes.
2. **Given** les tests de conformité du contrat, **When** ils sont lancés après la feature, **Then** ils passent sans modification du contrat ni de ses exemples.
3. **Given** un modèle simulé dont toutes les recettes sont incohérentes, **When** l'utilisateur·rice demande des recettes, **Then** le parcours existant pour « aucune recette ne survit » s'applique (aucune nouvelle erreur n'est introduite).

---

### Edge Cases

- **Recette cohérente parmi des recettes fautives** : seules les recettes fautives sont écartées, les autres sont conservées et renvoyées sans relancer le modèle (politique de la 004, FR-013/FR-014, et de la 009, FR-016).
- **Aucune recette ne survit au contrôle** : le parcours existant pour « aucune recette valide » s'applique, sans nouvelle erreur ni nouveau code ; il est celui défini par la 004 pour les recettes écartées par ses contrôles.
- **Étape sans ingrédient** : une étape peut ne déclarer aucun ingrédient (préchauffer, laisser reposer, dresser) ; ce n'est jamais un motif d'écart.
- **Ingrédient déclaré dans plusieurs étapes** : permis ; un seul usage suffit à satisfaire le contrôle.
- **Même ingrédient déclaré deux fois dans une même étape** : compté comme un seul usage, sans écart.
- **Identifiants dupliqués dans la liste d'ingrédients d'une recette** : l'association devient ambiguë ; la recette est traitée comme structurellement invalide selon les contrôles de structure existants de la 004 (FR-010) et écartée.
- **Étape dont la déclaration d'ingrédients est absente de la réponse du modèle** (champ manquant, et non liste vide) : structure invalide au sens de la 004 (FR-010), hors du périmètre de ce contrôle de cohérence.
- **Ingrédient cité en clair dans le texte d'une étape mais non déclaré par elle** : non détecté (limite assumée, le contrôle repose sur la déclaration du modèle, pas sur le texte).
- **Déclaration d'une étape qui ne correspond pas à son texte** (l'étape déclare un ingrédient qu'elle ne mentionne pas) : non détecté, pour la même raison.
- **Interaction avec les autres contrôles** (garde-manger, quantités, allergènes) : indépendants ; une recette écartée par n'importe lequel d'entre eux n'est pas renvoyée, quel que soit l'ordre des contrôles.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Le système MUST écarter, côté back, toute recette dont au moins un ingrédient de la liste n'est déclaré utilisé par aucune de ses étapes.
- **FR-002**: Le système MUST écarter, côté back, toute recette dont au moins une étape déclare utiliser un ingrédient qui n'existe pas dans la liste d'ingrédients de cette même recette.
- **FR-003**: Une étape MUST pouvoir ne déclarer aucun ingrédient sans être un motif d'écart ; un ingrédient MUST pouvoir être déclaré par plusieurs étapes (un seul usage suffit).
- **FR-004**: Le contrôle MUST être purement structurel et déterministe : il MUST porter uniquement sur les identifiants d'ingrédients déclarés et MUST NOT analyser ni comparer le texte des étapes ou des noms d'ingrédients, dans aucun sens.
- **FR-005**: Une recette écartée par ce contrôle MUST NOT être renvoyée à l'interface, même partiellement ; les autres recettes de la même réponse MUST être conservées, sans relancer le modèle pour compléter.
- **FR-006**: Si aucune recette ne survit au contrôle, le système MUST suivre le parcours existant défini par la 004 pour « aucune recette valide » ; ce contrôle MUST NOT introduire de nouvelle erreur ni de nouveau code d'erreur.
- **FR-007**: Le système MUST consigner dans ses journaux chaque recette écartée par ce contrôle avec un motif distinct par cause (ingrédient inutilisé, identifiant inconnu) et l'ingrédient ou l'identifiant concerné, de façon à pouvoir compter les écarts par motif ; les journaux MUST NOT contenir de secret.
- **FR-008**: La structure d'association (identifiant par ingrédient, ingrédients déclarés par étape) MUST rester interne au back : elle n'existe que dans le résultat de l'interface du modèle, puis MUST être convertie vers la recette du contrat existant avant tout renvoi.
- **FR-009**: Les recettes renvoyées à l'interface MUST respecter exactement le contrat existant : `contract/openapi.yaml`, `contract/examples/` et le front MUST rester inchangés ; la réponse MUST NOT exposer d'identifiant d'association, et les étapes MUST rester du texte naturel sans balisage.
- **FR-010**: La consigne et le format de sortie demandés au modèle MUST être adaptés pour qu'il fournisse l'association (un identifiant par ingrédient, les ingrédients utilisés par chaque étape).
- **FR-011**: Le modèle simulé de l'interface MUST pouvoir produire cette association afin de tester chaque cas ; les tests MUST NOT appeler le vrai modèle de langage, avec ou sans clé configurée.
- **FR-012**: Les tests existants de génération MUST rester valides : leurs réponses simulées sont complétées avec l'association, sans modifier ce qu'ils vérifient, et ils MUST continuer à passer.

### Key Entities *(include if feature involves data)*

- **Identifiant d'ingrédient**: étiquette propre à une recette, attribuée par le modèle à chaque ingrédient de sa liste, unique au sein de cette recette ; sert uniquement au contrôle et n'est jamais exposée à l'interface.
- **Déclaration d'usage d'une étape**: pour chaque étape, ensemble (éventuellement vide) des identifiants d'ingrédients que le modèle affirme utilisés par cette étape ; cohérent avec le texte seulement par déclaration, non vérifié contre lui.
- **Recette écartée (concordance)**: recette générée écartée parce qu'un ingrédient n'est utilisé nulle part ou qu'une étape référence un identifiant inconnu ; jamais exposée à l'interface.
- **Motif d'écart**: raison consignée pour chaque recette écartée par ce contrôle, parmi « ingrédient inutilisé » et « identifiant inconnu ».

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 0 recette contenant un ingrédient listé mais déclaré utilisé par aucune étape n'est renvoyée à l'utilisateur·rice, vérifié sur un jeu de réponses simulées couvrant au moins : un seul ingrédient inutilisé, plusieurs ingrédients inutilisés, et un ingrédient inutilisé dans une recette d'un seul ingrédient.
- **SC-002**: 0 recette dont une étape déclare un ingrédient absent de la liste n'est renvoyée, vérifié sur un jeu de réponses simulées couvrant au moins : un identifiant inconnu dans une seule étape, dans plusieurs étapes, et un identifiant inconnu à côté d'identifiants valides.
- **SC-003**: Dans 100 % des essais simulés, une recette cohérente n'est jamais écartée à tort, y compris quand une étape ne déclare aucun ingrédient, quand un ingrédient est déclaré par plusieurs étapes, et quand un même identifiant est répété dans une étape.
- **SC-004**: Sur une réponse simulée mêlant recettes cohérentes et fautives, 100 % des recettes cohérentes sont conservées et 100 % des fautives sont écartées, sans relance du modèle.
- **SC-005**: Pour 100 % des recettes écartées par ce contrôle, une entrée de journal indique le motif et l'ingrédient ou l'identifiant concerné, et le nombre d'écarts par motif relu dans les journaux est égal au nombre d'écarts provoqués par le modèle simulé.
- **SC-006**: Les tests de conformité du contrat (back et front) passent sans modification de `contract/openapi.yaml`, de `contract/examples/` ni du front, et aucune entrée n'est ajoutée à `contract/CHANGELOG.md`.
- **SC-007**: Aucun test de la suite complète n'appelle le vrai modèle de langage, et 100 % des tests de génération existants passent après la feature.

## Assumptions

- Dépend de la feature 004 (génération, validation de structure et politique d'écart recette par recette) et de l'interface du modèle qu'elle définit ; ce contrôle s'ajoute aux contrôles existants (structure, garde-manger, quantités, allergènes) sans les modifier.
- Le modèle de langage est capable de renvoyer, pour chaque recette, un identifiant par ingrédient et la liste des identifiants utilisés par chaque étape ; la fréquence à laquelle il respecte ce format n'est pas garantie et n'est pas mesurée par cette feature (elle l'est par le suivi des écarts, FR-007).
- Les identifiants d'ingrédients sont attribués par le modèle et ne sont uniques qu'au sein d'une recette ; leur format exact (texte ou nombre) est fixé au plan.
- Une étape sans ingrédient est légitime et n'est jamais un défaut.
- Le contrôle repose entièrement sur la déclaration du modèle : l'honnêteté de cette déclaration n'est pas vérifiée contre le texte des étapes, ce qui est une limite assumée et documentée plutôt qu'un défaut (décision actée : rester factuel et mesurable).
- Le motif d'écart est consigné dans les journaux du serveur (pas dans la réponse à l'interface) ; leur format précis et le niveau de journalisation sont fixés au plan.
- La consigne exacte donnée au modèle (FR-010) est rédigée au plan, et l'effet d'un changement de modèle sur le taux d'écarts n'est pas dans le périmètre.
- Ce qui reste hors périmètre : toute comparaison de texte entre étapes et liste d'ingrédients, la détection d'un ingrédient cité en clair mais non déclaré, et toute modification du contrôle d'allergènes existant (009).
- Le contrôle rejoint les couches partagées existantes du back (contrôleur, service, modèle, dépôt, objets d'échange) ; aucun package dédié à la feature n'est créé (règle d'architecture du projet).
- Utilisation locale uniquement, par une seule personne, sans compte, comme pour le reste du projet.
