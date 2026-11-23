# Feature Specification: Garde-manger de départ affiché

**Feature Branch**: `003-starter-pantry`

**Created**: 2026-11-23

**Status**: Draft

**Input**: User description: "L'utilisateur voit le contenu de son garde-manger. Au MVP1 ce contenu est un jeu de départ fixe, fourni avec l'application : une quarantaine d'ingrédients courants avec leurs quantités et unités (par exemple farine, œufs, lait, pâtes, tomates, oignons), de quoi permettre plusieurs recettes variées. L'utilisateur ne peut pas le modifier. La page présente la liste lisible des ingrédients avec leur quantité. Le jeu de départ est stocké de façon à pouvoir devenir modifiable plus tard sans refonte."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Consulter le contenu de son garde-manger (Priority: P1)

L'utilisateur ouvre l'application et voit la liste de ce qu'il a dans ses placards : pour chaque ingrédient, son nom et sa quantité avec son unité. Le contenu est le jeu de départ fourni avec l'application.

**Why this priority**: le garde-manger est la donnée d'entrée de toute génération de recettes ; sans lui l'utilisateur ne voit pas à partir de quoi les recettes seront proposées, et le critère de sortie du MVP1 (« recettes cohérentes avec le contenu des placards ») ne peut être vérifié.

**Independent Test**: lancer l'application, ouvrir la page principale et comparer la liste affichée au jeu de départ de référence.

**Acceptance Scenarios**:

1. **Given** l'application lancée, **When** l'utilisateur ouvre la page principale, **Then** la liste complète des ingrédients du garde-manger s'affiche, chacun avec son nom, sa quantité et son unité.
2. **Given** la liste affichée, **When** l'utilisateur la parcourt, **Then** elle est lisible : un ingrédient par ligne, quantités et unités alignées, sans doublon.
3. **Given** un deuxième lancement de l'application, **When** l'utilisateur ouvre la page principale, **Then** le contenu est identique au premier lancement.

---

### User Story 2 - Disposer d'un garde-manger de départ varié et réaliste (Priority: P1)

L'équipe dispose d'un jeu de départ d'environ quarante ingrédients courants, avec des quantités plausibles, assez varié pour que plusieurs recettes différentes (plats salés, desserts, plats de pâtes ou d'œufs) soient réalisables.

**Why this priority**: la qualité de la démonstration du MVP1 dépend de ce jeu ; un garde-manger trop pauvre ou incohérent donnerait des recettes décevantes quel que soit le modèle.

**Independent Test**: relire le jeu de départ et vérifier qu'au moins cinq recettes différentes, dont un dessert et un plat salé, peuvent être réalisées avec ce seul contenu.

**Acceptance Scenarios**:

1. **Given** le jeu de départ, **When** on le compte, **Then** il contient entre 35 et 45 ingrédients distincts.
2. **Given** le jeu de départ, **When** on le relit, **Then** il couvre au moins : féculents, produits laitiers et œufs, légumes, condiments et épices, matières grasses, produits de base de pâtisserie.
3. **Given** le jeu de départ, **When** on contrôle chaque ligne, **Then** chaque ingrédient a un nom unique, une quantité strictement positive et une unité valide du contrat.

---

### User Story 3 - Ne pas pouvoir modifier le garde-manger au MVP1 (Priority: P2)

L'utilisateur constate que le garde-manger est en lecture seule : aucune action d'ajout, de modification ou de suppression n'est proposée. Le jeu de départ est cependant conservé de façon à pouvoir être édité plus tard (jalon 72h) sans devoir refaire la façon dont il est stocké.

**Why this priority**: l'état de l'appli au MVP1 est « garde-manger non modifiable » ; c'est une limite à respecter plutôt qu'une valeur ajoutée, mais elle évite d'exposer des actions non finies.

**Independent Test**: parcourir la page principale et vérifier qu'aucun contrôle de modification n'existe, puis vérifier que le jeu de départ est lu depuis un stockage de données distinct de l'affichage.

**Acceptance Scenarios**:

1. **Given** la page principale, **When** l'utilisateur cherche à modifier un ingrédient, **Then** aucune action d'ajout, de modification ou de suppression n'est disponible.
2. **Given** le jeu de départ, **When** il est chargé au premier démarrage, **Then** il est enregistré dans le stockage de l'application et relu depuis ce stockage aux démarrages suivants.

---

### Edge Cases

