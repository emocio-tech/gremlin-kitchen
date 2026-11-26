# Feature Specification: Garde-fous de génération autour du LLM

**Feature Branch**: `014-llm-guardrails`

**Created**: 2026-11-26

**Status**: Draft

**Input**: User description: "Garde-fous de génération autour du LLM, ciblés sur le delta de la spec 009 (rejet des allergènes), à partir du benchmark `specs/011-llm-benchmark/benchmark-results.md` (Tour 3) : (1) relance de la génération avec un retour correctif quand des recettes sont rejetées pour allergène ; (2) couverture des allergènes cachés dans la table de correspondances (ex. sauce soja, donc gluten). Hors périmètre : juge LLM, choix du modèle."

## Contexte

Le benchmark informel des modèles (spec 011, Tour 3 ; branche `worktree-011-presentation-benchmark`, pas encore fusionnée) a mesuré ce qui rend la génération sûre avec de petits modèles derrière un détecteur déterministe :

- une **relance simple** (même demande) ne corrige pas une erreur systématique : sur le gluten, un petit modèle échoue encore une fois sur trois après trois essais ;
- un **retour correctif** (dire au modèle quels ingrédients étaient interdits) rattrape l'erreur, mais après deux à trois essais ;
- **retirer du stock les ingrédients interdits avant l'appel** supprime l'erreur : un seul essai, environ 1 300 tokens ;
- aucun modèle testé ne repère seul un allergène **caché** : la sauce soja (qui contient du blé) est revenue dans les recettes sans gluten dans 9 essais sur 9 pour les trois modèles finalistes.

La spec 009 (rejet des allergènes) couvre déjà le filtrage du stock avant l'appel (FR-011), la transmission des allergènes au modèle (FR-003), le rejet côté back (FR-002) et l'échec fail-closed (FR-018). Cette spec ne les réécrit pas : elle ajoute uniquement ce qui manque. Elle modifie aussi un cas précis de la 009 : quand le rejet pour allergène ne laisse aucune recette sûre, le système redemande au modèle avant de renvoyer l'erreur (009, User Story 3, scénario 1). Le cas où il reste au moins une recette sûre ne change pas (009, FR-016).

## Clarifications

### Session 2026-11-26

- Q : quelle feature et quel numéro ? → R : feature 014 ciblée sur le delta de la 009 (le numéro 013 est déjà pris par la branche `013-mcp-pantry-allergens`) ; elle dépend de la 009 sans la réécrire.
- Q : que fait le système quand un essai mélange recettes sûres et recettes rejetées ? → R : il renvoie les recettes sûres sans relancer (009, FR-016 inchangé) ; il ne relance avec retour correctif que lorsqu'il ne reste aucune recette sûre, ce qui limite le coût sur le budget partagé du proxy.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Obtenir des recettes sûres même quand le premier essai du modèle est rejeté (Priority: P1)

L'utilisatrice a déclaré un allergène et demande des recettes. Si le premier essai du modèle ne laisse aucune recette sûre parce que toutes ont été rejetées pour allergène, le système redemande une génération au modèle en lui indiquant précisément quels ingrédients étaient interdits, au lieu d'abandonner sur une erreur. L'utilisatrice reçoit des recettes sûres sans avoir à relancer elle-même. Si l'essai laisse au moins une recette sûre, elle est renvoyée telle quelle, sans relance (comportement de la 009).

**Why this priority**: c'est ce que le benchmark a montré de plus utile après le filtrage du stock : une relance identique répète la même erreur, un retour correctif la corrige. Sans lui, un modèle plus petit et moins cher n'est pas exploitable en sécurité, et l'utilisatrice reçoit plus souvent une erreur « génération impossible ».

**Independent Test**: avec un modèle simulé qui renvoie d'abord des recettes contenant l'allergène déclaré puis, quand la demande de correction lui est transmise, des recettes sans allergène, vérifier que seules les recettes sûres sont renvoyées, que la demande de correction nomme les ingrédients interdits détectés, et que le nombre d'appels au modèle reste dans la limite fixée.

**Acceptance Scenarios**:

