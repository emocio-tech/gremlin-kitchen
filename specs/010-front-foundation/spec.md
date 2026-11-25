# Feature Specification: Socle front et navigation pour le jalon 48h

**Feature Branch**: `010-front-foundation` (spécification rédigée sur la branche `spec-mvp2-48h`)

**Created**: 2026-11-25

**Status**: Draft

**Input**: User description: "Socle front et navigation pour le jalon 48h. Cette feature ne livre aucune fonctionnalité métier : elle prépare le terrain pour 007 (garde-manger modifiable et autocomplétion), 008 (envie en texte libre) et 009 (profil et allergènes). Elle couvre : (a) une coque d'application avec en-tête et navigation entre trois destinations Garde-manger / Profil / Recettes, chacune chargée à la demande, avec des écrans Profil et Recettes vides mais atteignables ; (b) l'adresse de l'API configurable par environnement ; (c) une gestion partagée des états de chargement et des erreurs de l'API ; (d) l'intégration de l'écran de génération de la branche 005 dans cette structure ; (e) la non-régression de l'écran garde-manger en lecture seule et de l'écran de santé."

## Ordre d'exécution (à lire en premier)

**Cette feature doit être livrée AVANT les features 006 à 009.** Ordre d'exécution : **010, puis 006, puis 007 / 008 / 009**. La numérotation « 010 » est seulement l'ordre de création des specs : elle ne reflète pas l'ordre de réalisation. Les specs 007, 008 et 009 s'appuient sur ce socle (coque, navigation, configuration d'URL d'API, gestion partagée du chargement et des erreurs).

## Clarifications

### Session 2026-11-25

- Q : où vit le panneau de génération de la feature 005 une fois la navigation en place ? → R : il migre vers la destination « Recettes » et n'est plus affiché sous le garde-manger
- Q : le socle affiche-t-il les avis de génération ? → R : non, le socle ne consomme que le contrat 1.0.0 (sans avis) ; l'affichage des avis dans l'écran « Recettes » est livré par la spec 009
- Q : comment l'écran « Recettes » connaît-il l'état du garde-manger pour son panneau de génération ? → R : il lit lui-même le garde-manger (lecture de `GET /api/pantry`, via un service de sa propre feature) à chaque ouverture de l'écran, sans état partagé ni import d'une feature dans une autre ; les modifications faites avec la 007 sont prises en compte à la prochaine ouverture de « Recettes »
- Q : qui rédige les messages d'erreur affichés (dont « génération impossible ») ? → R : le front, d'après le code d'erreur ; le champ `message` du contrat est informatif (l'écart avec la formulation de contract/README sera levé au plan)

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Naviguer entre Garde-manger, Profil et Recettes (Priority: P1)

L'utilisatrice ouvre l'application et voit une coque commune : un en-tête avec le nom de l'application et une navigation à trois destinations, « Garde-manger », « Profil » et « Recettes ». Elle passe de l'une à l'autre sans recharger la page. La destination courante est visible. L'écran Profil est pour l'instant vide (un message indique qu'il arrive), mais atteignable : il est prêt à être rempli par la feature 009. L'écran Recettes affiche le panneau de génération migré de la feature 005 (User Story 5) et est prêt à recevoir le champ d'envie de la feature 008.

**Why this priority**: sans destinations atteignables, aucune des features 007, 008 et 009 n'a d'endroit où se brancher ; c'est le prérequis commun du jalon 48h.

**Independent Test**: ouvrir l'application, cliquer successivement sur chaque destination et vérifier l'écran affiché, l'indication de la destination courante et l'absence de rechargement complet.

**Acceptance Scenarios**:

