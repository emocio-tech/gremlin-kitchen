# Feature Specification: Connexion au vrai LLM

**Feature Branch**: `006-real-llm-provider`

**Created**: 2026-11-23

**Status**: Draft

**Input**: User description: "Brancher un vrai modèle de langage derrière l'interface de génération de recettes, pour que les recettes proposées soient réellement produites par un modèle (Nova Lite a priori, modèle non définitif). Le fournisseur, la clé d'accès et les paramètres se configurent hors du code, la clé n'est jamais versionnée, et l'application démarre avec le générateur de test si aucune clé n'est configurée. Le modèle reçoit le contenu du garde-manger et doit répondre dans le format structuré attendu. Changer de modèle ne demande aucune modification du reste de l'application. Les erreurs du fournisseur (clé invalide, quota dépassé, indisponibilité, délai dépassé) sont traduites en erreurs claires pour l'utilisateur. Les tests automatisés n'appellent jamais ce fournisseur."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Obtenir de vraies recettes générées par un modèle (Priority: P1)

Avec une clé d'accès configurée, l'utilisateur clique sur « Générer des recettes » et reçoit des recettes réellement produites par un modèle de langage, cohérentes avec le contenu de son garde-manger.

**Why this priority**: c'est le critère de sortie du MVP1 : « un clic produit des recettes cohérentes avec le contenu des placards », avec un vrai modèle et non le générateur de test.

**Independent Test**: configurer une clé valide en local, lancer l'application, cliquer sur le bouton et vérifier que les recettes diffèrent du jeu de test, sont conformes au contrat et n'utilisent que des ingrédients du garde-manger.

**Acceptance Scenarios**:

1. **Given** une clé d'accès valide configurée, **When** l'utilisateur déclenche la génération, **Then** des recettes produites par le modèle s'affichent, conformes au contrat.
2. **Given** les recettes affichées, **When** on les compare au garde-manger, **Then** elles n'utilisent que des ingrédients disponibles dans les quantités disponibles (ou la liste d'ingrédients de base tolérés).
3. **Given** dix générations successives avec le vrai modèle, **When** on observe les résultats, **Then** la majorité aboutit à des recettes valides, sans erreur visible pour l'utilisateur (voir SC-002).

---

### User Story 2 - Configurer le fournisseur sans toucher au code ni exposer de secret (Priority: P1)

Un développeur configure le fournisseur, le modèle et la clé d'accès sur son poste, en dehors du code, avec une procédure documentée. La clé n'est jamais versionnée. Sans clé configurée, l'application démarre et fonctionne avec le générateur de test.

**Why this priority**: la constitution interdit de commiter un secret ; trois développeurs doivent pouvoir travailler chacun avec leur propre clé, ou sans clé.

**Independent Test**: démarrer l'application sans clé et vérifier qu'elle fonctionne avec le générateur de test ; démarrer avec une clé et vérifier le passage au vrai modèle ; inspecter le dépôt pour vérifier l'absence de secret.

**Acceptance Scenarios**:

1. **Given** aucune clé configurée, **When** l'application démarre, **Then** elle démarre normalement et utilise le générateur de test, avec un message d'information dans les journaux.
2. **Given** une clé configurée hors du code, **When** l'application démarre, **Then** elle utilise le vrai modèle.
3. **Given** le dépôt, **When** on l'inspecte, **Then** il ne contient aucune clé, et le fichier de configuration locale contenant la clé est exclu du versionnement.
4. **Given** la documentation, **When** un développeur la suit, **Then** il sait où placer la clé, quel paramètre choisit le fournisseur et le modèle, et comment revenir au générateur de test.

---

### User Story 3 - Comprendre les erreurs du fournisseur (Priority: P2)

Quand le fournisseur échoue (clé invalide, quota dépassé, indisponibilité, délai dépassé), l'utilisateur reçoit l'une des erreurs claires du contrat, sans détail technique ni secret, et le développeur retrouve la cause exacte dans les journaux.

**Why this priority**: les accès à un fournisseur externe échouent régulièrement (clé, quota, réseau) ; sans traduction, l'utilisateur ne comprend pas, et le développeur perd du temps à diagnostiquer.

