# Feature Specification: Génération de recettes par LLM

**Feature Branch**: `004-recipe-generation`

**Created**: 2026-11-23

**Status**: Draft

**Input**: User description: "L'application génère des recettes réalisables avec le contenu du garde-manger. Sur demande, le serveur envoie le garde-manger à un modèle de langage réel et renvoie à l'interface une liste de recettes structurées conformes au contrat. L'appel au modèle passe par une interface dédiée : l'application ne dépend pas d'un modèle précis et changer de modèle ne demande aucune modification du reste de l'application. Le fournisseur, la clé d'accès et les paramètres se configurent hors du code, et la clé n'est jamais versionnée. Les réponses du modèle sont considérées comme non fiables : leur structure est validée, une nouvelle tentative est faite si la réponse est invalide, puis une erreur claire est renvoyée si les tentatives échouent. Une recette qui utilise un ingrédient absent du garde-manger ou une quantité supérieure à celle disponible n'est pas proposée. Les erreurs du fournisseur (clé invalide, quota dépassé, indisponibilité, délai dépassé) sont traduites en erreurs claires pour l'utilisateur. Seul un modèle de langage produit les recettes (Nova Lite a priori, modèle non définitif) : aucun catalogue de recettes externe n'est utilisé. Les tests automatisés n'appellent jamais le vrai fournisseur."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Obtenir des recettes réalisables avec son garde-manger (Priority: P1)

Avec une clé d'accès configurée, l'utilisateur déclenche la génération et reçoit des recettes réellement produites par un modèle de langage, structurées selon le contrat d'échange (titre, couverts, temps, ingrédients avec quantités, étapes) et chacune réalisable avec ce qu'il possède.

**Why this priority**: c'est le cœur du produit et le critère de sortie du MVP1 : « un clic produit des recettes cohérentes avec le contenu des placards », avec un vrai modèle.

**Independent Test**: avec une clé valide configurée en local, faire une demande de génération et vérifier que les recettes sont conformes au contrat et n'utilisent que des ingrédients du garde-manger dans les quantités disponibles ; vérifier la même chose, côté logique de validation, avec des réponses simulées par mock.

**Acceptance Scenarios**:

1. **Given** une clé d'accès valide configurée, **When** l'utilisateur déclenche la génération, **Then** des recettes produites par le modèle s'affichent, conformes au contrat.
2. **Given** une réponse du modèle, **When** une recette utilise un ingrédient absent du garde-manger, **Then** elle n'est pas proposée à l'utilisateur.
3. **Given** une réponse du modèle, **When** une recette demande plus d'un ingrédient que la quantité disponible, **Then** elle n'est pas proposée à l'utilisateur.
4. **Given** une réponse du modèle contenant à la fois des recettes valides et des recettes incohérentes, **When** la réponse est traitée, **Then** seules les recettes valides et cohérentes sont renvoyées.
5. **Given** dix générations successives avec le vrai modèle, **When** on observe les résultats, **Then** la majorité aboutit à des recettes valides, sans erreur visible pour l'utilisateur (voir SC-002).

---

### User Story 2 - Tolérer les réponses non fiables du modèle (Priority: P1)

Quand le modèle répond avec un format invalide (texte non structuré, champ manquant, valeur absurde), l'application ne plante pas : elle le détecte, redemande une génération un nombre limité de fois, puis renvoie une erreur claire si aucune réponse valide n'est obtenue.

**Why this priority**: les réponses d'un modèle de langage sont non fiables (constitution, principe III) ; sans cette protection, l'utilisateur verrait des erreurs ou des recettes incohérentes dès les premiers essais.

**Independent Test**: avec un mock du générateur programmé pour répondre d'abord de manière invalide puis valide, vérifier le succès après nouvelle tentative ; le programmer pour répondre toujours de manière invalide et vérifier l'erreur « réponse du modèle invalide ».

**Acceptance Scenarios**:

1. **Given** un générateur qui renvoie une réponse invalide puis une réponse valide, **When** une génération est demandée, **Then** les recettes valides sont renvoyées sans erreur visible.
2. **Given** un générateur qui renvoie uniquement des réponses invalides, **When** le nombre maximal de tentatives est atteint, **Then** l'erreur « réponse du modèle invalide » du contrat est renvoyée.
3. **Given** une réponse valide dont aucune recette n'est cohérente avec le garde-manger, **When** elle est traitée, **Then** l'erreur « génération impossible » du contrat est renvoyée, pas une liste vide.

---

### User Story 3 - Configurer le fournisseur sans toucher au code ni exposer de secret (Priority: P1)

Un développeur configure le fournisseur, le modèle et la clé d'accès sur son poste, en dehors du code, avec une procédure documentée. La clé n'est jamais versionnée. Sans clé valide configurée, l'application démarre quand même : le reste de l'application reste utilisable et la génération renvoie « service indisponible ».