1. **Given** l'application ouverte, **When** l'utilisatrice regarde la page, **Then** elle voit l'en-tête et les trois destinations « Garde-manger », « Profil » et « Recettes ».
2. **Given** n'importe quelle destination, **When** l'utilisatrice en choisit une autre, **Then** l'écran correspondant s'affiche et la destination courante est signalée visuellement et pour un lecteur d'écran.
3. **Given** l'ouverture de l'application à la racine, **When** la page s'affiche, **Then** la destination par défaut est « Garde-manger » (comportement actuel conservé).
4. **Given** l'écran Profil encore vide, **When** l'utilisatrice l'ouvre, **Then** elle voit un message clair indiquant que l'écran sera disponible prochainement, sans erreur.
5. **Given** une destination jamais visitée, **When** l'utilisatrice y accède pour la première fois, **Then** son code n'est chargé qu'à ce moment-là (chargement à la demande).

---

### User Story 2 - Retrouver l'existant intact (Priority: P1)

L'écran garde-manger en lecture seule et l'écran de santé du serveur continuent de fonctionner comme avant, désormais à l'intérieur de la coque. Tous les tests front existants restent verts.

**Why this priority**: le socle ne doit rien casser ; la démonstration du MVP1 reste valable pendant la construction du MVP2.

**Independent Test**: exécuter la suite de tests front existante et parcourir le garde-manger et l'écran de santé à la main.

**Acceptance Scenarios**:

1. **Given** la destination « Garde-manger », **When** elle s'affiche, **Then** la liste en lecture seule, ses états de chargement, d'erreur avec nouvel essai, de vide et de liste se comportent comme avant la feature.
2. **Given** l'adresse de l'écran de santé, **When** l'utilisatrice l'ouvre, **Then** l'état du serveur s'affiche comme avant.
3. **Given** la suite de tests front existante, **When** elle est exécutée, **Then** tous les tests passent sans avoir été supprimés ni affaiblis (seuls des ajustements dus au déplacement dans la coque sont admis).

---

### User Story 3 - Changer d'environnement sans toucher au code des features (Priority: P1)

L'équipe peut pointer l'interface vers une autre adresse d'API selon l'environnement (développement local, tests, autre poste) en modifiant un seul endroit de configuration. Aujourd'hui l'adresse `localhost:8080` est écrite en dur dans chaque service d'accès à l'API ; après cette feature, aucune feature n'écrit d'adresse de serveur : toutes s'appuient sur la configuration commune.

**Why this priority**: les trois features suivantes ajoutent chacune des appels à l'API ; sans configuration commune, l'adresse serait recopiée à chaque fois.

**Independent Test**: changer l'adresse configurée, relancer l'interface et vérifier que tous les appels (garde-manger, santé, génération) visent la nouvelle adresse ; vérifier qu'aucune adresse de serveur n'est écrite en dur ailleurs que dans la configuration.

**Acceptance Scenarios**:

1. **Given** l'environnement de développement par défaut, **When** l'interface appelle l'API, **Then** elle vise `http://localhost:8080` comme aujourd'hui, sans configuration supplémentaire.
2. **Given** une autre adresse configurée pour un environnement, **When** l'interface est construite ou lancée pour cet environnement, **Then** tous les appels visent cette adresse.
3. **Given** le code des features, **When** on le relit, **Then** aucune adresse de serveur n'y est écrite en dur.

---

### User Story 4 - Chargement et erreurs cohérents partout (Priority: P2)

Quelle que soit la feature, un appel à l'API se déroule de la même manière du point de vue de l'utilisatrice : un indicateur de chargement pendant l'attente, puis soit le résultat, soit un message d'erreur en français, compréhensible, propre à la cause et sans détail technique, avec la possibilité de réessayer. Les messages sont cohérents avec le format d'erreur commun du contrat d'échange (code stable et message compréhensible), ainsi qu'avec les cas « serveur injoignable » et « délai dépassé » qui n'ont pas de réponse du serveur. Les features 007, 008 et 009 réutilisent cette gestion au lieu de la réécrire.

**Why this priority**: les trois features suivantes ont chacune des chargements et des erreurs à afficher ; la mutualisation évite trois variantes incohérentes, mais le garde-manger actuel fonctionne déjà, d'où une priorité un cran en dessous.

**Independent Test**: simuler les cas succès, lenteur, erreur du serveur avec code du contrat, serveur injoignable et délai dépassé, et vérifier l'indicateur et le message affichés dans une destination.

**Acceptance Scenarios**:

1. **Given** un appel à l'API en cours, **When** l'utilisatrice regarde l'écran, **Then** un indicateur de chargement est visible, annoncé aux lecteurs d'écran.
2. **Given** une réponse d'erreur portant un code et un message du contrat, **When** elle est reçue, **Then** l'utilisatrice voit un message en français, lisible, sans détail technique, fidèle à la cause.
3. **Given** un serveur injoignable ou un délai dépassé, **When** l'appel échoue, **Then** l'utilisatrice voit un message « service indisponible » distinct des erreurs du contrat.
4. **Given** une réponse d'erreur inattendue ou un code d'erreur inconnu, **When** elle est reçue, **Then** un message générique compréhensible s'affiche, sans planter.
5. **Given** un message d'erreur affiché, **When** l'utilisatrice relance l'action, **Then** le message disparaît et le chargement reprend.
6. **Given** le garde-manger existant, **When** il charge ou échoue, **Then** il utilise cette gestion partagée et son comportement visible reste identique.

---

### User Story 5 - Intégrer l'écran de génération dans la coque (Priority: P2)

L'écran de génération de recettes livré par la feature 005 (panneau de génération intégré à l'écran garde-manger : bouton « Générer des recettes », chargement, liste de recettes, erreurs) trouve sa place dans la structure de navigation, sans changer son comportement. Le panneau migre vers la destination « Recettes » ; il n'est plus affiché sous le garde-manger.

**Why this priority**: la feature 008 (envie en texte libre) ajoute son champ « sur l'écran de génération des recettes » ; la destination « Recettes » est l'endroit prévu pour la recevoir. Sans cette intégration, le panneau resterait un corps étranger dans l'écran garde-manger.

**Independent Test**: après intégration, ouvrir « Recettes », lancer une génération (réponse simulée conforme au contrat) et vérifier que tous les comportements de la feature 005 (chargement, double clic ignoré, liste, erreurs, relance) sont inchangés.

**Acceptance Scenarios**:

1. **Given** la destination « Recettes », **When** l'utilisatrice clique sur « Générer des recettes », **Then** le comportement est celui défini par la feature 005 (chargement, désactivation du bouton, liste ou erreur).
2. **Given** la destination « Garde-manger », **When** elle s'affiche, **Then** elle ne contient plus le panneau de génération, mais uniquement le garde-manger.
3. **Given** un garde-manger vide ou indisponible, **When** l'utilisatrice ouvre « Recettes », **Then** le bouton est désactivé avec la raison expliquée (règle de la feature 005 conservée).
4. **Given** les tests de la feature 005, **When** ils sont exécutés après déplacement, **Then** ils passent, adaptés seulement à la nouvelle place du panneau.
5. **Given** un garde-manger modifié (par la feature 007) depuis la dernière visite de « Recettes », **When** l'utilisatrice ouvre « Recettes », **Then** l'écran relit le garde-manger à l'ouverture et le panneau de génération en tient compte (pas de mise à jour en direct tant qu'elle reste sur l'écran).

---

### Edge Cases

- Que se passe-t-il si l'utilisatrice ouvre une adresse inconnue ? Un écran « page introuvable » en français s'affiche dans la coque, avec un lien de retour vers « Garde-manger » ; la navigation reste utilisable.
- Que se passe-t-il si l'API est injoignable à l'ouverture de l'application ? La coque, l'en-tête et la navigation s'affichent quand même ; seul l'écran concerné montre le message « service indisponible » avec la possibilité de réessayer. L'écran Profil (vide) et l'écran Recettes (panneau de génération, bouton désactivé avec la raison) restent atteignables.
- Que se passe-t-il au rechargement de la page sur une adresse profonde (par exemple directement sur Profil) ? La même destination se rouvre, sans retomber sur la page d'accueil ni sur une erreur du serveur web de développement.
- Que se passe-t-il sur un écran étroit ? L'en-tête et la navigation restent lisibles et utilisables sans défilement horizontal de la page, avec des cibles tactiles suffisantes.
- Que se passe-t-il si la navigation se fait au clavier ? Chaque destination est atteignable au clavier, avec un focus visible, et la destination courante est annoncée.
- Que se passe-t-il si l'adresse d'API configurée est absente ou invalide ? L'erreur se manifeste comme « service indisponible » à l'appel, sans casser la coque ; la valeur par défaut de développement local est fournie.
- Que se passe-t-il quand le chargement d'une destination à la demande échoue (réseau coupé) ? L'utilisatrice voit un message compréhensible avec la possibilité de réessayer, la coque reste intacte.