**Independent Test**: simuler chaque erreur du fournisseur avec un faux serveur local (jamais le vrai fournisseur) et vérifier l'erreur du contrat renvoyée et l'entrée de journal correspondante.

**Acceptance Scenarios**:

1. **Given** une clé invalide, **When** une génération est demandée, **Then** l'erreur « service indisponible » du contrat est renvoyée et le journal indique que la clé est refusée, sans l'afficher.
2. **Given** un quota dépassé, **When** une génération est demandée, **Then** l'erreur « service indisponible » est renvoyée avec un message invitant à réessayer plus tard, et le journal indique le dépassement de quota.
3. **Given** un fournisseur injoignable ou trop lent, **When** une génération est demandée, **Then** l'erreur « service indisponible » est renvoyée dans le délai maximal d'attente.
4. **Given** une réponse du modèle non conforme au format attendu, **When** les nouvelles tentatives échouent, **Then** l'erreur « réponse du modèle invalide » est renvoyée.

---

### User Story 4 - Changer de modèle sans modifier le reste de l'application (Priority: P3)

Un développeur change de modèle ou de fournisseur en changeant uniquement la configuration et, si le fournisseur est nouveau, le composant d'accès à ce fournisseur ; la génération, la validation, le contrôle de cohérence, l'interface et les tests ne bougent pas.

**Why this priority**: le modèle n'est pas définitif ; c'est la garantie donnée par la constitution (principe II), mais elle est vérifiée en pratique seulement quand un changement a lieu.

**Independent Test**: changer le paramètre de modèle dans la configuration et vérifier que l'application utilise le nouveau modèle sans autre modification de code.

**Acceptance Scenarios**:

1. **Given** un autre modèle du même fournisseur, **When** on change le paramètre de modèle, **Then** l'application l'utilise sans modification de code.
2. **Given** la suite de tests automatisés, **When** elle est lancée avec ou sans clé configurée, **Then** elle utilise toujours le générateur de test et passe.

---

### Edge Cases

- Que se passe-t-il si la clé est configurée mais vide ou mal formée ? L'application le détecte au démarrage, l'indique dans les journaux et se comporte comme sans clé (générateur de test), ou refuse de démarrer selon la règle du plan, avec un message clair.
- Que se passe-t-il si le modèle renvoie du texte autour du format structuré (explication avant ou après) ? La partie structurée est extraite si possible, sinon la réponse est invalide.
- Que se passe-t-il si le modèle renvoie des recettes incohérentes avec le garde-manger ? Le contrôle de la feature 004 les écarte.
- Que se passe-t-il si la réponse est très longue ou tronquée ? Elle est détectée comme invalide et traitée par les nouvelles tentatives.
- Que se passe-t-il si les coûts augmentent (nombreuses générations) ? Une limite configurable du nombre de générations par durée protège le budget (valeur au plan).
- Que se passe-t-il si le contenu envoyé au modèle contient des données personnelles ? Seul le contenu du garde-manger est envoyé ; aucune donnée personnelle n'existe au MVP1.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Le système MUST fournir un générateur de recettes réel, branché derrière l'interface de génération de la feature 004, sans modifier cette interface.
- **FR-002**: Le fournisseur, le modèle, la clé d'accès et les paramètres d'appel (délai maximal, nombre de tentatives) MUST être configurables hors du code.
- **FR-003**: La clé d'accès MUST NOT être versionnée ; le dépôt MUST exclure les fichiers de configuration locale contenant des secrets.
- **FR-004**: Sans clé configurée, l'application MUST démarrer et utiliser le générateur de test, en l'indiquant dans les journaux.
- **FR-005**: La clé d'accès MUST NOT apparaître dans les réponses à l'interface, les messages d'erreur ni les journaux.
- **FR-006**: Le générateur réel MUST envoyer au modèle le contenu du garde-manger et demander une réponse dans le format structuré défini par le contrat (feature 002).
- **FR-007**: La réponse du modèle MUST suivre le même traitement que celle du générateur de test : validation de la structure, nouvelles tentatives, contrôle de cohérence avec le garde-manger (feature 004).
- **FR-008**: Les erreurs du fournisseur (clé refusée, quota dépassé, indisponibilité, délai dépassé) MUST être traduites en erreurs du contrat sans détail technique.
- **FR-009**: Chaque erreur du fournisseur MUST être journalisée avec sa cause précise, pour le diagnostic, sans inclure de secret.
- **FR-010**: Changer de modèle au sein d'un même fournisseur MUST se faire par configuration seule.
- **FR-011**: Les tests automatisés MUST utiliser exclusivement le générateur de test ou un faux fournisseur local ; ils MUST NOT appeler le vrai fournisseur, avec ou sans clé configurée.
- **FR-012**: La documentation MUST décrire la procédure d'obtention et de placement de la clé, le choix du fournisseur et du modèle, et le retour au générateur de test.
- **FR-013**: Le système MUST disposer d'une limite configurable de nombre de générations par durée, protégeant le budget (valeur par défaut fixée au plan).
- **FR-014**: Un parcours de démonstration manuel MUST être documenté pour valider le critère de sortie du MVP1 avec le vrai modèle, en dehors des tests automatisés.

