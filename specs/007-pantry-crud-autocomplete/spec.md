# Feature Specification: Garde-manger modifiable avec autocomplétion

**Feature Branch**: `007-pantry-crud-autocomplete`

**Created**: 2026-11-25

**Status**: Draft

**Input**: User description: "Garde-manger modifiable : ajout, modification et suppression d'ingrédients, avec autocomplétion (jalon 48h). L'utilisatrice peut ajouter un ingrédient (nom, quantité, unité) avec des suggestions d'autocomplétion pendant la saisie, modifier un ingrédient existant et le supprimer."

## Clarifications

### Session 2026-11-25

- Q : un ingrédient du jeu de départ supprimé doit-il rester supprimé après redémarrage ? → R : [décision remplacée par la ligne « revirement » ci-dessous] oui ; le jeu de départ n'était chargé que si la table est vide (les exigences de lecture seule de la 003, FR-008/FR-009, et le test existant des 405 sont donc contredits ; le test du seed, chargement idempotent, devra être adapté)
- Q : quelle est la source de la liste d'autocomplétion ? → R : liste curée maison en français (environ 150 à 500 noms) ; `ingrds_500.txt` sert seulement d'inspiration, sans copie du fichier (cohérent avec specs/003-starter-pantry/research.md:16)
- Q : la saisie libre est-elle autorisée ? → R : oui ; un nom absent des suggestions reste valide s'il respecte les règles de validation (non vide, pas de doublon)
- Q : quelle est la clé qui identifie un ingrédient pour le modifier ou le supprimer ? → R : un identifiant technique renvoyé par le serveur (champ facultatif `id`, spec 006), utilisé dans l'adresse
- Q : quand deux noms d'ingrédient sont-ils des doublons (409) ? → R : s'ils ne diffèrent que par la casse, les accents, les espaces de bord ou la ligature « œ » (« œufs » = « Oeufs » = « oeufs »)
- Q : le jeu de départ est-il rechargé à chaque démarrage du serveur ? → R : oui, REVIREMENT de la décision précédente de cette session (« le jeu de départ n'est chargé que si la table est vide ») : à chaque démarrage du back, la table des ingrédients est vidée puis rechargée avec le jeu de départ, pour un état de départ toujours identique et prévisible ; les ajouts, modifications et suppressions de l'utilisatrice sont perdus au redémarrage du back (assumé) ; le profil d'allergènes (ressource séparée, spec 009) reste mémorisé
- Q : d'où viennent les messages propres à chaque champ (nom, quantité, unité) ? → R : d'une validation par champ côté interface avant envoi ; le serveur reste source de vérité et refuse quand même une demande invalide par un 400 générique {code, message}

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Ajouter un ingrédient à son garde-manger (Priority: P1)

L'utilisateur veut déclarer ce qu'il a réellement chez lui. Depuis la page du garde-manger, il saisit le nom d'un ingrédient, une quantité et une unité, valide, et voit l'ingrédient apparaître dans la liste.

**Why this priority**: c'est le cœur du jalon 48h (« le garde-manger est modifiable ») ; sans ajout, l'utilisateur reste prisonnier du jeu de départ et les recettes ne reflètent pas ses placards.

**Independent Test**: ouvrir la page, ajouter un ingrédient absent du garde-manger, vérifier qu'il s'affiche avec sa quantité et son unité, puis recharger la page et vérifier qu'il est toujours là.

**Acceptance Scenarios**:

1. **Given** la page du garde-manger affichée, **When** l'utilisateur saisit un nom, une quantité strictement positive et une unité valide puis valide, **Then** l'ingrédient apparaît dans la liste avec ces valeurs.
2. **Given** un ingrédient ajouté, **When** l'utilisateur recharge la page (le serveur restant démarré), **Then** l'ingrédient est toujours présent ; après un redémarrage du serveur, le garde-manger revient au jeu de départ (FR-018).
3. **Given** un ingrédient ajouté, **When** l'utilisateur demande des recettes, **Then** le garde-manger pris en compte contient cet ingrédient.
4. **Given** un nom déjà présent dans le garde-manger, **When** l'utilisateur tente de l'ajouter, **Then** l'ajout est refusé avec un message lisible indiquant que l'ingrédient existe déjà, et la liste reste inchangée.
5. **Given** un nom vide (ou composé uniquement d'espaces), une quantité inférieure ou égale à zéro, ou une unité absente, **When** l'utilisateur valide, **Then** l'ajout est refusé avant envoi par la validation de l'interface, avec un message lisible propre à chaque champ en cause, et rien n'est enregistré (le serveur refuse de toute façon une telle demande par un 400 générique).
6. **Given** un ingrédient « œufs » déjà présent, **When** l'utilisateur tente d'ajouter « oeufs » (ou « Oeufs »), **Then** l'ajout est refusé comme doublon avec le message habituel, et la liste reste inchangée.

---

### User Story 2 - Être aidé par l'autocomplétion pendant la saisie du nom (Priority: P1)

Pendant qu'il tape le nom d'un ingrédient, l'utilisateur voit des suggestions d'ingrédients courants qui correspondent à ce qu'il a déjà saisi, et peut en choisir une d'un clic ou au clavier.

**Why this priority**: l'autocomplétion est explicitement demandée au jalon 48h ; elle évite les fautes de frappe et les variantes d'un même ingrédient (« oeuf », « œufs »), ce qui rend les doublons moins probables et les recettes plus cohérentes.

**Independent Test**: saisir les premières lettres d'un ingrédient courant, vérifier qu'une liste de suggestions pertinentes apparaît, en choisir une et vérifier que le nom est repris dans le champ.

**Acceptance Scenarios**:

1. **Given** le champ du nom, **When** l'utilisateur saisit au moins deux caractères, **Then** une liste courte de suggestions correspondant à la saisie s'affiche.
2. **Given** des suggestions affichées, **When** l'utilisateur en choisit une (clic, ou clavier : flèches puis Entrée), **Then** le nom complet de la suggestion remplit le champ.
3. **Given** une saisie sans correspondance, **When** les suggestions sont recherchées, **Then** aucune suggestion n'est affichée et aucune erreur n'apparaît.
4. **Given** une saisie avec ou sans majuscules, avec ou sans accents (« oeuf », « ŒUFS », « creme »), **When** les suggestions sont recherchées, **Then** les ingrédients correspondants (« Œufs », « Crème fraîche ») sont proposés.
5. **Given** des suggestions affichées, **When** l'utilisateur utilise un lecteur d'écran ou le clavier seul, **Then** la liste est annoncée et entièrement utilisable sans souris.

---

### User Story 3 - Modifier un ingrédient existant (Priority: P1)

L'utilisateur a utilisé de la farine ou s'est trompé d'unité : il modifie la quantité, l'unité ou le nom d'un ingrédient déjà présent, valide, et la liste est mise à jour.

**Why this priority**: les quantités évoluent à chaque course ou recette ; un garde-manger qu'on ne peut pas corriger devient vite faux et les recettes proposées deviennent incohérentes.

**Independent Test**: choisir un ingrédient de la liste, changer sa quantité, valider, vérifier la nouvelle valeur affichée et conservée après rechargement.

**Acceptance Scenarios**:

1. **Given** un ingrédient dans la liste, **When** l'utilisateur modifie sa quantité ou son unité et valide, **Then** la liste affiche les nouvelles valeurs, conservées après rechargement.
2. **Given** un ingrédient dans la liste, **When** l'utilisateur change son nom pour un nom déjà porté par un autre ingrédient, **Then** la modification est refusée avec un message lisible, l'ingrédient garde ses valeurs d'origine.
3. **Given** une modification en cours, **When** l'utilisateur saisit une quantité inférieure ou égale à zéro ou un nom vide, **Then** la modification est refusée avec un message lisible et l'ingrédient garde ses valeurs d'origine.
4. **Given** une modification en cours, **When** l'utilisateur l'annule, **Then** aucune valeur n'est changée.
5. **Given** un ingrédient supprimé entre-temps (par un autre onglet, par exemple), **When** l'utilisateur valide la modification de cet ingrédient, **Then** un message lisible indique que l'ingrédient n'existe plus et la liste est rafraîchie.

---

### User Story 4 - Supprimer un ingrédient (Priority: P1)

L'utilisateur n'a plus un ingrédient (périmé, terminé) : il le supprime et il disparaît de la liste.

**Why this priority**: sans suppression, des ingrédients qu'il n'a plus continueraient d'alimenter les recettes proposées.

**Independent Test**: supprimer un ingrédient de la liste, vérifier qu'il disparaît, recharger la page et vérifier qu'il n'est pas revenu.

**Acceptance Scenarios**:

1. **Given** un ingrédient dans la liste, **When** l'utilisateur demande sa suppression et la confirme, **Then** il disparaît de la liste et n'est plus pris en compte pour les recettes.
2. **Given** une demande de suppression, **When** l'utilisateur annule la confirmation, **Then** l'ingrédient reste dans la liste.
3. **Given** un ingrédient supprimé, **When** l'utilisateur recharge la page (le serveur restant démarré), **Then** il n'est pas réapparu ; après un redémarrage du serveur, il réapparaît avec le jeu de départ (FR-018, comportement assumé).
4. **Given** un ingrédient déjà supprimé entre-temps, **When** l'utilisateur confirme sa suppression, **Then** un message lisible l'indique et la liste est rafraîchie (pas d'erreur bloquante).
5. **Given** la suppression du dernier ingrédient, **When** la liste devient vide, **Then** le message « Votre garde-manger est vide » s'affiche (comportement de la feature 003).

---

### Edge Cases

- Que se passe-t-il quand le serveur ne répond pas pendant un ajout, une modification ou une suppression ? Un message compréhensible s'affiche, rien n'est présenté comme enregistré, et la saisie de l'utilisateur est conservée pour qu'il puisse réessayer.
- Que se passe-t-il quand le nom ne diffère d'un existant que par la casse, les accents, des espaces autour ou la ligature « œ » (« œufs », « Œufs », « Oeufs » et « oeufs ») ? Ils sont considérés comme le même ingrédient : l'ajout est refusé comme doublon (409 côté serveur).
- Que se passe-t-il quand la quantité n'est pas un nombre (texte, champ vide) ? La validation est refusée avec un message lisible, comme pour une quantité inférieure ou égale à zéro (les quantités approximatives du type « une poignée » restent hors périmètre, jalon 72h).
- Que se passe-t-il quand l'utilisateur clique deux fois rapidement sur « Ajouter » ? Un seul ingrédient est créé ; la seconde demande est ignorée ou refusée comme doublon sans erreur bloquante.
- Que se passe-t-il quand la suggestion choisie correspond à un ingrédient déjà présent ? Elle reste sélectionnable, mais la validation refuse le doublon avec le message habituel.
- Que se passe-t-il avec un nom très long ? Il est refusé au-delà de la limite fixée au contrat, avec un message lisible.
- Que se passe-t-il quand le garde-manger est vide ? L'ajout reste possible depuis l'état vide.
- Que se passe-t-il quand l'utilisatrice supprime le dernier ingrédient ? Le message « Votre garde-manger est vide » s'affiche et l'ajout reste possible ; ce vide ne dure que tant que le serveur n'est pas redémarré, car le jeu de départ est rechargé à chaque démarrage (FR-018).
- Que se passe-t-il au redémarrage du serveur ? La table des ingrédients est vidée puis rechargée avec le jeu de départ : les ajouts, modifications et suppressions sont perdus (comportement assumé). Le profil d'allergènes (spec 009) n'est pas concerné et reste mémorisé.
- Que se passe-t-il sur un petit écran ? Les formulaires et les suggestions restent utilisables sans casser la mise en page.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: L'utilisateur MUST pouvoir ajouter au garde-manger un ingrédient défini par un nom, une quantité et une unité.
- **FR-002**: L'utilisateur MUST pouvoir modifier le nom, la quantité et l'unité d'un ingrédient existant.
- **FR-003**: L'utilisateur MUST pouvoir supprimer un ingrédient existant, après une confirmation explicite.
- **FR-004**: Le système MUST refuser un nom vide ou composé uniquement d'espaces, une quantité absente, non numérique ou inférieure ou égale à zéro, et une unité qui n'appartient pas à l'énumération du contrat (feature 002).
- **FR-005**: Le système MUST garantir l'unicité du nom d'un ingrédient dans le garde-manger, en comparant sans tenir compte de la casse, des accents, de la ligature « œ » (« œufs » = « Oeufs » = « oeufs ») ni des espaces de début et de fin ; un ajout ou une modification qui créerait un doublon MUST être refusé.
- **FR-006**: Le système MUST refuser de modifier ou de supprimer un ingrédient qui n'existe pas (ou plus) avec une réponse distincte des autres erreurs, que l'interface traduit en message lisible.
- **FR-007**: Les modifications MUST être conservées entre deux chargements de la page tant que le serveur reste démarré, y compris la suppression d'un ingrédient du jeu de départ ; elles ne sont pas conservées après un redémarrage du serveur (FR-018).
- **FR-008**: La génération de recettes (features 004 et 005) MUST s'appuyer sur le garde-manger tel que modifié par l'utilisateur.
- **FR-009**: L'interface MUST afficher, pour chaque échec (champ invalide, doublon, ingrédient inexistant, serveur injoignable), un message en français, compréhensible, propre à la cause et sans détail technique, et MUST conserver la saisie de l'utilisateur pour lui permettre de corriger. Les messages propres à chaque champ invalide (nom, quantité, unité) MUST provenir d'une validation par champ côté interface avant l'envoi ; le serveur reste la source de vérité et refuse malgré tout une demande invalide par une erreur 400 générique (code et message du contrat, sans détail par champ), que l'interface traduit en message générique.
- **FR-010**: L'interface MUST proposer des suggestions de noms d'ingrédients pendant la saisie du nom, à partir de deux caractères, de façon insensible à la casse et aux accents, avec un nombre limité de suggestions affichées.
- **FR-011**: L'interface MUST permettre de choisir une suggestion à la souris et au clavier, et la liste de suggestions MUST être annoncée par un lecteur d'écran.
- **FR-012**: La source des suggestions MUST être indépendante du contenu actuel du garde-manger : l'utilisateur doit pouvoir se voir suggérer un ingrédient qu'il n'a pas encore.
- **FR-013**: L'interface MUST empêcher le double envoi d'un même formulaire (bouton désactivé pendant l'enregistrement) et MUST afficher un état de chargement pendant les opérations.
- **FR-014**: Après chaque ajout, modification ou suppression réussi, la liste affichée MUST refléter le contenu à jour du garde-manger sans que l'utilisateur ait à recharger la page.
- **FR-015**: Le tri stable de la liste (alphabétique par défaut, feature 003) MUST être conservé après ajout ou modification.
- **FR-016**: Les saisies, messages et libellés visibles MUST être en français ; l'interface MUST être utilisable au clavier et lisible par un lecteur d'écran.
- **FR-017**: Les échanges nécessaires (ajout, modification, suppression, suggestions) MUST être décrits au contrat d'échange avant tout code qui en dépend (règle de gel du contrat, version 1.1.0 définie par la spec 006). L'ingrédient est identifié pour être modifié ou supprimé par un identifiant technique renvoyé par le serveur (champ facultatif `id`, fixé par la spec 006 et utilisé dans l'adresse).
- **FR-018**: À chaque démarrage du back, la table des ingrédients MUST être vidée puis rechargée avec le jeu de départ, de sorte que l'état de départ soit toujours identique et prévisible. Les ajouts, modifications et suppressions de l'utilisatrice sont donc perdus au redémarrage du back (comportement assumé). Le profil d'allergènes (ressource séparée, spec 009) reste mémorisé et n'est pas concerné.
- **FR-019**: La liste des suggestions MUST être une liste curée maison en français (environ 150 à 500 noms courants), écrite par l'équipe ; `ingrds_500.txt` sert seulement d'inspiration, sans copie du fichier (décision de la feature 003).
- **FR-020**: L'utilisateur MUST pouvoir valider un nom absent de la liste de suggestions (saisie libre) : il reste valide s'il respecte les règles de validation (non vide, pas de doublon).

### Key Entities *(include if feature involves data)*

- **Ingrédient du garde-manger**: produit disponible ; nom unique (comparé sans casse, accents, espaces de bord ni ligature « œ »), quantité strictement positive, unité du contrat ; identifié de façon stable pour pouvoir être modifié ou supprimé par un identifiant technique renvoyé par le serveur (champ facultatif `id`, spec 006).
- **Garde-manger**: ensemble des ingrédients de l'utilisateur ; un seul, sans propriétaire (pas de compte), initialisé par le jeu de départ, rechargé à chaque démarrage du serveur (FR-018), puis modifiable tant que le serveur reste démarré.
- **Suggestion d'ingrédient**: nom d'ingrédient courant proposé pendant la saisie ; provient d'une liste curée en français, distincte du garde-manger.
- **Erreur de modification**: cause d'échec présentée à l'utilisateur (champ invalide, doublon, ingrédient inexistant, serveur injoignable), chacune avec un message lisible propre.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: L'utilisateur ajoute un ingrédient en moins de 30 secondes et en moins de 5 interactions (saisie, choix de la suggestion, quantité, unité, validation).
- **SC-002**: 100 % des ajouts, modifications et suppressions réussis sont visibles dans la liste sans rechargement et conservés après rechargement de la page (serveur resté démarré).
- **SC-003**: 100 % des saisies invalides (nom vide, quantité inférieure ou égale à zéro, unité invalide, doublon, ingrédient inexistant) sont refusées avec un message distinct et lisible, sans modifier le garde-manger. Les messages propres à chaque champ (nom, quantité, unité) sont produits par la validation de l'interface avant envoi ; le serveur refuse en plus ces demandes par un 400 générique, vérifié par des tests côté serveur.
- **SC-004**: Les suggestions apparaissent en moins d'une seconde après la saisie du deuxième caractère, et pour une saisie comme « oeuf » ou « creme » proposent au moins l'ingrédient correspondant accentué.
- **SC-005**: Après modification du garde-manger, 100 % des recettes demandées reposent sur le contenu à jour (démontrable en supprimant un ingrédient puis en vérifiant qu'il n'est plus utilisé).
- **SC-006**: Le parcours ajout, modification, suppression est démontrable de bout en bout en local en moins de 3 minutes.
- **SC-007**: Chaque règle de saisie (nom vide, quantité, unité, doublon, inexistant) et chaque état de l'interface (chargement, succès, erreur, liste vide) est couvert par au moins un test automatisé.
- **SC-008**: À chaque démarrage du serveur, le garde-manger contient exactement le jeu de départ, quel que soit son état avant l'arrêt (100 % des démarrages testés), et le profil d'allergènes mémorisé est inchangé.

## Assumptions

- L'utilisateur est unique, sans compte (état de l'appli au MVP2) ; le profil d'allergènes (spec 009) est une ressource séparée du garde-manger.
- Dépendance au contrat : cette feature requiert la version 1.1.0 du contrat d'échange (spec 006), qui définit les nouveaux échanges, l'identifiant technique d'un ingrédient (champ facultatif `id`) et les erreurs associées. Elle ne les redéfinit pas ; toute évolution passe d'abord par `contract/CHANGELOG.md`.
- Impact sur l'existant : le garde-manger n'est plus en lecture seule. Le test existant qui exige un refus (405) des modifications sur le garde-manger, ainsi que les exigences FR-008/FR-009 de la feature 003 (« aucune action de modification »), sont volontairement contredits par cette feature et devront être mis à jour avec elle. De même, le test du jeu de départ (chargement idempotent, qui réinsère aujourd'hui les ingrédients manquants à chaque démarrage) devra être adapté à FR-018 (vidage puis rechargement du jeu de départ à chaque démarrage, au lieu d'une insertion idempotente). Cela remplace la décision précédente de la Clarification de cette session (« le jeu de départ n'est chargé que si la table est vide »).
- Les unités sont celles du contrat (`g`, `kg`, `ml`, `l`, `tsp`, `tbsp`, `unit`) ; les quantités sont numériques (les quantités approximatives restent au jalon 72h).
- Les noms d'ingrédients sont en français.
- Les features 001, 002, 003 sont des prérequis ; 004 et 005 consomment le garde-manger modifié.
- Décisions actées (session 2026-11-25) : le garde-manger est remis au jeu de départ à chaque démarrage du serveur (FR-018, revirement), la liste de suggestions est une liste maison en français (FR-019) et la saisie libre est autorisée (FR-020).
- Aucune authentification n'est nécessaire.
- Hors périmètre : quantités approximatives, import en masse, historique des modifications, annulation d'une suppression, persistance du garde-manger entre deux redémarrages du serveur, profil complet hors allergènes (jalon 72h ; au 48h, le profil porte déjà les allergènes, spec 009).
- S'appuie sur le socle front de la spec 010 (coque d'application, navigation Garde-manger / Profil / Recettes, configuration d'URL d'API, gestion partagée du chargement et des erreurs), qui doit être livré avant cette spec (ordre d'exécution : 010, puis 006, puis 007 / 008 / 009).
- Les messages propres à chaque champ (nom, quantité, unité) viennent d'une validation par champ côté interface avant envoi ; le serveur reste source de vérité et refuse malgré tout une demande invalide par un 400 générique {code, message}, erreur nouvelle en 1.1.0 (spec 006).
