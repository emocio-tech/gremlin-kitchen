# Feature Specification: Rejet des recettes contenant un allergène déclaré

**Feature Branch**: `009-allergen-rejection`

**Created**: 2026-11-25

**Status**: Draft

**Input**: User description: "Jalon 48h : une allergie déclarée n'apparaît jamais dans les recettes proposées. L'utilisatrice déclare des allergènes ; le back rejette toute recette dont un ingrédient correspond à un allergène déclaré, sans se fier au seul LLM ; les allergènes sont aussi transmis au LLM pour qu'il les évite."

## Clarifications

### Session 2026-11-25

- Q : comment les allergènes sont-ils déclarés au 48h ? → R : profil unique mémorisé côté serveur (GET/PUT /api/profile, champ allergens seul au 48h, champs facultatifs ajoutés au 72h)
- Q : s'il reste moins de recettes que prévu après rejet pour allergène, que fait-on ? → R : si au moins une recette reste, on renvoie le nombre réduit ; l'erreur « génération impossible » n'est levée que si aucune recette ne reste
- Q : un ingrédient du garde-manger correspondant à un allergène déclaré est-il ignoré ou signalé ? → R : ignoré pour la génération ET signalé à l'utilisatrice ; la réponse de succès doit donc pouvoir porter un avis lisible à afficher (cet avis sert aussi au cas d'un allergène absent de la table de correspondances)
- Q : un élément d'allergène vide est-il refusé ? → R : non, le serveur ignore les éléments vides ou blancs et fusionne les doublons ; il refuse (400) seulement une liste mal formée, trop longue, ou un élément trop long
- Q : qui affiche l'avis de génération dans l'écran « Recettes » ? → R : cette spec porte l'affichage des avis de bout en bout (nouvelle user story 5) ; le champ du contrat est défini par la spec 006 (FR-022)
- Q : comment éviter les faux positifs de la correspondance d'allergène ? → R : correspondance sur des mots entiers, via une table de correspondances AVEC EXCLUSIONS EXPLICITES (exemples : « noix de coco » non rejetée pour « fruits à coque » ; « beurre de cacahuète » non rejeté pour le lactose) ; la table (synonymes et exclusions) est explicite, testée cas par cas et relue avant livraison, la liste complète étant fixée au plan
- Q : que se passe-t-il si le profil est illisible pendant une génération ? → R : la génération échoue (fail-closed) avec une erreur existante du contrat, sans nouveau code, sans générer ni renvoyer de recette non contrôlée

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Ne jamais voir une recette contenant mon allergène (Priority: P1)

L'utilisatrice déclare un ou plusieurs allergènes (par exemple « arachide » ou « lactose »), puis demande des recettes. Aucune des recettes proposées ne contient d'ingrédient correspondant à ces allergènes, même si le modèle de langage en a généré une par erreur : une telle recette est écartée avant d'arriver à l'écran.

**Why this priority**: c'est le critère de sortie du jalon 48h (« une allergie déclarée n'apparaît jamais dans les recettes proposées ») et un enjeu de sécurité alimentaire. Sans ce contrôle, l'application peut mettre en danger l'utilisatrice.

**Independent Test**: avec un modèle simulé qui renvoie volontairement des recettes contenant l'allergène déclaré, vérifier qu'aucune de ces recettes n'est renvoyée.

**Acceptance Scenarios**:

1. **Given** l'allergène « arachide » déclaré et un modèle simulé qui renvoie une recette contenant des cacahuètes parmi des recettes saines, **When** l'utilisatrice demande des recettes, **Then** la recette piégée n'est pas renvoyée et seules les recettes sans allergène le sont.
2. **Given** un allergène déclaré, **When** les recettes sont renvoyées, **Then** aucun ingrédient d'aucune d'elles ne correspond à cet allergène.
3. **Given** aucun allergène déclaré, **When** l'utilisatrice demande des recettes, **Then** le comportement est identique à celui du jalon 24h (aucun rejet pour allergène).

---