- Que se passe-t-il quand le serveur ne répond pas ? La page affiche un message compréhensible à la place de la liste, avec la possibilité de réessayer.
- Que se passe-t-il si le garde-manger est vide ? La page affiche un message explicite (« Votre garde-manger est vide ») sans erreur.
- Que se passe-t-il pendant le chargement ? Un indicateur de chargement remplace la liste.
- Que se passe-t-il avec un nom accentué ou comportant des caractères spéciaux (« œufs », « crème fraîche ») ? Il s'affiche correctement.
- Que se passe-t-il quand la liste est longue sur un petit écran ? Elle reste lisible et défilable sans casser la mise en page.
- Que se passe-t-il quand le jeu de départ est déjà présent au démarrage suivant ? Il n'est pas dupliqué.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Le système MUST fournir un jeu de départ d'ingrédients, livré avec l'application, contenant entre 35 et 45 ingrédients courants distincts.
- **FR-002**: Chaque ingrédient du jeu de départ MUST avoir un nom, une quantité strictement positive et une unité conforme au contrat d'échange (feature 002).
- **FR-003**: Le jeu de départ MUST être varié (féculents, produits laitiers et œufs, légumes, condiments et épices, matières grasses, produits de pâtisserie) et permettre de réaliser au moins cinq recettes différentes.
- **FR-004**: Le système MUST charger le jeu de départ dans son stockage au premier démarrage, sans le dupliquer aux démarrages suivants.
- **FR-005**: Le système MUST fournir la lecture du garde-manger à l'interface conformément au contrat d'échange (feature 002).
- **FR-006**: L'interface MUST afficher la liste du garde-manger avec, pour chaque ingrédient, le nom, la quantité et l'unité, dans un ordre stable (alphabétique par défaut).
- **FR-007**: L'interface MUST afficher un indicateur pendant le chargement, un message d'erreur avec possibilité de réessayer en cas d'échec, et un message dédié quand le garde-manger est vide.
- **FR-008**: L'interface MUST NOT proposer d'action d'ajout, de modification ou de suppression d'ingrédient au MVP1.
- **FR-009**: Le système MUST NOT exposer, au MVP1, de moyen de modifier le garde-manger depuis l'interface ou depuis les échanges définis par le contrat.
- **FR-010**: Le stockage du garde-manger MUST permettre l'ajout futur de la modification des ingrédients (jalon 72h) sans changer la forme des données exposées à l'interface.
- **FR-011**: Le contenu affiché MUST rester identique d'un lancement à l'autre tant que le jeu de départ n'est pas modifié.

### Key Entities *(include if feature involves data)*

- **Ingrédient du garde-manger**: produit disponible ; nom unique, quantité strictement positive, unité.
- **Garde-manger**: ensemble des ingrédients de l'utilisateur ; au MVP1 un seul garde-manger, issu du jeu de départ, sans propriétaire (pas de compte).
- **Jeu de départ**: contenu initial livré avec l'application, source du garde-manger au premier démarrage.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: La liste complète du garde-manger est visible en moins de 2 secondes après l'ouverture de la page, dans les conditions normales de fonctionnement local.
- **SC-002**: 100 % des ingrédients du jeu de départ s'affichent avec nom, quantité et unité, sans doublon.
- **SC-003**: Le jeu de départ compte entre 35 et 45 ingrédients et permet de réaliser au moins 5 recettes différentes, dont un plat salé et un dessert, validé par relecture.
- **SC-004**: Le contenu affiché est identique sur 3 lancements successifs.
- **SC-005**: Aucune action de modification du garde-manger n'est accessible depuis l'interface.
- **SC-006**: Les 4 états de la page (chargement, liste, vide, erreur) sont chacun démontrables et couverts par un test.

## Assumptions

- L'utilisateur est un utilisateur unique, sans compte ni profil (état de l'appli au MVP1).
- La liste exacte des ingrédients est choisie à l'étape de plan ; la piste du cahier des charges (`ingrds_500.txt` du dépôt hackora/Food) peut servir de source pour les noms, les quantités étant ajoutées par l'équipe. Elle est à confirmer, c'est une décision de contenu et non de périmètre.
- Les noms d'ingrédients sont en français.
- Les unités sont celles fixées par le contrat d'échange (feature 002) ; cette feature ne les redéfinit pas.
- Les quantités sont numériques ; les quantités approximatives (« une poignée ») sont hors MVP1.
- Les features 001 (squelette) et 002 (contrat) sont des prérequis.
- L'autocomplétion et la saisie manuelle sont hors périmètre (jalon 72h).
- Aucune authentification n'est nécessaire.
