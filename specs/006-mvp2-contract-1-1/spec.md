# Feature Specification: Gel du contrat back/front en version 1.1.0 (jalon 48h)

**Feature Branch**: `spec-mvp2-48h`

**Created**: 2026-11-25

**Status**: Draft

**Input**: User description: "Gel du contrat back/front en version 1.1.0 (MINOR) pour le jalon 48h. Le contrat 1.0.0 est gelé ; toute modification passe d'abord par une entrée de contract/CHANGELOG.md avant le code. Il doit couvrir, comme ajouts compatibles : le CRUD du garde-manger, un champ facultatif d'envie du moment en texte libre dans la génération, un moyen de déclarer des allergènes, la suggestion d'autocomplétion d'ingrédients, et les nouveaux exemples valides/invalides déclarés au manifeste et validés par les tests de conformité existants."

## Clarifications

### Session 2026-11-25

- Q : comment les allergènes sont-ils déclarés au 48h ? → R : profil unique mémorisé côté serveur (GET/PUT /api/profile, champ allergens seul au 48h, champs facultatifs ajoutés au 72h)
- Q : comment un ingrédient est-il identifié pour la modification et la suppression ? → R : par un identifiant technique renvoyé par le serveur (champ facultatif `id` ajouté à l'ingrédient, compatible 1.0.0) ; la modification et la suppression passent par l'identifiant dans l'adresse
- Q : que contient une suggestion d'autocomplétion ? → R : le nom seul
- Q : comment l'interface est-elle prévenue d'un ingrédient du garde-manger ignoré (allergène) ou d'un allergène non couvert ? → R : la réponse de succès de la génération peut porter des avis facultatifs lisibles à afficher ; leur nom et leur format sont fixés au plan, comme les autres limites
- Q : à partir de quand le code est-il bloqué par le gel ? → R : aucune modification de code qui dépend d'un changement de contrat n'est livrée avant le gel 1.1.0 ; le socle front (010, contrat 1.0.0 seul) n'est pas concerné
- Q : une envie vide est-elle refusée ? → R : non, une envie absente, vide ou d'espaces est acceptée comme « pas d'envie » ; seule une envie trop longue est refusée (400)
- Q : un élément d'allergène vide est-il refusé ? → R : non, le serveur ignore les éléments vides ou blancs et fusionne les doublons ; il refuse (400) une liste mal formée, trop longue, ou un élément trop long
- Q : quand deux ingrédients sont-ils des doublons (409) ? → R : s'ils ne diffèrent que par la casse, les accents, les espaces de bord ou la ligature « œ »
- Q : qui affiche l'avis de génération ? → R : le champ est défini ici (FR-022), l'affichage dans l'écran « Recettes » est porté par la spec 009
- Q : l'erreur 422 « génération impossible » distingue-t-elle la cause (envie irréalisable, allergène, garde-manger vide) ? → R : non, aucun nouveau code et aucun changement de contrat ; le champ `message` du contrat est informatif et l'interface rédige le message affiché d'après le code d'erreur, en formulation neutre
- Q : le 400 « demande invalide » existe-t-il déjà en 1.0.0 ? → R : non, il est nouveau en 1.1.0 (ajout compatible) ; les messages propres à chaque champ du garde-manger (spec 007) viennent d'une validation par champ côté interface avant envoi, le serveur restant source de vérité avec un 400 générique {code, message}
- Q : quelle est l'unité de longueur de l'envie et des autres limites de texte du contrat ? → R : le point de code Unicode, unité du schéma d'échange ; un émoji composite peut compter plus d'un caractère (assumé et documenté)
- Q : le garde-manger est-il conservé entre deux redémarrages du serveur ? → R : non, la table des ingrédients est vidée puis rechargée avec le jeu de départ à chaque démarrage (spec 007, FR-018), sans effet sur les échanges du contrat ; le profil d'allergènes, ressource séparée, reste mémorisé

## User Scenarios & Testing *(mandatory)*

Ici, les « utilisateurs » sont les trois développeurs (équipes interface et serveur) qui s'appuient sur le contrat pour travailler en parallèle sur le jalon 48h. Le contrat 1.1.0 est l'accord qui permet ensuite à l'utilisatrice finale de modifier son garde-manger, d'exprimer une envie et de déclarer une allergie.

### User Story 1 - Entrée de CHANGELOG et version 1.1.0 gelée avant tout code (Priority: P1)

Avant que l'interface ou le serveur ne livre une modification de code qui dépend d'un changement de contrat du jalon 48h, une entrée `1.1.0` est ajoutée à l'historique du contrat (motif, nature « compatible », impacts interface et serveur). Le contrat est ensuite publié en version 1.1.0 et gelé, après relecture des trois développeurs.

**Why this priority**: c'est la règle de gel du projet (le CHANGELOG précède le code) et la condition pour que les deux équipes avancent en parallèle sans se contredire.

**Independent Test**: vérifier que `contract/CHANGELOG.md` contient une entrée `1.1.0` conforme au modèle d'entrée, que la version courante annoncée est 1.1.0, et que l'entrée a été écrite avant toute modification de code qui dépend d'un changement de contrat. Le socle front (spec 010, livré avant ce gel) n'utilise que le contrat 1.0.0 (010 FR-025) et n'est donc pas concerné par cette règle ; l'ordre d'exécution reste 010, puis 006, puis 007, 008 et 009.

**Acceptance Scenarios**:

1. **Given** le contrat gelé en 1.0.0, **When** les évolutions du jalon 48h sont décidées, **Then** une entrée `1.1.0` est écrite dans l'historique avant toute modification de code dépendant d'un changement de contrat, avec la nature « compatible » et les adaptations attendues côté interface et côté serveur.
2. **Given** le contrat 1.1.0 relu et approuvé par les trois développeurs, **When** il est gelé, **Then** la version courante annoncée partout (spécification d'échange, README du contrat, historique) est 1.1.0 et l'entrée porte la mention de gel et sa date.
3. **Given** un client écrit pour la 1.0.0, **When** il dialogue avec un serveur 1.1.0, **Then** ses échanges existants (lire le garde-manger, générer avec un corps vide) continuent de fonctionner sans modification.

---

### User Story 2 - Contrat du CRUD du garde-manger (Priority: P1)

Le contrat décrit comment ajouter, modifier et supprimer un ingrédient du garde-manger : forme de la demande, forme de la réponse, et les erreurs (demande invalide, ingrédient introuvable, ingrédient déjà présent), chacune avec un code stable et un message compréhensible, au même format d'erreur que le reste du contrat.

**Why this priority**: c'est le cœur de l'état de l'appli au jalon 48h (« le garde-manger est modifiable ») ; sans contrat figé, l'interface et le serveur ne peuvent pas être développés en parallèle.

**Independent Test**: valider, avec les exemples du contrat, qu'une demande de création, de modification et de suppression valides sont acceptées, que les demandes invalides sont refusées pour la règle indiquée, et que chaque erreur est un message d'erreur conforme.

**Acceptance Scenarios**:

1. **Given** un ingrédient valide (nom, quantité, unité), **When** l'interface demande sa création, **Then** le contrat définit une réponse de succès contenant l'ingrédient tel qu'enregistré.
2. **Given** un ingrédient existant, **When** l'interface demande sa modification avec des valeurs valides, **Then** le contrat définit une réponse de succès contenant l'ingrédient mis à jour.
3. **Given** un ingrédient existant, **When** l'interface demande sa suppression, **Then** le contrat définit une réponse de succès sans contenu et le garde-manger ne contient plus l'ingrédient.
4. **Given** une demande de création ou de modification invalide (nom vide, quantité nulle ou négative, unité inconnue), **When** elle est envoyée, **Then** le contrat définit une erreur « demande invalide » (400).
5. **Given** un ingrédient inexistant, **When** l'interface demande sa modification ou sa suppression, **Then** le contrat définit une erreur « introuvable » (404).
6. **Given** un ingrédient déjà présent, **When** l'interface demande la création d'un doublon, **Then** le contrat définit une erreur « déjà présent » (409).

---

### User Story 3 - Profil mémorisé et déclaration d'allergènes (Priority: P1)

Le contrat décrit une ressource « profil » unique (un seul utilisateur avant l'arrivée des comptes), que l'interface lit et remplace en bloc. Au jalon 48h, le profil ne contient qu'un champ : la liste des allergènes, en textes libres normalisés par le serveur (casse, accents, pluriel). Le profil est mémorisé côté serveur : l'utilisatrice déclare ses allergènes une fois, sans les ressaisir à chaque génération. Au jalon 72h, des champs facultatifs (régimes, goûts, couverts, temps de cuisine, équipement) s'ajouteront à cette même ressource par ajouts compatibles, sans renommer l'existant.

**Why this priority**: c'est le critère de sortie du jalon 48h (« une allergie déclarée n'apparaît jamais dans les recettes proposées ») ; les allergènes mémorisés sont plus pratiques que ressaisis à chaque demande, et la ressource porte déjà le nom du futur profil du jalon 72h.

**Independent Test**: valider qu'un profil valide (avec allergènes) et un profil vide (liste vide) sont acceptés, et qu'un profil invalide (liste mal formée, trop d'éléments, élément trop long) est refusé pour la règle indiquée ; valider la forme de la réponse de lecture.

**Acceptance Scenarios**:

1. **Given** un profil jamais renseigné, **When** l'interface le lit, **Then** le contrat définit une réponse de succès contenant une liste d'allergènes vide.
2. **Given** une liste d'allergènes valide, **When** l'interface remplace le profil, **Then** le contrat définit une réponse de succès contenant le profil tel que mémorisé.
3. **Given** un profil déjà mémorisé, **When** l'interface le remplace par une nouvelle liste, **Then** toute l'ancienne liste est remplacée (pas de fusion).
4. **Given** une liste vide, **When** l'interface remplace le profil, **Then** le contrat l'accepte et la lit comme « aucun allergène déclaré ».
5. **Given** une liste mal formée, une liste trop longue, ou un élément trop long, **When** elle est envoyée, **Then** le contrat la définit comme invalide (400).
6. **Given** une liste contenant des éléments vides ou blancs, ou des doublons, **When** elle est envoyée, **Then** le serveur ignore les éléments vides ou blancs et fusionne les doublons, sans erreur.

---

### User Story 4 - Envie du moment dans la génération et garantie sur les allergènes (Priority: P1)

Le corps de la demande de génération ne porte plus que l'envie du moment, en champ facultatif de texte libre (par exemple « je veux un gâteau »). Un corps vide (`{}`) reste valide et se comporte comme en 1.0.0. Les allergènes ne font plus partie de la demande : le serveur lit lui-même le profil mémorisé pour écarter les recettes contenant un allergène et pour transmettre les allergènes au modèle de langage. Le contrat définit aussi ce que voit l'interface quand des recettes sont écartées, jusqu'au cas où plus aucune recette n'est exploitable.

**Why this priority**: c'est le complément du critère de sortie du jalon 48h : l'envie doit être exprimable, et la garantie de non-présence d'un allergène du profil doit être écrite dans le contrat.

**Independent Test**: valider qu'un corps vide et un corps avec envie seule sont acceptés, qu'une envie invalide est refusée pour la règle indiquée, et que la garantie sur les allergènes est énoncée dans le contrat.

**Acceptance Scenarios**:

1. **Given** un client 1.0.0 qui envoie un corps vide, **When** il demande des recettes, **Then** le contrat l'accepte comme avant.
2. **Given** une envie du moment renseignée, **When** l'interface demande des recettes, **Then** le contrat l'accepte comme champ facultatif de texte libre, avec ses limites de longueur documentées.
3. **Given** des allergènes mémorisés dans le profil, **When** l'interface demande des recettes (avec ou sans envie), **Then** le contrat garantit qu'aucune recette contenant un allergène du profil n'est renvoyée en succès.
4. **Given** que toutes les recettes produites contiennent un allergène du profil, **When** le serveur répond, **Then** le contrat prévoit l'erreur existante « génération impossible » (422), jamais un succès avec des recettes en contenant.
5. **Given** une envie trop longue, **When** elle est envoyée, **Then** le contrat la définit comme invalide (400).
6. **Given** une envie absente, vide ou faite uniquement d'espaces, **When** elle est envoyée, **Then** le contrat l'accepte et la traite comme « pas d'envie ».
7. **Given** un ingrédient du garde-manger ignoré pour cause d'allergène, ou un allergène non couvert par la table de correspondances, **When** le serveur répond avec succès, **Then** le contrat prévoit que la réponse peut porter un avis lisible à afficher, et qu'une réponse sans avis reste valide.

---

### User Story 5 - Autocomplétion des ingrédients (Priority: P2)

Le contrat décrit la demande de suggestions d'ingrédients à partir des premières lettres tapées par l'utilisatrice, et la forme de la réponse (liste de suggestions, éventuellement vide).

**Why this priority**: elle améliore la saisie du garde-manger (cahier des charges, jalon 48h) mais le CRUD fonctionne sans elle.

**Independent Test**: valider qu'une réponse de suggestions avec plusieurs éléments et une réponse vide sont conformes, et qu'une demande sans saisie ou trop longue est refusée.

**Acceptance Scenarios**:

1. **Given** une saisie partielle, **When** l'interface demande des suggestions, **Then** le contrat définit une réponse contenant une liste de suggestions correspondant à la saisie.
2. **Given** une saisie sans correspondance, **When** l'interface demande des suggestions, **Then** la réponse est un succès avec une liste vide, pas une erreur.
3. **Given** une saisie absente ou vide, **When** la demande est envoyée, **Then** le contrat la définit comme invalide (400).

---

### User Story 6 - Exemples et conformité du contrat 1.1.0 (Priority: P1)

Chaque nouvelle règle du contrat dispose d'exemples valides et invalides déclarés dans le manifeste des exemples. Les tests de conformité existants, côté serveur et côté interface, les valident automatiquement contre la spécification d'échange, sans copie des exemples.

**Why this priority**: sans exemples vérifiés des deux côtés, le gel n'a pas de garantie (constitution, principe IV : chaque règle est couverte par un test).

**Independent Test**: lancer les deux tests de conformité existants et vérifier qu'ils passent avec les exemples ajoutés, puis qu'ils échouent si un exemple valide est cassé ou si un exemple invalide devient accepté.

**Acceptance Scenarios**:

1. **Given** les exemples 1.1.0 déclarés au manifeste, **When** le test de conformité du serveur est lancé, **Then** chaque exemple valide est accepté et chaque exemple invalide est refusé pour la règle indiquée.
2. **Given** les mêmes exemples, **When** le test de conformité de l'interface est lancé, **Then** le résultat est identique à celui du serveur.
3. **Given** les 15 exemples existants de la 1.0.0 (7 valides, 8 invalides), **When** les tests de conformité sont relancés, **Then** ils passent toujours sans modification (compatibilité ascendante prouvée).

---

### Edge Cases

- Un client 1.0.0 envoie `{}` : accepté, comportement inchangé.
- Un client envoie un champ inconnu dans une demande de génération, de garde-manger ou de profil : le contrat précise le comportement (par défaut, ignoré comme pour les réponses, à confirmer au plan).
- Envie du moment absente, vide ou faite uniquement d'espaces : acceptée et traitée comme « pas d'envie ». Seule une envie trop longue (au-delà d'une limite documentée) est refusée (400).
- Liste d'allergènes vide dans le profil : équivaut à ne rien déclarer.
- Profil jamais renseigné : lu comme une liste d'allergènes vide.
- Remplacement du profil : la nouvelle liste remplace entièrement l'ancienne ; pour retirer un allergène, l'interface renvoie la liste complète sans lui.
- Liste d'allergènes mal formée, avec trop d'éléments, ou contenant un élément trop long : refusée (400), sans modification du profil mémorisé. Les éléments vides ou blancs sont ignorés et les doublons fusionnés par le serveur, sans erreur.
- Allergènes en double ou en différentes casses dans la liste : les doublons sont fusionnés ; la normalisation (casse, accents, pluriel) relève du serveur ; le contrat n'impose pas l'algorithme.
- Un allergène du profil apparaît dans le nom d'un ingrédient avec une casse ou des accents différents : le contrat n'impose pas l'algorithme de détection, mais affirme la garantie de résultat (aucune recette en succès ne contient l'allergène).
- Les champs facultatifs du profil ajoutés au jalon 72h sont des ajouts compatibles (MINOR) : un client 1.1.0 qui ne les connaît pas continue de fonctionner.
- Modification d'un ingrédient dont le nouveau nom entre en conflit avec un autre ingrédient existant : erreur « déjà présent » (409).
- Suppression d'un ingrédient déjà supprimé : erreur « introuvable » (404).
- Suppression du dernier ingrédient : succès, le garde-manger devient vide ; demander des recettes produit alors « génération impossible » (comportement 1.0.0 conservé). Ce vide ne dure que tant que le serveur n'est pas redémarré : le jeu de départ est rechargé à chaque démarrage (spec 007, FR-018).
- Autocomplétion sur un nom absent de la liste connue : ce n'est pas une erreur, et saisir un ingrédient hors suggestions reste permis.
- Nouveau code d'erreur ajouté à la liste fermée des codes : un client 1.0.0 qui rencontre un code inconnu doit le traiter comme une erreur générique (compatibilité des clients, à documenter).

## Requirements *(mandatory)*

### Functional Requirements

**Processus de gel et compatibilité**

- **FR-001**: Une entrée `1.1.0` MUST être ajoutée à `contract/CHANGELOG.md`, suivant le modèle d'entrée existant (motif, nature « compatible », impacts interface et serveur), avant toute modification de code qui dépend d'un changement de contrat du jalon 48h (le socle front de la spec 010, qui n'utilise que le contrat 1.0.0, n'est pas concerné).
- **FR-002**: La version courante MUST passer à 1.1.0 dans la spécification d'échange et dans la documentation du contrat, et l'entrée MUST être marquée gelée (date, relecture des trois développeurs) une fois approuvée.
- **FR-003**: Tous les changements MUST être des ajouts compatibles : aucun champ obligatoire ajouté à une demande existante, aucun champ, valeur, statut ni règle existants modifié ou durci. Un corps vide de génération et un garde-manger lu comme en 1.0.0 MUST rester valides.
- **FR-004**: Le contrat MUST préciser le comportement d'un client 1.0.0 face aux nouveautés (champ de réponse inconnu ignoré, code d'erreur inconnu traité comme erreur générique).

**Garde-manger (CRUD)**

- **FR-005**: Le contrat MUST définir la création d'un ingrédient (nom, quantité, unité, mêmes règles que l'ingrédient 1.0.0) avec une réponse de succès renvoyant l'ingrédient enregistré.
- **FR-006**: Le contrat MUST définir la modification d'un ingrédient existant avec une réponse de succès renvoyant l'ingrédient mis à jour.
- **FR-007**: Le contrat MUST définir la suppression d'un ingrédient existant avec une réponse de succès sans contenu.
- **FR-008**: Le contrat MUST définir les erreurs du CRUD au format d'erreur commun : demande invalide (400), ingrédient introuvable (404), ingrédient déjà présent (409), chacune avec un code stable et un message compréhensible sans détail technique.
- **FR-009**: Les ingrédients MUST être identifiés pour la modification et la suppression par un identifiant technique renvoyé par le serveur : le contrat MUST ajouter à l'ingrédient un champ facultatif `id` (ajout compatible avec la 1.0.0), et la modification et la suppression MUST désigner l'ingrédient par cet identifiant dans l'adresse. La lecture du garde-manger MUST rester compatible avec 1.0.0 (un client 1.0.0 ignore `id`).
- **FR-010**: Le contrat MUST fixer la règle d'unicité d'un ingrédient dans le garde-manger (deux noms sont des doublons s'ils ne diffèrent que par la casse, les accents, les espaces de bord ou la ligature « œ » : « œufs » = « Oeufs » = « oeufs »), qui déclenche l'erreur 409.

**Envie du moment et profil d'allergènes**

- **FR-011**: Le corps de la génération MUST accepter un champ facultatif d'envie du moment, en texte libre, avec des limites de longueur documentées, exprimées en points de code Unicode (unité du schéma d'échange ; un émoji composite peut compter plus d'un caractère) ; son absence ou une envie sans contenu utile MUST équivaloir à aucune envie (comportement 1.0.0). Ce corps ne porte plus que l'envie : il ne contient aucun champ d'allergènes, et `{}` reste valide.
- **FR-012**: Le contrat MUST définir une ressource « profil » unique, mémorisée côté serveur (un seul utilisateur avant les comptes), lue et remplacée en bloc via `GET /api/profile` et `PUT /api/profile`. Au jalon 48h, le profil ne contient qu'un champ, `allergens` : une liste de textes libres normalisés par le serveur (casse, accents, pluriel). Le remplacement MUST remplacer toute la liste (pas de fusion) et une liste vide MUST signifier « aucun allergène déclaré ». Le remplacement MUST être refusé (400, erreur « demande invalide », nouvelle en 1.1.0) pour une liste mal formée, une liste dépassant un nombre d'éléments documenté, ou un élément dépassant une longueur documentée ; les éléments vides ou blancs MUST être ignorés et les doublons fusionnés par le serveur, sans erreur. Les champs facultatifs du jalon 72h (régimes, goûts, couverts, temps de cuisine, équipement) MUST pouvoir s'y ajouter par ajouts compatibles (MINOR), sans renommer l'existant.
- **FR-013**: Le contrat MUST garantir qu'une recette contenant un allergène du profil n'est jamais renvoyée dans une réponse de succès, et MUST réutiliser l'erreur existante « génération impossible » (422) quand plus aucune recette n'est exploitable, sans nouveau code ni nouveau statut.
- **FR-014**: Le contrat MUST préciser que le serveur lit lui-même le profil mémorisé lors d'une génération, pour (a) rejeter les recettes contenant un allergène et (b) transmettre les allergènes au modèle de langage, et que l'envie du moment et le profil sont indépendants : la génération fonctionne avec ou sans envie, avec ou sans allergènes mémorisés.

**Autocomplétion**

- **FR-015**: Le contrat MUST définir la demande de suggestions d'ingrédients à partir d'une saisie partielle non vide, avec une réponse de succès contenant une liste de suggestions éventuellement vide, et une limite documentée du nombre de suggestions.
- **FR-016**: Une saisie absente ou vide MUST être définie comme demande invalide (400), et saisir un ingrédient absent des suggestions MUST rester possible.
- **FR-017**: Une suggestion MUST avoir pour contenu le nom seul de l'ingrédient suggéré (minimal et suffisant pour compléter la saisie).

**Exemples et conformité**

- **FR-018**: Chaque nouvelle règle MUST disposer d'au moins un exemple valide ou invalide, déclaré dans `contract/examples/manifest.json` avec le schéma visé et, pour les invalides, la règle violée.
- **FR-019**: Les exemples MUST couvrir au minimum : création, modification, suppression valides ; demande invalide (nom vide, quantité nulle ou négative, unité inconnue) ; chaque erreur du CRUD ; génération avec corps vide et avec envie seule ; envie trop longue ; envie à la limite contenant un émoji (valide : longueur comptée en points de code Unicode) ; réponse de génération avec et sans avis ; profil valide (avec allergènes), profil vide (liste vide) et profil invalide (liste mal formée, trop d'éléments, élément trop long) ; lecture du profil ; suggestions non vides et vides ; saisie d'autocomplétion invalide.
- **FR-020**: Les tests de conformité existants (serveur : `ContractExamplesTest` ; interface : `contract-examples.spec.ts`) MUST valider tous les exemples (anciens et nouveaux) contre la spécification d'échange, sans copie des exemples, avec le même résultat des deux côtés. La longueur des textes y est mesurée comme dans le schéma d'échange, en points de code Unicode, des deux côtés.
- **FR-021**: La documentation du contrat (`contract/README.md`) MUST être mise à jour : nouveaux échanges, nouveaux champs, nouvelles erreurs, cas limites, périmètre 48h (le profil se limite à la liste d'allergènes ; ses champs facultatifs du 72h, les comptes et les substitutions restent hors contrat).

**Avis dans la réponse de génération**

- **FR-022**: La réponse de succès de la génération MUST pouvoir porter des avis facultatifs, lisibles et affichables par l'interface (par exemple : un ingrédient du garde-manger ignoré parce qu'il correspond à un allergène déclaré, ou un allergène absent de la table de correspondances dont les synonymes ne sont pas couverts). L'absence d'avis MUST rester une réponse valide et identique à la 1.0.0 pour un client qui les ignore. Le nom et le format du champ ne sont pas fixés ici : ils le sont au plan, comme les autres limites. L'affichage de ces avis dans l'écran « Recettes » est porté par la spec 009.

### Key Entities *(include if feature involves data)*

- **Ingrédient du garde-manger**: nom, quantité (> 0), unité (énumération 1.0.0), et un identifiant technique facultatif `id` renvoyé par le serveur (FR-009). Même forme que l'ingrédient 1.0.0 pour rester compatible.
- **Demande de génération (étendue)**: corps facultatif avec, au plus, une envie du moment ; le corps vide reste valide.
- **Envie du moment**: texte libre court, optionnel.
- **Profil**: ressource unique mémorisée côté serveur, lue et remplacée en bloc. Au 48h, un seul champ : la liste des allergènes à exclure (textes libres normalisés par le serveur ; éléments vides ignorés, doublons fusionnés ; liste vide = aucun allergène). Des champs facultatifs s'y ajoutent au 72h (FR-012).
- **Suggestion d'ingrédient**: proposition de complétion pour une saisie partielle ; son contenu est le nom seul (FR-017).
- **Avis de génération**: message lisible facultatif porté par la réponse de succès de la génération, à afficher tel quel (FR-022) ; nom et format fixés au plan.
- **Erreur de l'API**: format commun code + message, étendu par les codes du CRUD.
- **Entrée de CHANGELOG 1.1.0**: motif, nature compatible, impacts interface et serveur, statut de gel.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: L'entrée `1.1.0` de l'historique existe, suit le modèle, est antérieure aux modifications de code du jalon, et la version 1.1.0 est lue de façon identique dans tous les documents du contrat.
- **SC-002**: 100 % des exemples de la 1.0.0 (15 exemples : 7 valides, 8 invalides) restent acceptés ou refusés comme avant, sans modification.
- **SC-003**: Chacun des quatre blocs (CRUD, envie, profil d'allergènes, autocomplétion) a au moins un exemple valide et un exemple invalide déclarés au manifeste (pour le profil : valide avec allergènes, vide, et invalide), chaque erreur du CRUD a un exemple, et 100 % des exemples sont validés par les deux tests de conformité avec un résultat identique.
- **SC-004**: Une développeuse ou un développeur de l'équipe interface et un de l'équipe serveur peuvent, chacun à partir du seul contrat, implémenter les échanges du jalon 48h sans question de précision sur les formes d'échange ni sur les codes d'erreur.
- **SC-005**: Le critère de sortie du jalon 48h (une allergie déclarée n'apparaît jamais dans les recettes proposées) est exprimable et vérifiable à partir du contrat seul : le profil mémorisé permet de déclarer et modifier des allergènes, et la garantie de non-présence dans les recettes en succès est écrite.
- **SC-006**: Un client conforme à la 1.0.0 continue de fonctionner sans modification face à un serveur 1.1.0 dans 100 % des échanges 1.0.0.
- **SC-007**: Aucune modification de code qui dépend d'un changement de contrat du jalon 48h n'est livrée avant le gel du contrat 1.1.0 (le socle front de la spec 010, limité au contrat 1.0.0, n'est pas concerné).

## Assumptions

- Les features 001 à 005 sont des prérequis ; le contrat 1.0.0 gelé reste la base. Cette spec ne modifie pas encore le contrat : elle définit ce que la feature livrera (spécification d'échange, README, historique, exemples, manifeste).
- Les changements sont tous de nature MINOR (ajouts compatibles) ; si un choix imposait un changement non compatible, cela passerait en MAJOR et ferait l'objet d'une nouvelle décision.
- Au jalon 48h, le contrat décrit la ressource profil avec son seul champ d'allergènes ; les champs facultatifs du profil complet (régimes, goûts, équipement, couverts, temps de cuisine) restent hors contrat jusqu'au jalon 72h, où ils s'ajouteront en MINOR. L'écran de saisie, la persistance et la logique serveur sont couverts par d'autres features, pas par celle-ci.
- Un seul utilisateur avant les comptes : le profil est une ressource singleton, sans identifiant dans l'adresse.
- La détection d'un allergène dans une recette est une règle du serveur (principe III de la constitution) ; le contrat n'en décrit que le résultat observable.
- Les nouveaux codes d'erreur suivent le format et le style des trois codes existants (code stable en majuscules, message compréhensible) ; leurs noms exacts sont fixés dans l'entrée de CHANGELOG et la spécification d'échange.
- Les limites chiffrées (longueur de l'envie, nombre d'allergènes, nombre de suggestions, longueur maximale du nom d'un ingrédient et longueur maximale d'un élément d'allergène) sont des valeurs raisonnables fixées au plan et écrites dans le contrat, mesurées en points de code Unicode. Les deux dernières s'appliquent aux schémas d'entrée du CRUD et du profil (nouveaux en 1.1.0) et sont à confirmer au plan au regard de FR-003 : aucun durcissement des règles de la 1.0.0.
- La liste d'ingrédients connus pour l'autocomplétion (liste curée en français, voir spec 007) est une donnée serveur, hors contrat.
- Les ingrédients du jeu de départ reçoivent leur identifiant du serveur comme les autres : le champ `id` est facultatif dans le schéma pour rester compatible avec la 1.0.0, mais le serveur le renvoie.
- Les exemples suivent la convention du contrat : noms de champs en anglais (camelCase), corps en JSON UTF-8.
- Le 400 « demande invalide » est une erreur nouvelle de la 1.1.0 (ajout compatible, FR-003 et FR-004). Les messages propres à chaque champ de la spec 007 (nom, quantité, unité) viennent d'une validation par champ côté interface avant envoi ; le serveur reste source de vérité et refuse malgré tout une demande invalide par un 400 générique au format {code, message}, sans détail par champ.
- Le message affiché pour l'erreur 422 « génération impossible » est rédigé par l'interface d'après le code d'erreur, en formulation neutre ; le champ `message` du contrat est informatif (aucun changement de contrat ; l'écart éventuel avec la formulation de `contract/README.md` est levé au plan).
- Dérogation à la tranche verticale : cette spec est une couche préparatoire (contrat, exemples, documentation) sans valeur utilisateur directe, ce qui déroge au principe I de la constitution (pas de fonctionnalité répartie en couches horizontales livrées séparément). La constitution (Governance) demande que toute dérogation soit justifiée par écrit : c'est l'objet de cette phrase. Le jalon 48h reste vertical dans son ensemble : l'application complète et démontrable est obtenue par l'ensemble des specs 010, 006, 007, 008 et 009.