1. **Given** un allergène déclaré et un modèle simulé dont le premier essai ne contient que des recettes rejetées pour allergène (aucune recette sûre), **When** l'utilisatrice demande des recettes, **Then** le système redemande au modèle avec un retour correctif nommant les ingrédients interdits, et renvoie les recettes sûres du second essai.
2. **Given** un modèle simulé qui répète l'erreur à chaque essai, **When** la limite d'essais est atteinte, **Then** aucune recette contenant l'allergène n'est renvoyée et l'erreur « génération impossible » existante est renvoyée, sans nouveau code d'erreur.
3. **Given** un modèle simulé dont le premier essai mélange des recettes sûres et des recettes rejetées pour allergène, **When** l'utilisatrice demande des recettes, **Then** les recettes sûres sont renvoyées sans relance (le nombre réduit de la 009, FR-016, s'applique).
4. **Given** aucun allergène déclaré, **When** l'utilisatrice demande des recettes, **Then** le comportement est identique à celui d'avant : aucun retour correctif, aucun essai supplémentaire.
5. **Given** un premier essai dont toutes les recettes sont sûres, **When** l'utilisatrice demande des recettes, **Then** une seule génération est effectuée, sans surcoût.
6. **Given** un retour correctif envoyé au modèle, **When** la réponse suivante contient encore un ingrédient interdit, **Then** le détecteur côté back la rejette comme la précédente : la correction demandée au modèle n'est jamais considérée comme suffisante.

---

### User Story 2 - Reconnaître les allergènes cachés dans les produits transformés (Priority: P1)

Un ingrédient peut contenir un allergène sans le nommer : la sauce soja contient du blé, donc du gluten ; d'autres produits transformés ont le même défaut. Pour un allergène déclaré (par exemple « gluten »), le système rejette aussi les recettes dont un ingrédient est un produit connu pour en contenir, même si le nom de l'allergène n'y figure pas. Les cas ambigus (variantes explicitement sans l'allergène) sont gérés par des exclusions explicites, relues.

**Why this priority**: le benchmark a montré que même avec la contrainte dans la demande, aucun modèle ne repère ce cas (9 essais sur 9 pour la sauce soja sur le gluten) : seul le contrôle côté back peut l'arrêter, et un contrôle limité aux mots évidents (blé, farine) laisserait passer une recette dangereuse pour une personne cœliaque.

**Independent Test**: pour chaque correspondance « produit caché → allergène » de la table, soumettre une recette piégée avec l'allergène déclaré et vérifier son rejet ; pour chaque exclusion, vérifier l'absence de rejet.

**Acceptance Scenarios**:

1. **Given** « gluten » déclaré, **When** une recette contient « sauce soja », **Then** elle est rejetée.
2. **Given** « gluten » déclaré, **When** une recette contient une variante explicitement exclue de la table (par exemple « sauce soja sans gluten »), **Then** elle n'est pas rejetée, l'exclusion l'emportant sur la correspondance.
3. **Given** un allergène autre que le gluten déclaré (par exemple « arachide »), **When** une recette contient « sauce soja », **Then** elle n'est pas rejetée pour cet allergène (la correspondance ne vaut que pour l'allergène visé).
4. **Given** « soja » déclaré, **When** une recette contient « sauce soja », **Then** elle est rejetée (le nom de l'allergène apparaît dans l'ingrédient, comme avant).
5. **Given** un ingrédient du garde-manger correspondant à un allergène caché, **When** la génération est demandée, **Then** il est traité comme tout ingrédient du garde-manger correspondant à un allergène déclaré dans la 009 : ignoré pour la génération et signalé par un avis (009, FR-011 et FR-015).

---

### User Story 3 - Garder la génération rapide et bornée en coût (Priority: P2)

Les relances avec retour correctif ne doivent pas faire exploser la durée d'attente ni la consommation du budget partagé du proxy. L'utilisatrice n'attend pas indéfiniment, et l'équipe peut compter combien d'appels au modèle une demande peut consommer au maximum.

**Why this priority**: le benchmark a mesuré le coût d'un retour correctif : deux à trois fois plus d'essais, de temps et de tokens qu'un appel unique ; le budget du proxy est partagé et une limite de débit a déjà été atteinte pendant les tests. Un garde-fou sans plafond deviendrait lui-même un risque.

**Independent Test**: avec un modèle simulé qui échoue systématiquement, vérifier que le nombre d'appels au modèle pour une demande ne dépasse jamais la limite et que l'utilisatrice reçoit le résultat prévu à la fin.

**Acceptance Scenarios**:

1. **Given** un modèle simulé qui renvoie toujours des recettes rejetées, **When** l'utilisatrice demande des recettes, **Then** le nombre total d'appels au modèle pour cette demande ne dépasse pas la limite configurée, tous types de relance confondus (réponse structurellement invalide ou recettes rejetées pour allergène).
2. **Given** une demande qui a consommé plusieurs essais, **When** le plafond de générations par période (spec 004) est évalué, **Then** la demande compte pour une seule génération, quel que soit le nombre d'essais internes.
3. **Given** une relance en cours, **When** le modèle ne répond pas ou répond en erreur, **Then** l'erreur existante du contrat s'applique, sans nouveau code et sans recette non contrôlée.

---

### Edge Cases

- **Allergène déclaré absent de la table** : le comportement de la 009 (correspondance minimale sur le nom déclaré, avis à l'utilisatrice) reste inchangé ; le retour correctif nomme alors les ingrédients rejetés par cette correspondance minimale.
- **Modèle qui renvoie des recettes rejetées pour un autre motif** (structure invalide, incohérence avec le garde-manger) : ces cas relèvent des relances déjà existantes (004, 012) ; le retour correctif ne concerne que le rejet pour allergène, mais l'ensemble des essais partage la même limite.
- **Même ingrédient rejeté plusieurs fois** : le retour correctif cumule les ingrédients interdits déjà vus pour ne pas les redemander à l'essai suivant.
- **Allergènes multiples déclarés** : le retour correctif liste tous les ingrédients interdits détectés, par allergène, sans les mélanger.
- **Recette partiellement sûre** : si une partie des recettes d'un essai est sûre et le reste rejeté, les recettes sûres sont renvoyées sans relance et ne sont jamais modifiées (Clarifications, 009 FR-016).
- **Relance qui renvoie moins de recettes que prévu** : après une relance, toute recette sûre est renvoyée même si leur nombre est inférieur au nombre attendu (009, FR-016).
- **Produit transformé non listé** : la table ne peut pas être exhaustive (009, Assumptions) ; le système ne prétend pas couvrir tous les allergènes cachés et son périmètre est documenté.
- **Variante sans l'allergène** (« sans gluten », « sans lactose ») : traitée par des exclusions explicites, jamais par une règle générale sur le mot « sans », qui pourrait laisser passer un vrai allergène.
- **Aucun appel réel au modèle dans les tests** : tous les cas sont couverts avec l'interface du modèle simulée (constitution, principe II).

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Quand toutes les recettes d'un essai de génération sont rejetées pour allergène déclaré (aucune recette sûre), le système MUST redemander une génération au modèle en lui transmettant un retour correctif nommant les ingrédients interdits détectés, tant que la limite d'essais n'est pas atteinte, plutôt que de renvoyer immédiatement l'erreur.
- **FR-002**: Le retour correctif MUST se limiter aux ingrédients interdits détectés et à la contrainte alimentaire ; il MUST NOT contenir de donnée personnelle de l'utilisatrice autre que les allergènes déclarés.
- **FR-003**: La détection des ingrédients interdits MUST rester déterministe, côté back, indépendante du modèle ; un retour correctif MUST NOT être considéré comme une garantie : chaque réponse, y compris celle d'une relance, MUST être contrôlée par le détecteur comme la première.
- **FR-004**: Aucune recette contenant un ingrédient interdit MUST être renvoyée à l'interface, même partiellement, à l'issue de n'importe quel nombre d'essais (reprend 009, FR-009).
- **FR-005**: Le nombre total d'appels au modèle pour une demande de génération MUST être borné par une limite configurable, qui couvre ensemble les relances pour réponse invalide et celles pour rejet d'allergène ; la valeur par défaut MUST rester modeste et être précisée au plan.
- **FR-006**: Une demande de génération MUST compter pour une seule génération dans le plafond de générations par période (spec 004), quel que soit le nombre d'essais internes.
- **FR-007**: Quand aucun allergène n'est déclaré, le comportement MUST rester identique à l'existant : aucun retour correctif, aucun essai supplémentaire.
- **FR-008**: Quand la limite d'essais est atteinte sans recette sûre, le système MUST renvoyer l'erreur « génération impossible » existante, sans nouveau code d'erreur. Quand un essai laisse au moins une recette sûre, le système MUST la renvoyer sans relancer le modèle, même si leur nombre est inférieur au nombre attendu (009, FR-016 inchangé).
- **FR-009**: La table de correspondances de la 009 MUST couvrir des produits transformés connus pour contenir un allergène sans le nommer, au minimum « sauce soja » pour le gluten (le blé) ; la liste complète est fixée au plan et relue avant livraison.
- **FR-010**: Pour chaque produit caché, la table MUST rattacher le produit à un ou plusieurs allergènes précis ; la correspondance ne vaut que pour l'allergène visé.
- **FR-011**: La table MUST comporter des exclusions explicites pour les variantes connues sans l'allergène (au minimum « sauce soja sans gluten » pour le gluten) ; une exclusion l'emporte sur une correspondance de synonyme, comme dans la 009 (FR-007), et chaque exclusion est testée cas par cas et relue.
- **FR-012**: Les ingrédients du garde-manger correspondant à un allergène caché MUST suivre le traitement de la 009 : ignorés pour la génération et signalés par un avis (009, FR-011 et FR-015).
- **FR-013**: Cette spec MUST NOT introduire de nouveau code d'erreur ni de modification du contrat de l'API sans entrée préalable dans `contract/CHANGELOG.md` (règle de gel du contrat) ; si aucun changement de contrat n'est nécessaire, elle le constate au plan.
- **FR-014**: Aucun test MUST appeler le vrai modèle de langage ; tous les cas (rattrapage, échec répété, plafond d'essais, allergènes cachés) sont couverts avec l'interface du modèle simulée (constitution, principe II).
- **FR-015**: Le nombre d'essais utilisés par une demande MUST être journalisé côté serveur, sans donnée personnelle, pour que l'équipe puisse suivre le coût réel des garde-fous.

### Key Entities

- **Retour correctif**: message transmis au modèle lors d'une relance, énumérant les ingrédients interdits détectés dans l'essai précédent et rappelant la contrainte ; éphémère, jamais exposé à l'utilisatrice.
- **Limite d'essais**: nombre maximal d'appels au modèle pour une demande, partagé entre toutes les raisons de relance.
- **Produit caché**: ingrédient dont le nom ne contient pas l'allergène mais qui en contient (ex. sauce soja → gluten) ; entrée de la table de correspondances, avec ses exclusions.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Avec un modèle simulé qui renvoie d'abord des recettes interdites puis des recettes sûres après correction, 100 % des demandes d'un jeu de test aboutissent à des recettes sans ingrédient interdit, sans intervention de l'utilisatrice.
- **SC-002**: Dans aucun scénario de test, y compris échec répété du modèle, une recette contenant un ingrédient interdit n'est renvoyée.
- **SC-003**: Pour une demande, le nombre d'appels au modèle ne dépasse jamais la limite configurée, quel que soit le comportement du modèle simulé.
- **SC-004**: Une demande sans allergène déclaré consomme exactement le même nombre d'appels qu'avant cette feature.
- **SC-005**: 100 % des produits cachés de la table sont rejetés pour leur allergène visé dans les tests ; 100 % des exclusions ne sont pas rejetées pour leur allergène visé.
- **SC-006**: Sur le jeu de cas du benchmark (gluten, sauce soja dans le garde-manger), aucune recette renvoyée ne contient de sauce soja, que le modèle l'ait utilisée ou non.

## Assumptions

- La spec 009 est implémentée avant cette feature ou en même temps : celle-ci modifie sa table de correspondances et sa règle de non-relance, mais ne les remplace pas. Cette spec est écrite à partir de l'état de la 009 au 2026-11-26 (spec seule, code non livré).
- Le benchmark cité (spec 011, Tour 3) repose sur 3 essais par cas et sur un détecteur par mots-clés : ses chiffres sont des indices, pas des garanties.
- Le choix du modèle (actuellement `nova-2-lite`) est hors périmètre ; ces garde-fous doivent fonctionner quel que soit le modèle derrière l'interface.
- Aucun juge LLM : le contrôle reste déterministe (constitution, principe III).
- La limite d'essais réutilise le réglage existant de nombre maximal de tentatives de génération (spec 004), sans en créer un second, sauf si le plan en démontre le besoin.
- Les coûts en euros du proxy n'ont pas été vérifiés (benchmark) ; le plafond d'essais est la protection de coût de cette feature.
- L'expérience de l'utilisatrice ne change pas : aucun nouvel écran, aucun nouveau message ; seul le résultat est plus souvent sûr et complet.