## Requirements *(mandatory)*

### Functional Requirements

**Coque et navigation**

- **FR-001**: L'application MUST afficher une coque commune comportant un en-tête (nom de l'application) et une navigation vers trois destinations : « Garde-manger », « Profil » et « Recettes ».
- **FR-002**: La navigation MUST permettre de passer d'une destination à l'autre sans rechargement complet de la page ; la destination courante MUST être signalée visuellement et pour les lecteurs d'écran.
- **FR-003**: Chaque destination MUST être chargée à la demande, au premier accès, et MUST NOT être chargée en avance par la route racine.
- **FR-004**: La racine de l'application MUST ouvrir « Garde-manger » ; l'écran de santé existant MUST rester atteignable à son adresse actuelle, sans nécessairement figurer dans la navigation principale.
- **FR-005**: La destination « Profil » MUST exister, être atteignable et afficher un contenu d'attente en français tant que la feature 009 ne la remplit pas ; la destination « Recettes » MUST exister, être atteignable et afficher le panneau de génération migré (FR-019). Elles MUST pouvoir être remplies ou complétées sans modifier la coque ni la navigation.
- **FR-006**: Une adresse inconnue MUST afficher un écran « page introuvable » en français dans la coque, avec un moyen de revenir à « Garde-manger ».
- **FR-007**: Le rechargement de la page sur n'importe quelle adresse de destination MUST rouvrir cette destination.
- **FR-008**: La coque et la navigation MUST rester utilisables sur écran étroit (sans défilement horizontal de la page) et entièrement au clavier, avec libellés et focus lisibles par un lecteur d'écran.
- **FR-009**: L'échec de chargement d'une destination à la demande MUST afficher un message compréhensible avec possibilité de réessayer, sans casser la coque.

**Configuration de l'adresse de l'API**

- **FR-010**: L'adresse de base de l'API MUST être définie à un seul endroit de configuration, distinct par environnement, avec pour valeur de développement local `http://localhost:8080`.
- **FR-011**: Tous les accès à l'API existants (garde-manger, santé) MUST utiliser cette configuration ; aucune adresse de serveur MUST rester écrite en dur dans le code des features ou des services.
- **FR-012**: Les features suivantes (007, 008, 009) MUST pouvoir ajouter leurs appels en s'appuyant sur cette configuration sans définir leur propre adresse.

**Chargement et erreurs partagés**

- **FR-013**: Le socle MUST fournir une gestion commune de l'état d'un appel à l'API (en cours, réussi, en erreur) réutilisable par toutes les features, avec un indicateur de chargement visible et annoncé aux lecteurs d'écran.
- **FR-014**: Le socle MUST traduire les erreurs de l'API en messages en français, compréhensibles et sans détail technique, cohérents avec le format d'erreur commun du contrat d'échange (code stable et message), en distinguant au minimum : erreur portant un code du contrat, serveur injoignable, délai dépassé, réponse inattendue ou code inconnu. Le front rédige le message affiché d'après le code d'erreur ; le champ `message` du contrat est informatif (l'écart avec la formulation de `contract/README.md` sera levé au plan).
- **FR-015**: Les messages d'erreur MUST permettre de réessayer l'action d'un clic et MUST disparaître au nouvel essai.
- **FR-016**: Une réponse non conforme au contrat (champ manquant, code inconnu) MUST afficher un message générique sans faire planter l'interface (cohérent avec la règle de compatibilité du contrat 1.0.0 / 1.1.0 posée par la spec 006).
- **FR-017**: Le garde-manger en lecture seule existant MUST adopter cette gestion partagée sans changement visible de comportement.
- **FR-018**: Cette gestion partagée MUST NOT contenir de logique métier d'une feature (pas de règle propre au garde-manger, à l'envie ou aux allergènes) : chaque feature fournit ses messages spécifiques, le socle fournit le mécanisme et les messages communs.

