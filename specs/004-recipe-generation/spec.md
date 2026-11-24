# Feature Specification: Génération de recettes (avec LLM de test)

**Feature Branch**: `004-recipe-generation`

**Created**: 2026-11-23

**Status**: Draft

**Input**: User description: "L'application génère des recettes réalisables avec le contenu du garde-manger. Sur demande, le serveur envoie le garde-manger à un générateur de recettes et renvoie à l'interface une liste de recettes structurées conformes au contrat. Le générateur est interchangeable : l'application ne dépend pas d'un modèle précis, et un générateur de test, déterministe et sans réseau, est fourni pour tous les tests automatisés. Les réponses du générateur sont considérées comme non fiables : leur structure est validée, une nouvelle tentative est faite si la réponse est invalide, puis une erreur claire est renvoyée si les tentatives échouent. Une recette qui utilise un ingrédient absent du garde-manger ou une quantité supérieure à celle disponible n'est pas proposée. Seul un modèle de langage produit les recettes : aucun catalogue de recettes externe n'est utilisé."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Obtenir des recettes réalisables avec son garde-manger (Priority: P1)

Sur demande, l'application produit une liste de recettes structurées, chacune réalisable avec ce que l'utilisateur possède. Les recettes respectent le contrat d'échange (titre, couverts, temps, ingrédients avec quantités, étapes).

**Why this priority**: c'est le cœur du produit et le critère de sortie du MVP1 : « un clic produit des recettes cohérentes avec le contenu des placards ».

**Independent Test**: avec le générateur de test, faire une demande de génération et vérifier que la réponse contient des recettes conformes au contrat, utilisant uniquement des ingrédients du garde-manger dans les quantités disponibles.

**Acceptance Scenarios**:

1. **Given** un garde-manger de départ et un générateur de test, **When** une demande de génération est faite, **Then** la réponse contient plusieurs recettes conformes au contrat.
2. **Given** une réponse du générateur, **When** une recette utilise un ingrédient absent du garde-manger, **Then** elle n'est pas proposée à l'utilisateur.
3. **Given** une réponse du générateur, **When** une recette demande plus d'un ingrédient que la quantité disponible, **Then** elle n'est pas proposée à l'utilisateur.
4. **Given** une réponse du générateur contenant à la fois des recettes valides et des recettes incohérentes, **When** la réponse est traitée, **Then** seules les recettes valides et cohérentes sont renvoyées.

---

### User Story 2 - Tolérer les réponses non fiables du générateur (Priority: P1)

Quand le générateur répond avec un format invalide (texte non structuré, champ manquant, valeur absurde), l'application ne plante pas : elle le détecte, redemande une génération un nombre limité de fois, puis renvoie une erreur claire si aucune réponse valide n'est obtenue.

**Why this priority**: les réponses d'un modèle de langage sont non fiables (constitution, principe III) ; sans cette protection, l'utilisateur verrait des erreurs ou des recettes incohérentes dès les premiers essais.

**Independent Test**: avec un générateur de test programmé pour répondre d'abord de manière invalide puis valide, vérifier le succès après nouvelle tentative ; le programmer pour échouer systématiquement et vérifier l'erreur « réponse du modèle invalide ».

**Acceptance Scenarios**:

1. **Given** un générateur qui renvoie une réponse invalide puis une réponse valide, **When** une génération est demandée, **Then** les recettes valides sont renvoyées sans erreur visible.
2. **Given** un générateur qui renvoie uniquement des réponses invalides, **When** le nombre maximal de tentatives est atteint, **Then** l'erreur « réponse du modèle invalide » du contrat est renvoyée.
3. **Given** un générateur indisponible ou trop lent, **When** une génération est demandée, **Then** l'erreur « service indisponible » du contrat est renvoyée dans le délai maximal d'attente.
4. **Given** une réponse valide dont aucune recette n'est cohérente avec le garde-manger, **When** elle est traitée, **Then** l'erreur « génération impossible » du contrat est renvoyée, pas une liste vide.