### User Story 2 - Reconnaître l'allergène sous ses différentes formes (Priority: P1)

L'allergène est reconnu quelle que soit la façon dont il apparaît dans une recette : accents, majuscules, singulier ou pluriel, synonymes et dérivés. Déclarer « lactose » écarte les recettes contenant du lait, de la crème, du beurre ou du fromage ; « arachide » écarte les « cacahuètes » ; « gluten » écarte le blé et la farine.

**Why this priority**: un contrôle limité à la correspondance exacte du mot laisserait passer des recettes dangereuses (« cacahuète » alors que « arachide » est déclaré).

**Independent Test**: pour chaque allergène de la table de correspondances, soumettre des recettes piégées utilisant des variantes et vérifier leur rejet ; pour chaque exclusion de la table, vérifier l'absence de rejet.

**Acceptance Scenarios**:

1. **Given** « lactose » déclaré, **When** une recette contient « crème fraîche », « beurre » ou « fromage râpé », **Then** elle est rejetée.
2. **Given** « arachide » déclaré, **When** une recette contient « cacahuètes » ou « Cacahuete », **Then** elle est rejetée (accents, casse et pluriel ignorés).
3. **Given** « gluten » déclaré, **When** une recette contient « farine de blé », **Then** elle est rejetée.
4. **Given** un allergène déclaré, **When** un ingrédient sans lien ne contient qu'un fragment de mot identique (pas un mot entier), par exemple « laitue » pour « lait », **Then** la recette n'est pas rejetée à tort (voir cas limites sur les faux positifs).
5. **Given** « fruits à coque » déclaré, **When** une recette contient « noix de coco », **Then** elle n'est pas rejetée : la table de correspondances l'exclut explicitement.
6. **Given** « lactose » déclaré, **When** une recette contient « beurre de cacahuète », **Then** elle n'est pas rejetée pour le lactose (exclusion explicite de la table, qui l'emporte sur le synonyme « beurre ») ; avec « arachide » déclaré, la même recette reste rejetée.

---

### User Story 3 - Être informée quand aucune recette n'est sûre (Priority: P2)

Si toutes les recettes générées sont rejetées à cause des allergènes déclarés, l'utilisatrice reçoit une erreur claire plutôt qu'une liste vide ou, pire, une recette dangereuse, et peut relancer la génération.

**Why this priority**: le rejet peut être total ; l'expérience reste acceptable si l'utilisatrice comprend la situation et peut réessayer.

**Independent Test**: avec un modèle simulé qui ne renvoie que des recettes contenant l'allergène, vérifier l'erreur renvoyée et qu'une nouvelle demande est possible.

**Acceptance Scenarios**:

1. **Given** un modèle simulé dont toutes les recettes contiennent l'allergène déclaré, **When** l'utilisatrice demande des recettes, **Then** une erreur claire est renvoyée, cohérente avec l'erreur « génération impossible » existante, et aucune recette n'est affichée.
2. **Given** cette erreur affichée, **When** l'utilisatrice relance la génération, **Then** une nouvelle génération démarre normalement.
3. **Given** seulement certaines recettes rejetées, **When** il en reste assez, **Then** la liste est renvoyée normalement ; s'il reste moins de recettes que prévu mais au moins une, le nombre réduit est renvoyé (le modèle n'est pas relancé pour compléter), et l'erreur « génération impossible » n'est levée que si aucune recette ne reste.

---

### User Story 4 - Déclarer et modifier mes allergènes dans mon profil (Priority: P1)

L'utilisatrice déclare et modifie les allergènes qu'elle veut éviter dans un profil unique, mémorisé côté serveur (un seul utilisateur avant les comptes) : elle les saisit une fois, sans les ressaisir à chaque demande de recettes. L'écran de saisie des allergènes fait partie de cette spec. Les allergènes du profil sont repris à chaque génération suivante, pour le rejet des recettes et aussi communiqués au modèle pour qu'il les évite dès la génération, ce qui réduit le nombre de rejets. Au jalon 48h, le profil ne contient que les allergènes ; d'autres champs facultatifs s'y ajouteront au jalon 72h.