### Key Entities *(include if feature involves data)*

- **Générateur réel**: variante du générateur de recettes qui interroge un fournisseur externe.
- **Configuration du fournisseur**: fournisseur, modèle, délai maximal, nombre de tentatives, limite de générations ; la clé d'accès est un secret local.
- **Erreur du fournisseur**: cause précise (clé, quota, indisponibilité, délai) associée à l'erreur du contrat renvoyée à l'utilisateur.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Le critère de sortie du MVP1 est atteint : un clic produit, avec le vrai modèle, des recettes cohérentes avec le contenu des placards, démontré au moins une fois de bout en bout.
- **SC-002**: Sur 10 générations successives avec le vrai modèle, au moins 8 aboutissent à des recettes valides sans erreur visible pour l'utilisateur, nouvelles tentatives comprises.
- **SC-003**: 100 % des recettes affichées sont conformes au contrat et réalisables avec le garde-manger ; les recettes incohérentes du modèle sont écartées avant l'affichage.
- **SC-004**: Sans clé configurée, l'application démarre et fonctionne avec le générateur de test dans 100 % des essais.
- **SC-005**: Un examen du dépôt, de l'historique et des journaux ne trouve aucune clé d'accès.
- **SC-006**: Chacune des quatre erreurs du fournisseur (clé refusée, quota dépassé, indisponibilité, délai dépassé) aboutit à une erreur claire du contrat et à une entrée de journal distincte, vérifié avec un faux fournisseur local.
- **SC-007**: La suite de tests automatisés ne réalise aucun appel réseau vers un vrai fournisseur et passe à 100 %, avec ou sans clé configurée.
- **SC-008**: Changer de modèle au sein d'un fournisseur demande une modification de configuration uniquement, sans modification de code ni de test.

## Assumptions

- Les features 001 à 005 sont des prérequis ; la 006 s'appuie sur l'interface de génération, le contrat et la validation de la 004.
- Le fournisseur et le mode d'accès exact à Nova Lite sans AWS ne sont pas encore tranchés (cahier des charges §5 et §6) : c'est le bloquant à lever avant le démarrage du plan de cette feature, avec le propriétaire de la clé et le budget. Cette spec reste volontairement indépendante du fournisseur.
- Nova Lite est le modèle visé a priori ; il n'est pas définitif, d'où la configuration hors du code.
- Chaque développeur utilise sa propre clé en local ou travaille sans clé avec le générateur de test.
- Les paramètres par défaut (délai maximal, 3 tentatives, limite de générations par durée) sont fixés au plan, en cohérence avec la feature 004.
- Seul le contenu du garde-manger est transmis au modèle ; aucune donnée personnelle n'existe au MVP1.
- La validation avec le vrai modèle est manuelle (parcours de démonstration) ; les tests automatisés utilisent un faux fournisseur local si nécessaire.
- Le contrôle des allergènes et le profil utilisateur sont hors périmètre (jalon 48h).