**Why this priority**: la constitution interdit de commiter un secret ; trois développeurs doivent pouvoir travailler chacun avec leur propre clé, ou sans clé (par exemple sur le front).

**Independent Test**: démarrer l'application sans clé et vérifier qu'elle démarre, que la génération renvoie « service indisponible » et que le journal indique que la clé est absente ; démarrer avec une clé et vérifier le passage au vrai modèle ; inspecter le dépôt pour vérifier l'absence de secret.

**Acceptance Scenarios**:

1. **Given** aucune clé valide configurée, **When** l'application démarre, **Then** elle démarre normalement, un message d'information indique dans les journaux que la clé est absente, et une demande de génération renvoie « service indisponible ».
2. **Given** une clé configurée hors du code, **When** l'application démarre, **Then** elle utilise le vrai modèle.
3. **Given** le dépôt, **When** on l'inspecte, **Then** il ne contient aucune clé, et le fichier de configuration locale contenant la clé est exclu du versionnement.
4. **Given** la documentation, **When** un développeur la suit, **Then** il sait où placer la clé et quel paramètre choisit le fournisseur et le modèle.

---

### User Story 4 - Comprendre les erreurs du fournisseur (Priority: P2)

Quand le fournisseur échoue (clé invalide, quota dépassé, indisponibilité, délai dépassé), l'utilisateur reçoit l'une des erreurs claires du contrat, sans détail technique ni secret, et le développeur retrouve la cause exacte dans les journaux.

**Why this priority**: les accès à un fournisseur externe échouent régulièrement (clé, quota, réseau) ; sans traduction, l'utilisateur ne comprend pas, et le développeur perd du temps à diagnostiquer.

**Independent Test**: simuler chaque erreur du fournisseur avec un mock de l'interface de génération (jamais le vrai fournisseur) et vérifier l'erreur du contrat renvoyée et l'entrée de journal correspondante.

**Acceptance Scenarios**:

1. **Given** une clé invalide, **When** une génération est demandée, **Then** l'erreur « service indisponible » du contrat est renvoyée et le journal indique que la clé est refusée, sans l'afficher.
2. **Given** un quota dépassé, **When** une génération est demandée, **Then** l'erreur « service indisponible » est renvoyée avec un message invitant à réessayer plus tard, et le journal indique le dépassement de quota.
3. **Given** un fournisseur injoignable ou trop lent, **When** une génération est demandée, **Then** l'erreur « service indisponible » est renvoyée dans le délai maximal d'attente.

---

### User Story 5 - Changer de modèle sans toucher au reste (Priority: P3)

Un développeur change de modèle ou de fournisseur en changeant uniquement la configuration et, si le fournisseur est nouveau, le composant d'accès à ce fournisseur ; la génération, la validation, le contrôle de cohérence, l'interface et les tests ne bougent pas.

**Why this priority**: le modèle n'est pas définitif ; la constitution impose cette isolation (principe II), mais elle n'est vérifiée en pratique que lorsqu'un changement a lieu.

**Independent Test**: changer le paramètre de modèle dans la configuration et vérifier que l'application utilise le nouveau modèle sans autre modification de code ; brancher un second générateur factice et vérifier que la génération, la validation et le contrôle de cohérence fonctionnent sans modification.

**Acceptance Scenarios**:

1. **Given** deux générateurs conformes à la même interface, **When** on change de l'un à l'autre, **Then** la génération, la validation et le contrôle de cohérence fonctionnent à l'identique.
2. **Given** un autre modèle du même fournisseur, **When** on change le paramètre de modèle, **Then** l'application l'utilise sans modification de code.
3. **Given** la suite de tests automatisés, **When** elle est lancée avec ou sans clé configurée, **Then** elle passe entièrement sans appeler un vrai modèle.

---

### Edge Cases