**Intégration de l'écran de génération (feature 005)**

- **FR-019**: Le panneau de génération de la feature 005 MUST être intégré à la destination « Recettes » sans modifier son comportement fonctionnel (chargement, double clic ignoré, liste, erreurs, relance, désactivation si garde-manger vide ou indisponible). L'état du garde-manger nécessaire à cette désactivation est celui lu par l'écran « Recettes » lui-même (FR-026).
- **FR-020**: Le panneau de génération MUST ne plus être affiché dans la destination « Garde-manger » une fois migré.
- **FR-021**: La destination « Recettes » MUST rester le point d'accueil prévu pour le champ d'envie de la feature 008 ; la destination « Profil » MUST rester le point d'accueil prévu pour l'écran allergènes de la feature 009.

**Non-régression et organisation**

- **FR-022**: Tous les tests front existants MUST rester verts ; aucun test ne MUST être supprimé ni affaibli, seuls des ajustements liés au déplacement dans la coque sont admis.
- **FR-023**: L'organisation du code front MUST respecter le découpage imposé par le projet : code transverse dans `core/`, éléments réutilisables sans logique métier dans `shared/`, code propre à une feature dans `features/<feature>/` ; les composants restent « dumb », la logique et les appels à l'API vivent dans des services ; aucune feature n'en importe une autre pour contourner le chargement à la demande.
- **FR-024**: Tous les textes visibles par l'utilisatrice MUST être en français.
- **FR-025**: Cette feature MUST NOT ajouter de fonctionnalité métier (ni modification du garde-manger, ni saisie d'envie, ni profil, ni allergène) et MUST NOT modifier le contrat d'échange (`contract/`) : elle ne consomme que le contrat 1.0.0 existant.
- **FR-026**: L'écran « Recettes » MUST lire lui-même le garde-manger (lecture de `GET /api/pantry`, via un service de sa propre feature) à chaque ouverture de l'écran, sans état partagé avec la feature garde-manger ni import d'une feature dans une autre ; le bouton de génération reste désactivé, avec la raison expliquée, si le garde-manger est vide ou indisponible (règle de la feature 005 conservée). Les modifications du garde-manger faites avec la spec 007 sont donc prises en compte à la prochaine ouverture de « Recettes », sans mise à jour en direct tant que l'utilisatrice reste sur l'écran. Cela respecte l'organisation `core/` / `shared/` / `features/<feature>/` (FR-023).

### Key Entities *(include if feature involves data)*

- **Destination**: écran principal atteignable depuis la navigation (Garde-manger, Profil, Recettes), avec un libellé et une adresse propres.
- **Coque d'application**: structure commune (en-tête, navigation, zone de contenu) dans laquelle s'affichent toutes les destinations.
- **Configuration d'environnement**: valeurs propres à un environnement, dont l'adresse de base de l'API.
- **État d'un appel**: en cours, réussi (avec résultat) ou en erreur (avec message lisible).
- **Message d'erreur affiché**: texte en français associé à une cause (code du contrat, service injoignable, délai dépassé, réponse inattendue).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: L'utilisatrice atteint chacune des trois destinations en un seul clic depuis n'importe quelle autre, sans rechargement complet de la page.
- **SC-002**: L'écran Profil est atteignable et affiche un contenu d'attente, et l'écran Recettes est atteignable et affiche le panneau de génération (bouton désactivé avec la raison si le garde-manger est indisponible), dans 100 % des essais, y compris quand l'API est arrêtée.
- **SC-003**: Changer l'adresse de l'API demande une modification à un seul endroit ; 0 adresse de serveur n'est écrite en dur dans le code des features.
- **SC-004**: 100 % des cas d'erreur simulés (code du contrat, serveur injoignable, délai dépassé, réponse inattendue) produisent un message en français, distinct selon la cause, sans détail technique, et l'utilisatrice peut réessayer d'un clic.
- **SC-005**: 100 % des tests front existants passent après la feature, sans suppression de test.
- **SC-006**: Le rechargement sur chacune des trois adresses de destination et sur l'écran de santé rouvre le bon écran dans 100 % des essais.
- **SC-007**: Une adresse inconnue affiche l'écran « page introuvable » avec retour au garde-manger dans 100 % des essais.
- **SC-008**: Aux largeurs d'écran de téléphone courantes (320 px et plus), aucune destination ne provoque de défilement horizontal de la page.
- **SC-009**: Le parcours « ouvrir l'application, visiter les trois destinations, générer des recettes depuis Recettes » est démontrable de bout en bout en local en moins de 2 minutes.
- **SC-010**: Chaque comportement du socle (navigation, destinations vides, page introuvable, chargement, chaque type d'erreur, configuration d'adresse) est couvert par au moins un test automatisé.

## Assumptions

- **Ordre de livraison** : cette feature est livrée avant 006 à 009 (ordre d'exécution 010, 006, puis 007 / 008 / 009) ; la numérotation ne reflète pas cet ordre. 007, 008 et 009 la déclarent comme prérequis.
- **Dépendance à la feature 005** : la branche `005-recipe-screen` n'est pas encore fusionnée dans `main` ; elle MUST être fusionnée avant le début de l'implémentation de cette feature (l'intégration du panneau de génération, FR-019 à FR-021, en dépend). Elle livre le panneau de génération intégré à l'écran garde-manger.
- **Sort de l'écran de génération (décision actée, voir Clarifications)** : le panneau migre vers la destination « Recettes », car la spec 008 y ajoute son champ d'envie « sur l'écran de génération des recettes » et que « Recettes » est prévue pour cela. L'autre option (le panneau reste sous le garde-manger et « Recettes » reste vide) est écartée.
- Le contrat d'échange n'est pas modifié ; le socle ne consomme que le contrat 1.0.0 (garde-manger, santé, génération). Le contrat 1.1.0 est l'objet de la spec 006.
- Le socle n'affiche pas d'avis de génération (contrat 1.0.0, sans avis) : l'affichage des avis dans l'écran « Recettes » est livré par la spec 009.
- L'écran « Recettes » lit lui-même le garde-manger à chaque ouverture (FR-026) : un garde-manger modifié avec la spec 007 y est pris en compte à la prochaine ouverture, pas en direct.
- L'écran de santé existant reste atteignable à son adresse actuelle ; il n'a pas à figurer dans la navigation principale (outil de diagnostic, pas une destination utilisateur).
- Les messages d'erreur communs sont rédigés au plan, en cohérence avec les messages types du contrat ; les messages propres à une feature (doublon, allergène, envie trop longue…) sont fournis par la feature concernée. Le front rédige les messages d'après le code d'erreur ; le champ `message` du contrat est informatif, et l'écart avec la formulation de `contract/README.md` sera levé au plan.
- Les environnements visés sont le développement local et les tests ; aucun déploiement n'est prévu (exécution en local uniquement, décision du projet).
- L'écran Profil vide n'affiche qu'un message d'attente : son contenu réel relève de la feature 009. L'écran Recettes affiche le panneau de génération migré ; son champ d'envie relève de la feature 008.
- Aucune persistance, aucune authentification : utilisatrice unique, sans compte.
- Aucun outil de lint n'est configuré à ce stade ; la non-régression repose sur la suite de tests existante.
- Dérogation à la tranche verticale : cette spec est une couche préparatoire (socle front) qui ne livre aucune fonctionnalité métier, donc sans valeur utilisateur directe ; elle déroge au principe I de la constitution (pas de fonctionnalité répartie en couches horizontales livrées séparément). La constitution (Governance) demande que toute dérogation soit justifiée par écrit : c'est l'objet de cette phrase. Le jalon 48h reste vertical dans son ensemble : l'application complète et démontrable est obtenue par l'ensemble des specs 010, 006, 007, 008 et 009.