**Why this priority**: sans déclaration, aucun contrôle n'est possible. Mémorisés une fois, les allergènes sont plus pratiques que ressaisis, et le profil du 48h est déjà la ressource qui accueillera le profil complet du 72h.

**Independent Test**: déclarer un allergène dans le profil, fermer puis rouvrir l'application, vérifier qu'il est toujours là, demander des recettes et vérifier que l'allergène est pris en compte à la fois pour le rejet et dans la demande envoyée au modèle simulé.

**Acceptance Scenarios**:

1. **Given** un allergène déclaré dans le profil, **When** la génération est demandée, **Then** la demande au modèle précise qu'il doit éviter cet allergène.
2. **Given** plusieurs allergènes déclarés dans le profil, **When** la génération est demandée, **Then** tous sont contrôlés et transmis.
3. **Given** des allergènes déclarés lors d'une session précédente, **When** l'utilisatrice rouvre l'application, **Then** ses allergènes sont toujours affichés dans le profil, sans ressaisie.
4. **Given** un profil contenant des allergènes, **When** l'utilisatrice en ajoute, en retire ou vide la liste puis demande des recettes, **Then** la génération suivante tient compte de la liste à jour (liste vide : aucun rejet pour allergène).
5. **Given** une saisie invalide (liste mal formée, trop d'éléments, élément trop long), **When** l'utilisatrice l'enregistre, **Then** elle est refusée avec un message compréhensible et le profil mémorisé reste inchangé.
6. **Given** une liste contenant des éléments vides ou blancs, ou des doublons, **When** l'utilisatrice l'enregistre, **Then** les éléments vides ou blancs sont ignorés et les doublons fusionnés, sans erreur.

---

### User Story 5 - Voir les avis de génération sur l'écran Recettes (Priority: P2)

Quand la génération réussit mais que le serveur a quelque chose à signaler (un ingrédient du garde-manger ignoré parce qu'il correspond à un allergène déclaré, ou un allergène dont les synonymes ne sont pas couverts), l'utilisatrice lit l'avis sur l'écran « Recettes », à côté des recettes proposées, tel que le serveur le formule.

**Why this priority**: l'avis n'a de valeur que s'il est vu : sans affichage, l'ingrédient ignoré ou l'allergène mal couvert resterait un silence dangereux. Les recettes sont utilisables sans lui, d'où la priorité P2.

**Independent Test**: avec un serveur simulé qui renvoie des recettes accompagnées d'un avis, d'un seul puis de plusieurs, puis sans aucun avis, vérifier ce qui s'affiche sur l'écran « Recettes ».

**Acceptance Scenarios**:

1. **Given** une génération réussie dont la réponse porte un avis, **When** l'écran « Recettes » s'affiche, **Then** l'avis est visible, avec le texte reçu, sans être reformulé ni interprété par l'interface.
2. **Given** une réponse portant plusieurs avis, **When** l'écran s'affiche, **Then** chaque avis est affiché, dans l'ordre reçu.
3. **Given** une réponse sans avis, **When** l'écran s'affiche, **Then** aucun espace ni message d'avis n'est affiché et l'écran se présente comme avant.
4. **Given** une réponse portant un avis, **When** l'écran s'affiche, **Then** les recettes restent affichées et utilisables : l'avis ne bloque pas leur affichage.

---

### Edge Cases

- **Allergène aussi présent dans le garde-manger** : le garde-manger peut contenir un ingrédient correspondant à l'allergène déclaré ; cet ingrédient ne doit jamais apparaître dans une recette proposée. L'ingrédient est ignoré pour la génération ET signalé à l'utilisatrice par un avis lisible porté par la réponse de succès (FR-011, FR-015).
- **Variantes de nom** : accents, casse, pluriel, synonymes et dérivés sont reconnus (lactose/lait/crème/beurre/fromage ; arachide/cacahuète ; gluten/blé/farine).
- **Allergène absent de la table de correspondances** : la comparaison se fait au minimum sur le nom déclaré lui-même (insensible aux accents, à la casse et au pluriel) ; l'application ne bloque pas la déclaration. L'utilisatrice est prévenue, par un avis lisible porté par la réponse de succès (FR-015), que les synonymes de cet allergène ne sont pas couverts.
- **Faux positifs** : la correspondance porte sur des mots entiers, jamais sur de simples sous-chaînes, via une table de correspondances qui comporte des exclusions explicites. Exemples : « noix de coco » n'est pas rejetée pour « fruits à coque » ; « beurre de cacahuète » n'est pas rejeté pour le lactose (alors que « beurre » est un synonyme du lactose). Un fragment de mot qui n'est pas un mot entier de l'ingrédient (par exemple « laitue » pour « lait ») reste accepté. Une exclusion de la table l'emporte sur une correspondance de synonyme, mais ne vaut que pour l'allergène visé : « beurre de cacahuète » reste rejeté pour « arachide ». Chaque exclusion est un risque de laisser passer un vrai allergène : la table (synonymes ET exclusions) doit être explicite, testée cas par cas et relue avant livraison ; la liste complète des exclusions est fixée au plan.
- **Toutes les recettes rejetées** : erreur claire, relance possible (User Story 3).
- **Allergène vide ou blanc** : ignoré, sans erreur (jamais un motif de refus).
- **Avis de génération** : affiché tel que reçu sur l'écran « Recettes » (User Story 5) ; plusieurs avis sont tous affichés ; l'absence d'avis n'affiche rien ; un avis ne masque jamais les recettes.
- **Allergène en double ou en différentes casses** : traité comme un seul.
- **Étapes de recette mentionnant l'allergène** alors que la liste d'ingrédients ne le contient pas : le contrôle porte sur les ingrédients ; la mention dans les étapes n'est pas le critère de rejet.
- **Profil illisible pendant une génération** : la génération échoue (fail-closed) avec une erreur existante du contrat, sans nouveau code ; aucune recette n'est générée ni renvoyée, car aucun contrôle d'allergène fiable n'est possible (FR-018).

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Le système MUST permettre à l'utilisatrice de déclarer, modifier et retirer ses allergènes dans un profil unique mémorisé côté serveur, via un écran de saisie inclus dans cette spec ; les allergènes MUST persister d'une session à l'autre et MUST être pris en compte à chaque génération suivante sans être ressaisis.
- **FR-002**: Le système MUST rejeter, côté back, toute recette dont au moins un ingrédient correspond à un allergène déclaré, indépendamment de ce que le modèle a produit ou affirmé.
- **FR-003**: Le système MUST transmettre les allergènes déclarés au modèle de langage pour qu'il les évite, sans que ce signal soit jamais considéré comme suffisant.
- **FR-004**: La correspondance entre ingrédient et allergène MUST ignorer les accents, la casse et le pluriel.
- **FR-005**: La correspondance MUST couvrir les synonymes et dérivés usuels des allergènes de la table de correspondances (par exemple lactose : lait, crème, beurre, fromage ; arachide : cacahuète ; gluten : blé, farine).
- **FR-006**: Pour un allergène absent de la table de correspondances, le système MUST appliquer au minimum une correspondance sur le nom déclaré, et MUST en informer l'utilisatrice.
- **FR-007**: La correspondance MUST porter sur des mots entiers (jamais sur de simples fragments de mots), via une table de correspondances comportant des exclusions explicites (par exemple « noix de coco » non rejetée pour « fruits à coque » ; « beurre de cacahuète » non rejeté pour le lactose) ; une exclusion de la table l'emporte sur une correspondance de synonyme. La table (synonymes ET exclusions) MUST être explicite, testée cas par cas et relue avant livraison, car chaque exclusion est un risque de laisser passer un vrai allergène ; la liste complète est fixée au plan.
- **FR-008**: Si toutes les recettes sont rejetées pour cause d'allergène, le système MUST renvoyer une erreur claire, cohérente avec « génération impossible », et MUST permettre de relancer la génération.
- **FR-009**: Une recette rejetée MUST NOT être renvoyée à l'interface, même partiellement.
- **FR-010**: Quand aucun allergène n'est déclaré, le comportement de génération MUST rester identique à celui du jalon 24h : les tests existants du jalon 24h MUST continuer à passer et vérifier la même chose ; les seules modifications autorisées sont des adaptations mécaniques de signature (interface du modèle, constructeur du service) et celles déjà faites par la 007 (garde-manger en lecture seule, chargement du jeu de départ).
- **FR-011**: Un ingrédient du garde-manger correspondant à un allergène déclaré MUST NOT apparaître dans une recette proposée : il est ignoré pour la génération et signalé à l'utilisatrice (voir FR-015).
- **FR-012**: Les allergènes vides, blancs ou en double MUST être ignorés ou fusionnés sans erreur.
- **FR-013**: Le contrat 1.1.0 MUST décrire la ressource profil (lecture et remplacement de la liste d'allergènes) via une entrée de `contract/CHANGELOG.md` avant toute modification de code qui en dépend (règle de gel du contrat). La demande de génération ne porte pas les allergènes : le serveur lit le profil mémorisé.
- **FR-014**: Aucun test MUST appeler le vrai modèle de langage ; tous les cas de rejet sont couverts avec une interface de modèle simulée renvoyant volontairement des recettes piégées.
- **FR-015**: Le système MUST informer l'utilisatrice, par un avis lisible porté par la réponse de succès de la génération, (a) d'un ingrédient du garde-manger ignoré parce qu'il correspond à un allergène déclaré et (b) d'un allergène absent de la table de correspondances dont les synonymes ne sont pas couverts. Le nom et le format du champ d'avis sont fixés au plan.
- **FR-016**: Si, après rejet des recettes pour allergène, il reste au moins une recette mais moins que prévu, le système MUST renvoyer le nombre réduit sans relancer le modèle ; l'erreur « génération impossible » MUST n'être levée que si aucune recette ne reste (complète FR-008).
- **FR-017**: L'écran « Recettes » MUST afficher chaque avis porté par la réponse de succès de la génération, tel que reçu (sans reformulation ni interprétation par l'interface), dans l'ordre reçu ; une réponse sans avis MUST n'afficher aucun avis, et un avis MUST NOT empêcher ni retarder l'affichage des recettes. Le champ du contrat est défini par la spec 006 (FR-022) ; l'affichage est porté de bout en bout par cette spec.
- **FR-018**: Si le profil est illisible au moment d'une génération, la génération MUST échouer avec une erreur existante du contrat (aucun nouveau code, choix précisé au plan), sans générer ni renvoyer de recette non contrôlée (fail-closed).

### Key Entities *(include if feature involves data)*

- **Allergène déclaré**: nom saisi par l'utilisatrice en texte libre, mémorisé dans la liste d'allergènes de son profil unique, à éviter dans toute recette. Remplacé en bloc à chaque enregistrement ; liste vide = aucun allergène déclaré.
- **Table de correspondances**: association entre un allergène et l'ensemble de ses variantes, synonymes et dérivés reconnus, complétée d'exclusions explicites (ingrédients à ne pas rejeter malgré un mot en commun, par exemple « noix de coco » pour « fruits à coque ») ; explicite, testée cas par cas et relue avant livraison.
- **Recette rejetée**: recette générée écartée parce qu'au moins un de ses ingrédients correspond à un allergène déclaré ; elle n'est jamais exposée à l'interface.
- **Avis de génération**: message lisible facultatif porté par la réponse de succès de la génération (champ défini par la spec 006, FR-022), affiché tel quel sur l'écran « Recettes » (FR-017) ; zéro, un ou plusieurs par réponse ; sans effet sur l'affichage des recettes.
- **Erreur de génération**: erreur existante « génération impossible », étendue au cas où toutes les recettes sont rejetées pour allergène.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 0 recette contenant un allergène déclaré n'est renvoyée à l'utilisatrice, vérifié avec un modèle simulé qui renvoie volontairement des recettes piégées (nom exact, variantes accentuées, pluriel, synonymes et dérivés).
- **SC-002**: 100 % des allergènes de la table de correspondances ont au moins un test de rejet par synonyme ou dérivé.
- **SC-003**: Dans le cas où toutes les recettes sont rejetées, l'utilisatrice obtient une erreur claire en une seule demande et peut relancer d'un clic, sans plantage.
- **SC-004**: Sans allergène déclaré, 100 % des tests existants du jalon 24h passent sans changement de ce qu'ils vérifient (adaptations mécaniques de signature et modifications de la 007 exceptées : garde-manger en lecture seule, chargement du jeu de départ).
- **SC-005**: Les faux positifs documentés (fragments non entiers et exclusions de la table) ne provoquent aucun rejet injustifié dans les tests ; chaque exclusion a un test dédié et la table a été relue avant livraison.
- **SC-006**: La démonstration du critère de sortie (saisir une allergie dans le profil, générer des recettes, constater son absence) se fait de bout en bout en local en moins de 2 minutes.
- **SC-007**: Dans 100 % des essais simulés, un avis (ou plusieurs) porté par la réponse est affiché tel que reçu sur l'écran « Recettes », une réponse sans avis n'affiche aucun avis, et les recettes restent affichées dans tous les cas.
- **SC-008**: Dans 100 % des essais simulés où le profil est illisible, la génération échoue avec une erreur existante du contrat et aucune recette n'est renvoyée.

## Assumptions

- Dépend de la feature 004 (génération, avec validation de structure et de cohérence avec le garde-manger) et du contrat 1.1.0 (feature 006) ; le contrat 1.1.0 décrit la ressource profil (lecture et remplacement de la liste d'allergènes) et la possibilité, pour la réponse de succès de la génération, de porter des avis facultatifs lisibles à afficher (spec 006, FR-022), nécessaires à FR-015.
- Le profil utilisateur complet n'arrive qu'au jalon 72h : au 48h, le profil ne contient que les allergènes (écran de saisie inclus dans cette spec) ; ses champs facultatifs (régimes, goûts, couverts, temps de cuisine, équipement) s'ajouteront au 72h par ajouts compatibles.
- Le contrôle se fait sur la liste d'ingrédients des recettes, pas sur le texte des étapes.
- La table de correspondances est maintenue dans le projet ; son contenu initial couvre les allergènes courants (arachide, lait/lactose, gluten, œuf, fruits à coque, poisson, crustacés, soja, sésame) ; son exhaustivité n'est pas garantie. Elle comporte aussi des exclusions explicites (au minimum « noix de coco » non rejetée pour « fruits à coque » et « beurre de cacahuète » non rejeté pour le lactose) ; la liste complète des synonymes et des exclusions est fixée au plan et relue avant livraison.
- Le nombre de recettes visé reste celui défini par le contrat ; le rejet d'une recette n'entraîne pas de modification du contrat au-delà de l'ajout de la ressource profil et des avis facultatifs de la réponse de succès ; un nombre de recettes inférieur à celui visé (au moins une) reste une réponse de succès.
- Aucun appel au vrai modèle de langage n'est fait dans les tests (mocks de l'interface du modèle, jamais de stub).
- Utilisation par une seule utilisatrice, sans compte.
- S'appuie sur le socle front de la spec 010 (coque d'application, navigation Garde-manger / Profil / Recettes, configuration d'URL d'API, gestion partagée du chargement et des erreurs), qui doit être livré avant cette spec (ordre d'exécution : 010, puis 006, puis 007 / 008 / 009).
- Le profil d'allergènes est une ressource séparée du garde-manger : il reste mémorisé entre deux redémarrages du serveur, contrairement à la table des ingrédients, vidée puis rechargée avec le jeu de départ à chaque démarrage (spec 007, FR-018).
