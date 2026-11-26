# Feature Specification: Serveur MCP garde-manger et allergènes

**Feature Branch**: `013-mcp-pantry-allergens`

**Created**: 2026-11-26

**Status**: Draft

**Input**: User description: "Ajouter un serveur MCP pour faire du CRUD sur mon garde-manger et sur la liste des allergènes (pas la génération de recettes) : un agent IA aura la possibilité de faire du CRUD sur les 2 API. Tout cela est à faire après la spec 007."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Gérer le garde-manger depuis un agent IA (Priority: P1)

L'utilisateur utilise un assistant IA compatible MCP (par exemple Claude Code ou Claude Desktop) et lui parle en langage naturel : « j'ai rapporté 500 g de farine et 6 œufs », « supprime le lait », « combien de beurre me reste-t-il ? ». L'agent consulte, ajoute, modifie et supprime les ingrédients du garde-manger de l'application à travers le serveur MCP, sans que l'utilisateur ouvre l'interface web.

**Why this priority**: c'est le cœur de la demande : donner à un agent IA la même maîtrise du garde-manger que l'utilisateur a dans l'interface (spec 007).

**Independent Test**: connecter un agent au serveur MCP, lui demander d'ajouter un ingrédient, de le lister, de le modifier puis de le supprimer ; vérifier après chaque étape que l'interface web du garde-manger reflète le même état.

**Acceptance Scenarios**:

1. **Given** un agent connecté au serveur MCP et l'application démarrée, **When** l'agent demande la liste du garde-manger, **Then** il reçoit tous les ingrédients avec nom, quantité et unité, identiques à ceux affichés dans l'interface.
2. **Given** un ingrédient absent du garde-manger, **When** l'agent l'ajoute avec un nom, une quantité strictement positive et une unité valide, **Then** l'ingrédient apparaît dans la liste, côté agent comme côté interface.
3. **Given** un ingrédient existant, **When** l'agent modifie sa quantité ou son unité, **Then** la nouvelle valeur est visible partout.
4. **Given** un ingrédient existant, **When** l'agent le supprime, **Then** il disparaît de la liste partout.
5. **Given** un nom déjà présent (y compris à la casse, aux accents ou à la ligature « œ » près), **When** l'agent tente de l'ajouter, **Then** l'agent reçoit un message d'erreur clair indiquant que l'ingrédient existe déjà, et le garde-manger reste inchangé.
6. **Given** un ingrédient inexistant, **When** l'agent tente de le modifier ou de le supprimer, **Then** l'agent reçoit un message d'erreur clair indiquant que l'ingrédient est introuvable.
7. **Given** une demande invalide (nom vide, quantité nulle ou négative, unité inconnue), **When** l'agent l'envoie, **Then** elle est refusée avec un message expliquant ce qui est invalide et les valeurs acceptées, et rien n'est enregistré.

---

### User Story 2 - Gérer la liste des allergènes depuis un agent IA (Priority: P1)

L'utilisateur dit à son agent : « je suis allergique aux arachides », « retire le gluten de mes allergènes », « quels allergènes ai-je déclarés ? ». L'agent consulte, ajoute et retire des allergènes du profil mémorisé, sans que l'utilisateur ait à reconstituer toute la liste.

**Why this priority**: les allergènes sont une donnée de sécurité ; pouvoir les tenir à jour par la voix ou le texte est l'autre moitié de la demande.

**Independent Test**: demander à l'agent d'ajouter un allergène, de lister les allergènes, d'en retirer un, et vérifier que le profil affiché dans l'interface est identique et que les autres allergènes déjà déclarés n'ont pas été perdus.

**Acceptance Scenarios**:

