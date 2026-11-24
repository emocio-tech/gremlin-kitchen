# Feature Specification: Squelette technique et lancement local

**Feature Branch**: `001-technical-skeleton`

**Created**: 2026-11-23

**Status**: Draft

**Input**: User description: "Mettre en place le squelette de l'application Gremlin Kitchen pour que l'équipe puisse la lancer en local et la faire évoluer. L'application comporte une interface web et un serveur, avec une base de données embarquée qui ne demande aucune installation. Le développeur lance chaque partie avec une procédure documentée simple et ouvre l'interface dans son navigateur. L'interface affiche une page d'accueil Gremlin Kitchen qui indique si le serveur répond (vérification de santé). Les commandes de build, de lancement et de test (dont un test seul) sont documentées. Aucun conteneur, déploiement ou service cloud n'est nécessaire, et aucun secret n'est versionné."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Lancer l'application en local et voir qu'elle fonctionne (Priority: P1)

Un développeur de l'équipe clone le dépôt sur un poste propre, suit la procédure documentée pour démarrer le serveur puis l'interface, ouvre l'interface dans son navigateur et voit la page d'accueil Gremlin Kitchen. La page indique que le serveur répond.

**Why this priority**: c'est la première tranche verticale démontrable du projet : sans application qui démarre de bout en bout, aucune autre feature (garde-manger, génération de recettes) ne peut être développée ni démontrée.

**Independent Test**: depuis un clone propre, exécuter la procédure documentée, ouvrir l'interface dans le navigateur et constater l'affichage de « serveur disponible » sur la page d'accueil.

**Acceptance Scenarios**:

1. **Given** un clone propre du dépôt et les prérequis documentés installés, **When** le développeur suit la procédure de lancement du serveur puis de l'interface, **Then** l'interface est accessible dans le navigateur et affiche la page d'accueil Gremlin Kitchen.
2. **Given** le serveur et l'interface démarrés, **When** la page d'accueil se charge, **Then** elle affiche que le serveur est disponible.
3. **Given** l'interface démarrée mais le serveur arrêté, **When** la page d'accueil se charge, **Then** elle affiche que le serveur est indisponible, sans plantage ni écran vide.
4. **Given** le serveur démarré, **When** il s'initialise, **Then** sa base de données embarquée est prête sans aucune installation ni configuration manuelle.

---

### User Story 2 - Construire, tester et lancer via des commandes documentées (Priority: P2)

Un développeur (ou un agent) trouve dans la documentation les commandes pour construire, lancer et tester chaque partie, y compris l'exécution d'un seul test, et les utilise sans autre connaissance du projet.

**Why this priority**: les trois développeurs et leurs agents doivent travailler en parallèle dès la feature suivante ; des commandes connues et fiables conditionnent la méthode « tests et code propre » du projet.

**Independent Test**: suivre uniquement la documentation pour construire chaque partie, lancer l'ensemble de ses tests, puis lancer un test seul, et obtenir un résultat de succès à chaque étape.

**Acceptance Scenarios**:

1. **Given** un clone propre, **When** le développeur exécute la commande de build documentée de chaque partie, **Then** le build réussit.
2. **Given** le squelette livré, **When** le développeur exécute la commande de test documentée de chaque partie, **Then** les tests s'exécutent et passent.
3. **Given** le squelette livré, **When** le développeur exécute la commande documentée pour lancer un test précis, **Then** seul ce test s'exécute et passe.
4. **Given** la documentation du dépôt, **When** un agent la consulte, **Then** il y trouve les commandes de build, de lancement et de test (dont le test seul).

---

### User Story 3 - Travailler sans dépendance externe ni secret versionné (Priority: P3)

Un développeur démarre et teste l'application sans conteneur, sans service cloud, sans base de données à installer et sans fournir de secret. Aucun secret ne figure dans le dépôt, et une convention claire indique où placer les secrets locaux futurs.

**Why this priority**: c'est une contrainte du projet (exécution locale uniquement, aucun secret commité) ; elle doit être posée dès le départ, mais elle ne bloque pas la démonstration du squelette.

**Independent Test**: sur un poste sans conteneur ni compte cloud, lancer et tester l'application ; inspecter le dépôt pour confirmer l'absence de secret et la présence d'une exclusion des fichiers de secrets locaux.

**Acceptance Scenarios**:

1. **Given** un poste sans conteneur, sans accès cloud et sans base de données installée, **When** le développeur suit la procédure documentée, **Then** l'application démarre et les tests passent.
2. **Given** le dépôt du squelette, **When** on l'inspecte, **Then** il ne contient aucun secret et les fichiers de secrets locaux sont exclus du versionnement.

---

