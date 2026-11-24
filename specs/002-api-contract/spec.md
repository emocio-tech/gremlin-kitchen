# Feature Specification: Contrat d'échange entre l'interface et le serveur

**Feature Branch**: `002-api-contract`

**Created**: 2026-11-23

**Status**: Draft

**Input**: User description: "Définir et figer le contrat d'échange entre l'interface et le serveur pour le MVP1, afin que le front et le back puissent être développés en parallèle. Le contrat décrit : la lecture du garde-manger (liste d'ingrédients avec nom, quantité et unité) ; la demande de génération de recettes ; la réponse de génération, composée de recettes structurées (titre, nombre de couverts, temps de préparation et de cuisson, ingrédients avec quantités, étapes) ; et le format des erreurs (génération impossible, réponse du modèle invalide, service indisponible). Le contrat est écrit dans un document partagé, accompagné d'exemples de réponses valides et invalides, et toute modification ultérieure doit être explicite et documentée."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Développer l'interface et le serveur en parallèle à partir d'un contrat unique (Priority: P1)

Un développeur de l'équipe ouvre le document de contrat et y trouve, sans ambiguïté, ce que l'interface peut demander au serveur et ce que le serveur doit répondre pour les trois échanges du MVP1 : lire le garde-manger, demander des recettes, recevoir des recettes. Il peut ainsi développer sa partie sans attendre l'autre, en s'appuyant sur les exemples fournis.

**Why this priority**: la constitution impose de figer le contrat au début du jalon 24h ; sans lui, les features 003 (garde-manger), 004 (génération) et 005 (écran) ne peuvent pas avancer en parallèle à trois.

**Independent Test**: faire relire le document par un développeur qui n'a pas participé à sa rédaction ; il doit pouvoir produire, pour chaque échange, une requête et une réponse conformes sans poser de question.

**Acceptance Scenarios**:

1. **Given** le document de contrat, **When** un développeur cherche la forme de la lecture du garde-manger, **Then** il y trouve la liste d'ingrédients avec, pour chacun, le nom, la quantité et l'unité, plus un exemple complet.
2. **Given** le document de contrat, **When** un développeur cherche comment demander des recettes, **Then** il y trouve la forme de la demande de génération et ce qu'elle contient (au MVP1, aucune préférence), plus un exemple.
3. **Given** le document de contrat, **When** un développeur cherche la forme d'une recette, **Then** il y trouve les champs d'une recette (titre, nombre de couverts, temps de préparation, temps de cuisson, ingrédients avec quantités, étapes), leur caractère obligatoire ou facultatif et un exemple de réponse de génération valide.
4. **Given** le document de contrat, **When** un développeur cherche les cas d'échec, **Then** il y trouve le format commun des erreurs et les trois cas du MVP1 : génération impossible, réponse du modèle invalide, service indisponible.

---

### User Story 2 - Vérifier la conformité avec des exemples valides et invalides (Priority: P1)