1. **Given** un profil sans allergène, **When** l'agent demande la liste, **Then** il reçoit une liste vide.
2. **Given** un profil contenant déjà « gluten », **When** l'agent ajoute « arachides », **Then** le profil contient « gluten » et « arachides » (l'ajout n'écrase pas l'existant).
3. **Given** un profil contenant « gluten » et « arachides », **When** l'agent retire « gluten », **Then** le profil ne contient plus que « arachides ».
4. **Given** un allergène déjà déclaré (à la casse, aux accents ou au pluriel près), **When** l'agent l'ajoute à nouveau, **Then** le profil ne contient pas de doublon et l'agent reçoit un résultat sans erreur bloquante.
5. **Given** un allergène absent du profil, **When** l'agent tente de le retirer, **Then** l'agent reçoit un message clair indiquant qu'il n'était pas déclaré, et le profil reste inchangé.
6. **Given** un nom d'allergène vide ou composé d'espaces, ou une liste dépassant la limite du profil, **When** l'agent l'envoie, **Then** la demande est refusée avec un message clair et le profil reste inchangé.
7. **Given** un allergène ajouté par l'agent, **When** l'utilisateur demande ensuite des recettes dans l'interface, **Then** le contrôle des allergènes (spec 009) tient compte de cet allergène.

---

### User Story 3 - Découvrir et utiliser le serveur facilement (Priority: P2)

Un développeur de l'équipe (ou l'utilisateur) veut brancher son agent IA sur le serveur MCP. Il suit une courte documentation, déclare le serveur dans son agent, et l'agent découvre seul les actions disponibles grâce à des descriptions claires.

**Why this priority**: sans mise en route simple et sans actions bien décrites, l'agent s'en sert mal ; mais cela vient après le fonctionnement de base.

**Independent Test**: sur un poste vierge, suivre uniquement la documentation pour connecter un agent, puis vérifier que l'agent liste les actions disponibles et sait en choisir une correcte pour une demande simple.

**Acceptance Scenarios**:

1. **Given** l'application démarrée en local, **When** un agent se connecte au serveur MCP, **Then** il voit la liste des actions disponibles, chacune avec une description et les paramètres attendus.
2. **Given** une documentation de mise en route, **When** un développeur la suit, **Then** il connecte un agent et réalise une première action en moins de 10 minutes.
3. **Given** le serveur MCP, **When** un agent cherche une action de génération de recettes, **Then** il n'en trouve aucune : le serveur ne couvre que le garde-manger et les allergènes.

---

### Edge Cases