---

### User Story 3 - Changer de générateur sans toucher au reste (Priority: P3)

Un développeur remplace le générateur de test par un autre (autre modèle, autre fournisseur) en ne modifiant que ce qui concerne le générateur, et tous les tests automatisés continuent d'utiliser le générateur de test sans réseau.

**Why this priority**: le modèle n'est pas définitif ; la constitution impose cette isolation (principe II). Elle conditionne la feature 006.

**Independent Test**: brancher un second générateur factice et vérifier que la génération, la validation et le contrôle de cohérence fonctionnent sans modification ; lancer toute la suite de tests hors-ligne.

**Acceptance Scenarios**:

1. **Given** deux générateurs conformes à la même interface, **When** on change de l'un à l'autre, **Then** la génération, la validation et le contrôle de cohérence fonctionnent à l'identique.
2. **Given** la suite de tests automatisés, **When** elle est lancée sans réseau, **Then** elle passe entièrement.
3. **Given** un test automatisé, **When** il s'exécute, **Then** il n'appelle aucun vrai modèle de langage.

---

### Edge Cases

- Que se passe-t-il quand le garde-manger est vide ? « Génération impossible » avec un motif explicite, sans appeler le générateur.
- Que se passe-t-il pour le sel, l'eau et l'huile non listés ? Une liste courte d'ingrédients de base tolérés hors garde-manger est définie dans le plan ; tout autre ingrédient absent écarte la recette.
- Que se passe-t-il quand une recette utilise le même ingrédient sous un nom légèrement différent (« œuf » / « œufs », « Tomate » / « tomates ») ? La comparaison ignore la casse, les accents et le pluriel ; la règle exacte est définie dans le plan.
- Que se passe-t-il quand les unités diffèrent (grammes dans la recette, kilos dans le garde-manger) ? Les conversions simples sont gérées ; une unité incompatible écarte la recette.
- Que se passe-t-il quand le générateur renvoie trop de recettes ? Le nombre est limité au maximum prévu par le contrat.
- Que se passe-t-il quand deux demandes arrivent en même temps ? Chacune est traitée indépendamment, sans mélange de résultats.
- Que se passe-t-il quand le générateur renvoie des champs inconnus ? La règle du contrat (feature 002) s'applique.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Le serveur MUST offrir à l'interface la demande de génération de recettes définie par le contrat (feature 002).
- **FR-002**: Sur demande, le serveur MUST lire le garde-manger, l'envoyer au générateur de recettes, puis renvoyer à l'interface une liste de recettes conformes au contrat.
- **FR-003**: Tout appel au générateur MUST passer par une interface unique et dédiée ; le reste de l'application MUST NOT dépendre d'un modèle ou d'un fournisseur précis.
- **FR-004**: Un générateur de test déterministe, sans accès réseau, MUST être fourni ; il MUST pouvoir être programmé pour renvoyer des réponses valides, invalides, lentes ou en échec.
- **FR-005**: Les tests automatisés MUST utiliser exclusivement le générateur de test ; aucun test automatisé MUST NOT appeler un vrai modèle.
- **FR-006**: Le serveur MUST valider la structure de chaque réponse du générateur selon le contrat (champs obligatoires, types, valeurs admises) avant toute utilisation.
- **FR-007**: En cas de réponse invalide, le serveur MUST relancer la génération, jusqu'à un nombre maximal de tentatives configurable (défaut : 3 tentatives au total).
- **FR-008**: Si aucune réponse valide n'est obtenue après le nombre maximal de tentatives, le serveur MUST renvoyer l'erreur « réponse du modèle invalide » du contrat.
- **FR-009**: Le serveur MUST écarter toute recette contenant un ingrédient absent du garde-manger (hors liste d'ingrédients de base tolérés).
- **FR-010**: Le serveur MUST écarter toute recette demandant, pour un ingrédient, une quantité supérieure à celle disponible dans le garde-manger.
- **FR-011**: Si, après validation et contrôle de cohérence, aucune recette ne reste, le serveur MUST renvoyer l'erreur « génération impossible » du contrat.
- **FR-012**: Si le générateur est inaccessible ou dépasse le délai maximal d'attente, le serveur MUST renvoyer l'erreur « service indisponible » du contrat.
- **FR-013**: Une demande sur garde-manger vide MUST renvoyer « génération impossible » sans appeler le générateur.
- **FR-014**: Les recettes MUST être produites uniquement par un modèle de langage ; le serveur MUST NOT interroger de catalogue de recettes externe.
- **FR-015**: Le serveur MUST NOT renvoyer à l'interface de détail technique interne (réponse brute du modèle, trace) dans les erreurs affichables.
- **FR-016**: Le serveur MUST consigner dans ses journaux les tentatives invalides et les recettes écartées, avec la raison, sans y inscrire de secret.

### Key Entities *(include if feature involves data)*

- **Demande de génération**: déclenchement de la génération ; au MVP1 sans préférence.
- **Générateur de recettes**: composant interchangeable qui reçoit un garde-manger et renvoie une proposition de recettes ; l'implémentation de test et l'implémentation réelle (feature 006) en sont deux variantes.
- **Recette**: structure définie par le contrat (feature 002).
- **Résultat de validation**: pour chaque recette proposée, accepté ou écarté avec une raison (structure invalide, ingrédient absent, quantité insuffisante).
- **Erreur de génération**: l'une des trois erreurs du contrat.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Avec le générateur de test, 100 % des recettes renvoyées à l'interface sont conformes au contrat et réalisables avec le garde-manger fourni.
- **SC-002**: Sur un jeu d'au moins 10 réponses de test incohérentes (ingrédient absent, quantité excessive, champ manquant, texte non structuré, unité incompatible), 100 % des recettes fautives sont écartées.
- **SC-003**: Une réponse invalide suivie d'une réponse valide aboutit à un succès pour l'utilisateur dans 100 % des essais ; trois réponses invalides consécutives aboutissent à l'erreur « réponse du modèle invalide » dans 100 % des essais.
- **SC-004**: La suite de tests automatisés s'exécute entièrement hors-ligne, sans appel à un vrai modèle, et passe à 100 %.
- **SC-005**: Remplacer un générateur par un autre ne demande aucune modification en dehors du composant générateur, vérifiable par un second générateur factice dans les tests.
- **SC-006**: Pour chaque erreur du contrat (génération impossible, réponse invalide, service indisponible), un test démontre qu'elle est renvoyée dans la situation prévue.

## Assumptions

- Les features 001 (squelette), 002 (contrat) et 003 (garde-manger) sont des prérequis ; la 004 s'appuie sur le garde-manger fixe de la 003.
- Le nombre de recettes par demande est fixé par le plan (défaut : 3 recettes) ; ce nombre est précisé au contrat.
- Le nombre maximal de tentatives est de 3 au total par défaut ; le délai maximal d'attente est fixé au plan (défaut : 60 secondes par tentative).
- La liste d'ingrédients de base tolérés hors garde-manger (eau, sel, poivre, huile par exemple) est réduite et fixée au plan ; tout autre ingrédient absent écarte la recette.
- La politique pour une recette invalide au sein d'une réponse par ailleurs valide est : la recette fautive est écartée et les autres sont conservées ; la réponse entière n'est déclarée invalide que si sa structure globale l'est. Cette politique est cohérente avec le contrat et précisée au plan.
- Le contrôle des allergènes est hors périmètre : il relève du jalon 48h ; au MVP1 le contrôle porte sur la cohérence avec le garde-manger.
- Le connecteur vers un vrai modèle est hors périmètre (feature 006).
- Aucune authentification n'est nécessaire.