- Que se passe-t-il quand le garde-manger est vide ? « Génération impossible » avec un motif explicite, sans appeler le générateur.
- Que se passe-t-il pour le sel, l'eau et l'huile non listés ? Une liste courte d'ingrédients de base tolérés hors garde-manger est définie dans le plan ; tout autre ingrédient absent écarte la recette.
- Que se passe-t-il quand une recette utilise le même ingrédient sous un nom légèrement différent (« œuf » / « œufs », « Tomate » / « tomates ») ? La comparaison ignore la casse, les accents et le pluriel ; la règle exacte est définie dans le plan.
- Que se passe-t-il quand les unités diffèrent (grammes dans la recette, kilos dans le garde-manger) ? Les conversions simples sont gérées ; une unité incompatible écarte la recette.
- Que se passe-t-il quand le modèle renvoie trop de recettes ? Le nombre est limité au maximum prévu par le contrat.
- Que se passe-t-il quand deux demandes arrivent en même temps ? Chacune est traitée indépendamment, sans mélange de résultats.
- Que se passe-t-il quand le modèle renvoie des champs inconnus ? La règle du contrat (feature 002) s'applique.
- Que se passe-t-il si la clé est configurée mais vide ou mal formée ? L'application le détecte au démarrage, l'indique dans les journaux et se comporte comme sans clé (démarrage normal, génération en « service indisponible »).
- Que se passe-t-il si le modèle renvoie du texte autour du format structuré (explication avant ou après) ? La partie structurée est extraite si possible, sinon la réponse est invalide.
- Que se passe-t-il si la réponse est très longue ou tronquée ? Elle est détectée comme invalide et traitée par les nouvelles tentatives.
- Que se passe-t-il si les coûts augmentent (nombreuses générations) ? Une limite configurable du nombre de générations par durée protège le budget (valeur au plan).
- Que se passe-t-il si le contenu envoyé au modèle contient des données personnelles ? Seul le contenu du garde-manger est envoyé ; aucune donnée personnelle n'existe au MVP1.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Le serveur MUST offrir à l'interface la demande de génération de recettes définie par le contrat (feature 002).
- **FR-002**: Sur demande, le serveur MUST lire le garde-manger, l'envoyer au modèle en demandant une réponse dans le format structuré défini par le contrat, puis renvoyer à l'interface une liste de recettes conformes au contrat.
- **FR-003**: Tout appel au modèle MUST passer par une interface unique et dédiée ; le reste de l'application MUST NOT dépendre d'un modèle ou d'un fournisseur précis.
- **FR-004**: Le système MUST fournir un générateur réel, branché derrière cette interface, qui interroge le fournisseur externe configuré.
- **FR-005**: Changer de modèle au sein d'un même fournisseur MUST se faire par configuration seule.
- **FR-006**: Le fournisseur, le modèle, la clé d'accès et les paramètres d'appel (délai maximal, nombre de tentatives) MUST être configurables hors du code.
- **FR-007**: La clé d'accès MUST NOT être versionnée ; le dépôt MUST exclure les fichiers de configuration locale contenant des secrets.
- **FR-008**: Sans clé valide configurée (absente, vide ou mal formée), l'application MUST démarrer, MUST l'indiquer dans les journaux, et toute demande de génération MUST renvoyer l'erreur « service indisponible » du contrat.
- **FR-009**: La clé d'accès MUST NOT apparaître dans les réponses à l'interface, les messages d'erreur ni les journaux.
- **FR-010**: Le serveur MUST valider la structure de chaque réponse du modèle selon le contrat (champs obligatoires, types, valeurs admises) avant toute utilisation.
- **FR-011**: En cas de réponse invalide, le serveur MUST relancer la génération, jusqu'à un nombre maximal de tentatives configurable (défaut : 3 tentatives au total).
- **FR-012**: Si aucune réponse valide n'est obtenue après le nombre maximal de tentatives, le serveur MUST renvoyer l'erreur « réponse du modèle invalide » du contrat.
- **FR-013**: Le serveur MUST écarter toute recette contenant un ingrédient absent du garde-manger (hors liste d'ingrédients de base tolérés).
- **FR-014**: Le serveur MUST écarter toute recette demandant, pour un ingrédient, une quantité supérieure à celle disponible dans le garde-manger.
- **FR-015**: Si, après validation et contrôle de cohérence, aucune recette ne reste, le serveur MUST renvoyer l'erreur « génération impossible » du contrat.
- **FR-016**: Les erreurs du fournisseur (clé refusée, quota dépassé, indisponibilité, délai maximal d'attente dépassé) MUST être traduites en erreur « service indisponible » du contrat, sans détail technique.
- **FR-017**: Une demande sur garde-manger vide MUST renvoyer « génération impossible » sans appeler le générateur.
- **FR-018**: Les recettes MUST être produites uniquement par un modèle de langage ; le serveur MUST NOT interroger de catalogue de recettes externe.
- **FR-019**: Le serveur MUST NOT renvoyer à l'interface de détail technique interne (réponse brute du modèle, trace) dans les erreurs affichables.
- **FR-020**: Le serveur MUST consigner dans ses journaux les tentatives invalides, les recettes écartées et chaque erreur du fournisseur, avec leur raison ou cause précise, sans y inscrire de secret.
- **FR-021**: Les tests automatisés MUST simuler le générateur par des mocks de l'interface de génération ; aucun test automatisé MUST NOT appeler le vrai fournisseur, avec ou sans clé configurée.
- **FR-022**: Le système MUST disposer d'une limite configurable de nombre de générations par durée, protégeant le budget (valeur par défaut fixée au plan).
- **FR-023**: La documentation MUST décrire la procédure d'obtention et de placement de la clé, ainsi que le choix du fournisseur et du modèle.
- **FR-024**: Un parcours de démonstration manuel MUST être documenté pour valider le critère de sortie du MVP1 avec le vrai modèle, en dehors des tests automatisés.

### Key Entities *(include if feature involves data)*

- **Demande de génération**: déclenchement de la génération ; au MVP1 sans préférence.
- **Générateur de recettes**: composant interchangeable qui reçoit un garde-manger et renvoie une proposition de recettes ; l'implémentation réelle interroge un fournisseur externe.
- **Configuration du fournisseur**: fournisseur, modèle, délai maximal, nombre de tentatives, limite de générations ; la clé d'accès est un secret local.
- **Recette**: structure définie par le contrat (feature 002).
- **Résultat de validation**: pour chaque recette proposée, accepté ou écarté avec une raison (structure invalide, ingrédient absent, quantité insuffisante).
- **Erreur du fournisseur**: cause précise (clé, quota, indisponibilité, délai) associée à l'erreur du contrat renvoyée à l'utilisateur.
- **Erreur de génération**: l'une des trois erreurs du contrat (génération impossible, réponse du modèle invalide, service indisponible).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Le critère de sortie du MVP1 est atteint : un clic produit, avec le vrai modèle, des recettes cohérentes avec le contenu des placards, démontré au moins une fois de bout en bout.
- **SC-002**: Sur 10 générations successives avec le vrai modèle, au moins 8 aboutissent à des recettes valides sans erreur visible pour l'utilisateur, nouvelles tentatives comprises.
- **SC-003**: 100 % des recettes affichées sont conformes au contrat et réalisables avec le garde-manger ; les recettes incohérentes du modèle sont écartées avant l'affichage.
- **SC-004**: Sur un jeu d'au moins 10 réponses simulées incohérentes (ingrédient absent, quantité excessive, champ manquant, texte non structuré, unité incompatible), 100 % des recettes fautives sont écartées.
- **SC-005**: Une réponse invalide suivie d'une réponse valide aboutit à un succès pour l'utilisateur dans 100 % des essais ; trois réponses invalides consécutives aboutissent à l'erreur « réponse du modèle invalide » dans 100 % des essais.
- **SC-006**: Pour chaque erreur du contrat (génération impossible, réponse invalide, service indisponible), un test démontre qu'elle est renvoyée dans la situation prévue ; chacune des quatre erreurs du fournisseur (clé refusée, quota dépassé, indisponibilité, délai dépassé) aboutit à une erreur claire du contrat et à une entrée de journal distincte.
- **SC-007**: Sans clé valide configurée, l'application démarre et renvoie « service indisponible » à la génération dans 100 % des essais.
- **SC-008**: Un examen du dépôt, de l'historique et des journaux ne trouve aucune clé d'accès.
- **SC-009**: La suite de tests automatisés ne réalise aucun appel réseau vers un vrai fournisseur et passe à 100 %, avec ou sans clé configurée.
- **SC-010**: Remplacer un générateur par un autre, ou changer de modèle au sein d'un fournisseur, ne demande aucune modification en dehors du composant générateur et de la configuration, vérifiable par un second générateur factice dans les tests.

## Assumptions

- Les features 001 (squelette), 002 (contrat) et 003 (garde-manger) sont des prérequis ; la 004 s'appuie sur le garde-manger fixe de la 003.
- Le fournisseur du modèle est connu et accessible ; Nova Lite est le modèle visé a priori, non définitif, d'où la configuration hors du code. Cette spec reste volontairement indépendante du fournisseur.
- Chaque développeur utilise sa propre clé en local, ou travaille sans clé (génération en « service indisponible »).
- Le nombre de recettes par demande est fixé par le plan (défaut : 3 recettes) ; ce nombre est précisé au contrat.
- Le nombre maximal de tentatives est de 3 au total par défaut ; le délai maximal d'attente est fixé au plan (défaut : 60 secondes par tentative) ; la limite de générations par durée est fixée au plan.
- La liste d'ingrédients de base tolérés hors garde-manger (eau, sel, poivre, huile par exemple) est réduite et fixée au plan ; tout autre ingrédient absent écarte la recette.
- La politique pour une recette invalide au sein d'une réponse par ailleurs valide est : la recette fautive est écartée et les autres sont conservées ; la réponse entière n'est déclarée invalide que si sa structure globale l'est. Cette politique est reprise dans le contrat (feature 002).
- Seul le contenu du garde-manger est transmis au modèle ; aucune donnée personnelle n'existe au MVP1.
- Les tests automatisés utilisent des mocks de l'interface de génération ; la validation avec le vrai modèle est manuelle (parcours de démonstration).
- Le contrôle des allergènes et le profil utilisateur sont hors périmètre : ils relèvent du jalon 48h ; au MVP1 le contrôle porte sur la cohérence avec le garde-manger.
- Aucune authentification n'est nécessaire.