- L'application n'est pas démarrée ou ne répond pas : l'agent reçoit un message d'erreur clair (« application injoignable »), jamais un échec silencieux ni une réponse vide.
- Le garde-manger est vide : la consultation renvoie une liste vide, sans erreur.
- Plusieurs ingrédients portent des noms voisins : l'agent peut les distinguer grâce à l'identifiant renvoyé par la consultation.
- Le serveur est redémarré : le garde-manger revient au jeu de départ (comportement de la spec 007), mais le profil d'allergènes reste mémorisé.
- Une modification est faite dans l'interface pendant qu'un agent travaille : l'agent voit l'état à jour à sa prochaine consultation (pas de cache périmé).
- L'agent tente de supprimer d'un coup tout le garde-manger : aucune action en masse n'est fournie ; chaque suppression vise un ingrédient précis.
- Les messages d'erreur renvoyés à l'agent ne contiennent jamais de détail interne technique sensible.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Le système MUST exposer un serveur MCP qu'un agent IA compatible peut déclarer et utiliser pour agir sur l'application.
- **FR-002**: Le serveur MCP MUST permettre de lister les ingrédients du garde-manger (identifiant, nom, quantité, unité).
- **FR-003**: Le serveur MCP MUST permettre d'ajouter un ingrédient au garde-manger (nom, quantité, unité).
- **FR-004**: Le serveur MCP MUST permettre de modifier un ingrédient existant désigné par son identifiant.
- **FR-005**: Le serveur MCP MUST permettre de supprimer un ingrédient existant désigné par son identifiant.
- **FR-006**: Le serveur MCP MUST permettre de lister les allergènes déclarés dans le profil.
- **FR-007**: Le serveur MCP MUST permettre d'ajouter un allergène au profil sans perdre les allergènes déjà déclarés.
- **FR-008**: Le serveur MCP MUST permettre de retirer un allergène précis du profil sans toucher aux autres.
- **FR-009**: Les règles de validation et d'unicité MUST être exactement celles de l'application (nom non vide, quantité strictement positive, unité parmi les unités connues, doublons de noms insensibles à la casse/accents/espaces/« œ », normalisation et limites des allergènes) : le serveur MCP MUST NOT introduire de règles propres ni de moyen de les contourner.
- **FR-010**: Les actions MCP MUST agir sur les mêmes données que l'interface web et l'API existante : toute modification faite par un agent est immédiatement visible dans l'interface, et inversement.
- **FR-011**: Le serveur MCP MUST NOT exposer d'action de génération de recettes ni de lecture des recettes.
- **FR-012**: Chaque erreur (ingrédient introuvable, doublon, demande invalide, application injoignable) MUST être renvoyée à l'agent sous forme de message lisible en français indiquant la cause et, si possible, comment corriger.
- **FR-013**: Chaque action MUST porter un nom et une description clairs, ainsi que des paramètres décrits (y compris la liste des unités valides), pour qu'un agent choisisse la bonne action sans aide humaine.
- **FR-014**: Le serveur MCP MUST NOT fournir d'action de suppression en masse du garde-manger ni de vidage de la liste d'allergènes en une seule demande.
- **FR-015**: Le serveur MCP MUST fonctionner en local uniquement, dans le même cadre que l'application (pas de déploiement, pas d'exposition sur le réseau extérieur).
- **FR-016**: Le projet MUST fournir une documentation de mise en route : démarrage, déclaration du serveur dans un agent, exemples de demandes.
- **FR-017**: Les tests automatisés MUST couvrir chaque action (cas nominal et cas d'erreur) sans appel au vrai LLM.
- **FR-018**: L'ajout du serveur MCP MUST NOT modifier le comportement ni le contrat de l'API existante ; si une évolution du contrat s'avère nécessaire, elle passe d'abord par `contract/CHANGELOG.md`.

### Key Entities *(include if feature involves data)*

- **Ingrédient du garde-manger** : un aliment possédé par l'utilisateur, avec identifiant, nom, quantité et unité (défini par les specs 003 et 007).
- **Profil / liste d'allergènes** : l'ensemble des allergènes déclarés par l'utilisateur, mémorisé et utilisé pour écarter des recettes (spec 009).
- **Action MCP** : une opération nommée et décrite qu'un agent peut invoquer (lister, ajouter, modifier, supprimer un ingrédient ; lister, ajouter, retirer un allergène).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Un agent connecté réalise un cycle complet (ajouter, lister, modifier, supprimer) sur un ingrédient en moins de 1 minute, sans intervention humaine.
- **SC-002**: 100 % des modifications du garde-manger et des allergènes faites par un agent sont visibles dans l'interface web au prochain affichage, sans manipulation supplémentaire.
- **SC-003**: Face à 10 demandes en langage naturel courantes (ajouter, retirer, consulter, corriger une quantité), un agent choisit la bonne action et les bons paramètres dans au moins 9 cas, sans consigne supplémentaire.
- **SC-004**: 100 % des demandes invalides ou impossibles renvoient à l'agent un message d'erreur compréhensible, sans altérer les données.
- **SC-005**: Un développeur de l'équipe connecte un agent au serveur en moins de 10 minutes en suivant uniquement la documentation.
- **SC-006**: Un allergène ajouté via un agent est pris en compte à 100 % par le contrôle des allergènes lors de la génération de recettes suivante.

## Assumptions

- Cette fonctionnalité vient **après la spec 007** (garde-manger modifiable) : elle suppose que l'ajout, la modification et la suppression d'ingrédients existent déjà côté application ; elle suppose aussi le profil d'allergènes de la spec 009.
- Le serveur MCP **réutilise les API existantes** du garde-manger et du profil, sans dupliquer la logique métier ni accéder directement aux données.
- L'API de profil remplace la liste entière ; l'ajout et le retrait d'un allergène individuel par l'agent s'appuient donc sur une lecture puis un remplacement de la liste, sans changer le contrat de l'API.
- Usage mono-utilisateur en local : aucune authentification ni gestion de comptes, cohérent avec le périmètre « exécution locale uniquement » du projet.
- L'agent ciblé est un assistant compatible MCP lancé sur la même machine que l'application ; l'application doit être démarrée pour que le serveur MCP fonctionne.
- Hors périmètre : génération et consultation de recettes, préférences autres que les allergènes, actions en masse, authentification, exposition à distance.
- Le « CRUD » sur les allergènes s'entend comme lister, ajouter, retirer ; la modification d'un allergène existant s'obtient par retrait puis ajout.