Un développeur utilise les exemples du contrat comme jeu de données de référence : les exemples valides servent de réponses types (par exemple pour les réponses simulées dans les tests du serveur et pour les maquettes de l'interface), les exemples invalides servent à vérifier que les réponses non conformes sont détectées et rejetées.

**Why this priority**: les réponses du LLM sont non fiables (constitution, principe III) ; le contrat n'est utile à la validation que s'il distingue précisément le valide de l'invalide, avec des cas concrets réutilisables dans les tests des deux côtés.

**Independent Test**: prendre chaque exemple du dossier et vérifier mécaniquement s'il respecte ou non les règles du contrat ; les exemples valides sont acceptés, les invalides sont refusés pour la raison annoncée.

**Acceptance Scenarios**:

1. **Given** les exemples valides du contrat, **When** on les vérifie contre les règles du contrat, **Then** tous sont acceptés.
2. **Given** les exemples invalides du contrat, **When** on les vérifie contre les règles du contrat, **Then** chacun est refusé et la raison du refus correspond à celle documentée avec l'exemple.
3. **Given** le jeu d'exemples, **When** on en dresse la liste, **Then** il couvre au minimum : une génération avec plusieurs recettes, un garde-manger valide, et pour les réponses invalides un champ obligatoire manquant, un type incorrect, une quantité négative ou nulle, une liste d'étapes vide, une réponse qui n'est pas du JSON, et chacune des trois erreurs du MVP1.
4. **Given** un exemple utilisé par un test d'un côté, **When** le même exemple est utilisé par l'autre côté, **Then** il s'agit du même fichier, sans copie divergente.

---

### User Story 3 - Faire évoluer le contrat de façon explicite (Priority: P2)

Quand l'équipe doit modifier le contrat après son gel (champ ajouté, renommé ou retiré, nouvelle erreur), elle consigne la modification dans le document, avec sa date, sa raison et son impact sur chaque partie, avant de modifier le code. Chaque développeur peut ainsi savoir ce qui a changé depuis sa dernière lecture.

**Why this priority**: la constitution exige que tout changement ultérieur soit explicite et documenté ; c'est moins urgent que le contrat lui-même, mais le mécanisme doit exister dès le gel.

**Independent Test**: simuler une modification (ajout d'un champ facultatif) en suivant la règle documentée et vérifier que l'historique permet de retrouver quoi, quand, pourquoi et qui est concerné.

**Acceptance Scenarios**:

1. **Given** le contrat gelé, **When** un développeur le consulte, **Then** il y voit un numéro de version et un historique des modifications (initialement une seule entrée : le gel).
2. **Given** le besoin de modifier le contrat, **When** l'équipe applique la règle documentée, **Then** une nouvelle entrée d'historique indique la date, le motif, la nature du changement (compatible ou non) et les parties impactées.
3. **Given** une modification non compatible, **When** elle est consignée, **Then** le numéro de version change de manière visible et l'entrée précise ce que chaque partie doit adapter.

---

### Edge Cases

- Un garde-manger vide : le contrat précise ce que renvoie la lecture du garde-manger (une liste vide, pas une erreur) et ce que répond la génération (génération impossible, avec un motif explicite).
- Une génération qui produit zéro recette exploitable après validation : elle est traitée comme « génération impossible », pas comme un succès vide.
- Une recette partiellement valide dans une réponse du modèle : le contrat précise si la réponse entière est rejetée ou si seule la recette fautive est écartée.
- Des quantités approximatives (« une poignée ») : hors MVP1, le contrat n'accepte que des quantités numériques avec unité ; ce choix et son évolution prévue au jalon 72h sont consignés.
- Des caractères accentués ou spéciaux dans les noms d'ingrédients et les étapes : le contrat les accepte tels quels.
- Un champ inconnu dans une réponse : le contrat précise s'il est ignoré ou rejeté.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Le contrat MUST être écrit dans un document partagé, versionné dans le dépôt, lisible par les trois développeurs et leurs agents, et constituer la source de vérité unique des échanges entre l'interface et le serveur au MVP1.
- **FR-002**: Le contrat MUST décrire l'échange « lecture du garde-manger » : une liste d'ingrédients où chaque ingrédient a un nom, une quantité et une unité.
- **FR-003**: Le contrat MUST décrire l'échange « demande de génération de recettes » : ce que contient la demande (au MVP1, aucune préférence ni demande libre) et le comportement attendu du serveur.
- **FR-004**: Le contrat MUST décrire la réponse de génération : une liste de recettes structurées.
- **FR-005**: Chaque recette MUST comporter : un titre, un nombre de couverts, un temps de préparation, un temps de cuisson, une liste d'ingrédients avec quantité et unité, et une liste ordonnée d'étapes.
- **FR-006**: Le contrat MUST préciser, pour chaque champ : son type, son unité éventuelle, son caractère obligatoire ou facultatif et ses valeurs admises (par exemple quantité strictement positive, nombre de couverts entier positif, au moins une étape).
- **FR-007**: Le contrat MUST définir un format d'erreur commun contenant au minimum un code stable lisible par la machine et un message compréhensible par l'utilisateur.
- **FR-008**: Le contrat MUST décrire au minimum trois erreurs : génération impossible, réponse du modèle invalide, service indisponible, chacune avec son code, son message type, la situation qui la provoque et ce que l'interface doit proposer à l'utilisateur.
- **FR-009**: Le contrat MUST être accompagné d'exemples valides couvrant chaque échange (garde-manger, demande, réponse de génération avec plusieurs recettes) et d'exemples invalides couvrant les cas listés dans l'User Story 2.
- **FR-010**: Chaque exemple invalide MUST indiquer la règle du contrat qu'il viole.
- **FR-011**: Les exemples MUST être stockés sous une forme lisible par les tests automatisés des deux côtés, et partagés sans duplication.
- **FR-012**: Le contrat MUST fournir un moyen de vérification mécanique d'un échange (par exemple un schéma de validation) permettant de dire automatiquement si un exemple est conforme.
- **FR-013**: Le contrat MUST porter un numéro de version et un historique des modifications ; chaque entrée MUST consigner la date, le motif, la nature du changement (compatible ou non) et les parties impactées.
- **FR-014**: Le document MUST énoncer la règle de gel : après le gel, toute modification passe par une entrée d'historique avant toute modification du code concerné.
- **FR-015**: Le contrat MUST préciser les cas limites listés ci-dessus (garde-manger vide, zéro recette exploitable, recette partiellement valide, champ inconnu, quantités non numériques).
- **FR-016**: Le contrat MUST NOT exposer de donnée hors périmètre MVP1 (profil, préférences, demande libre, comptes) ; il MUST indiquer comment ces ajouts seront introduits (champs facultatifs ajoutés par versions compatibles).

### Key Entities *(include if feature involves data)*

- **Ingrédient du garde-manger**: un produit disponible chez l'utilisateur ; nom, quantité (nombre strictement positif), unité.
- **Garde-manger**: collection d'ingrédients du garde-manger ; peut être vide.
- **Demande de génération**: requête de recettes ; au MVP1 elle ne contient aucune préférence, le garde-manger étant celui connu du serveur.
- **Recette**: proposition de plat ; titre, nombre de couverts, temps de préparation, temps de cuisson, ingrédients de la recette, étapes ordonnées.
- **Ingrédient de recette**: produit nécessaire à une recette ; nom, quantité, unité.
- **Réponse de génération**: ensemble de recettes renvoyé à l'interface.
- **Erreur**: échec d'un échange ; code stable, message utilisateur, éventuellement détails techniques non affichés.
- **Version du contrat**: numéro et historique datés des modifications.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Un développeur n'ayant pas participé à la rédaction produit, à partir du seul document, des requêtes et des réponses conformes pour les 3 échanges du MVP1 sans poser de question à l'auteur dans 90 % des cas relevés lors de la relecture (au moins 3 relecteurs sur 3 relisent sans blocage).
- **SC-002**: 100 % des exemples valides sont acceptés et 100 % des exemples invalides sont refusés par la vérification mécanique, pour la raison documentée.
- **SC-003**: Le jeu d'exemples contient au moins 1 exemple valide par échange et au moins 8 exemples invalides couvrant tous les cas listés dans l'User Story 2.
- **SC-004**: Après le gel, 0 modification du contrat n'est faite sans entrée d'historique correspondante, vérifiable en relisant l'historique du dépôt.
- **SC-005**: Le contrat est figé et approuvé par les trois développeurs avant le démarrage du code des features 003, 004 et 005.
- **SC-006**: Les trois erreurs du MVP1 sont chacune décrites avec code, message, déclencheur et comportement attendu de l'interface (3 sur 3).

## Assumptions

- Les lecteurs principaux sont les trois développeurs et leurs agents de développement ; il n'y a pas d'utilisateur final direct, l'utilisateur final bénéficiant du contrat via l'interface (messages d'erreur compréhensibles, recettes complètes).
- Au MVP1, le garde-manger est un jeu de départ fixe connu du serveur (feature 003) : la demande de génération ne le transporte pas et ne contient aucune préférence.
- Les quantités sont numériques et strictement positives, associées à une unité d'un ensemble fini fixé par le contrat ; les quantités approximatives (« une poignée ») sont repoussées au jalon 72h. L'ensemble exact des unités est fixé lors du plan.
- Les temps sont exprimés en minutes entières ; le nombre de couverts est un entier positif.
- Le contrat est indépendant d'un modèle de langage précis : il décrit ce que le serveur renvoie à l'interface, pas ce que le modèle renvoie au serveur, bien que le même format de recette serve de référence pour valider la réponse du modèle.
- Une réponse du modèle dont la structure globale est invalide est traitée comme « réponse du modèle invalide » après nouvelle tentative (voir feature 004). Une recette invalide au sein d'une réponse par ailleurs valide est écartée et les autres recettes sont conservées ; si plus aucune recette ne reste, l'erreur « génération impossible » est renvoyée (voir feature 004).
- Le choix du format technique d'échange et de l'outil de description du contrat est laissé à `/speckit-plan` ; la contrainte retenue est que les exemples et la vérification soient exploitables par les tests des deux côtés.
- La feature 001 (squelette) est un prérequis : elle fournit l'endroit où ranger le contrat dans le dépôt et la vérification de santé, qui est le seul échange déjà existant et qui n'est pas redéfini ici.
- Aucune authentification, aucun versionnage d'URL ni aucune pagination ne sont nécessaires au MVP1.