### Edge Cases

- Que se passe-t-il quand le serveur est lent à répondre à la page d'accueil ? La page indique un état « vérification en cours », puis bascule sur disponible ou indisponible sans rester bloquée.
- Que se passe-t-il quand le port prévu pour le serveur ou l'interface est déjà utilisé ? La documentation indique le symptôme et comment changer de port.
- Que se passe-t-il quand un prérequis (outil ou version) manque ? La documentation liste les prérequis et leurs versions minimales pour que l'écart soit identifiable.
- Que se passe-t-il au deuxième lancement du serveur ? La base embarquée redémarre sans erreur et sans manipulation manuelle.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Le dépôt MUST contenir une interface web et un serveur, exécutables en local sur un poste de développeur.
- **FR-002**: Le serveur MUST disposer d'une base de données embarquée prête à l'emploi, sans installation ni configuration manuelle.
- **FR-003**: Le serveur MUST exposer une vérification de santé indiquant s'il est opérationnel.
- **FR-004**: L'interface MUST afficher une page d'accueil Gremlin Kitchen indiquant si le serveur répond, en distinguant les états « vérification en cours », « disponible » et « indisponible ».
- **FR-005**: L'interface MUST rester utilisable (page affichée, état « indisponible ») quand le serveur est arrêté.
- **FR-006**: Le développeur MUST pouvoir lancer chaque partie (serveur, interface) avec une procédure documentée simple, et ouvrir l'interface dans son navigateur.
- **FR-007**: La documentation MUST décrire les prérequis (outils et versions minimales) pour lancer le projet.
- **FR-008**: La documentation MUST fournir, pour chaque partie, la commande de build, la commande de lancement, la commande de test et la commande pour exécuter un test seul.
- **FR-009**: Chaque partie MUST fournir au moins un test automatisé passant qui valide le squelette (santé côté serveur, affichage de l'état côté interface).
- **FR-010**: Le lancement, le build et les tests MUST fonctionner sans conteneur, sans déploiement, sans service cloud et sans réseau externe.
- **FR-011**: Le dépôt MUST NOT contenir de secret, et MUST exclure du versionnement les fichiers de secrets et de configuration locale.
- **FR-012**: La structure du squelette MUST permettre d'ajouter ensuite des fonctionnalités par domaine (garde-manger, recettes, etc.) sans réorganisation, conformément aux conventions d'architecture du projet.
- **FR-013**: Le fichier d'instructions du projet (`CLAUDE.md`) MUST être mis à jour avec les commandes de build, de lint (si outillé) et de test documentées.

### Key Entities *(include if feature involves data)*

- **Statut du serveur**: état de disponibilité du serveur (disponible, indisponible), restitué à l'utilisateur sur la page d'accueil. Aucune donnée métier n'est persistée dans cette feature.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Un développeur disposant des prérequis documentés obtient la page d'accueil avec « serveur disponible » en moins de 15 minutes à partir d'un clone propre, en suivant uniquement la documentation.
- **SC-002**: Le lancement de l'application nécessite au maximum une commande par partie (serveur, interface), sans aucune étape d'installation de base de données ni de service tiers.
- **SC-003**: 100 % des commandes documentées (build, lancement, test, test seul) s'exécutent avec succès sur un clone propre.
- **SC-004**: Les suites de tests des deux parties s'exécutent entièrement hors-ligne et passent à 100 %.
- **SC-005**: Un examen du dépôt ne trouve aucun secret versionné.
- **SC-006**: Quand le serveur est arrêté, la page d'accueil affiche « indisponible » en moins de 5 secondes, sans erreur bloquante.

## Assumptions

- Les utilisateurs de cette feature sont les trois développeurs de l'équipe et leurs agents de développement ; il n'y a pas encore d'utilisateur final.
- La stack technique (interface Angular, serveur Spring Boot, base embarquée) est celle fixée par la constitution et le cahier des charges ; le choix précis de la base embarquée (H2 proposée) et des versions d'outils est tranché à l'étape de plan.
- Le poste de développement cible est un poste individuel ; le système d'exploitation de référence est Windows, sans exclure les autres.
- Cette feature ne contient aucune fonctionnalité métier (garde-manger, recettes, préférences) : ces éléments relèvent des features suivantes du MVP1.
- Le contrat d'échange détaillé entre l'interface et le serveur (garde-manger, recettes, erreurs) est hors périmètre : il fait l'objet de la feature 002. Seule la vérification de santé est définie ici.
- Aucune authentification n'est nécessaire à ce stade.
- Le démarrage simultané des deux parties par une commande unique n'est pas exigé ; une procédure par partie suffit (voir la constitution : « une procédure documentée par partie »).
