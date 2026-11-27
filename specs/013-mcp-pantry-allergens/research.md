# Research: Serveur MCP garde-manger et allergènes

## D1 — Où héberger le serveur MCP ?

- **Decision**: module Maven séparé `mcp-server/` à la racine, qui appelle l'API REST du back.
- **Rationale**: respecte « réutilise les API existantes » (spec) et le gel du contrat ; aucune duplication des règles de validation/unicité (FR-009) ; n'ajoute rien dans les couches MVC du back ; le transport stdio exige un processus qui contrôle stdout, incompatible avec le serveur web du back.
- **Alternatives**: (a) outils MCP dans le back, appelant directement les services : plus rapide mais couple MCP/back, impose HTTP-SSE et ajoute des classes hors règle de couches ; (b) outils dans le back + transport HTTP : nécessite que l'agent supporte le MCP HTTP, et mêle deux préoccupations.

## D2 — Technologie du serveur

- **Decision**: Java 25 + Spring Boot 4.1.3 + Spring AI 2.0.3 (starter de serveur MCP, outils déclarés par annotations).
- **Rationale**: stack du projet, `spring-ai-bom` déjà géré dans `backend/pom.xml`, conventions Java connues de l'équipe.
- **Alternatives**: SDK MCP Java seul (plus de code d'amorçage) ; SDK TypeScript (nouvelle chaîne d'outils, hors conventions du projet).
- **À confirmer à l'implémentation**: nom exact de l'artefact starter MCP serveur dans Spring AI 2.0.3 et mode stdio (bannière et logs désactivés sur stdout).

## D3 — Transport

- **Decision**: stdio (l'agent lance le processus).
- **Rationale**: standard pour Claude Code/Desktop en local, aucune exposition réseau (FR-015), aucune authentification à gérer.
- **Alternatives**: HTTP streamable : utile à distance, hors périmètre.

## D4 — Allergènes : ajouter / retirer

- **Decision**: l'API de profil n'a que GET et PUT (remplacement). Ajout = GET puis PUT de la liste + nouvel élément ; retrait = GET puis PUT de la liste sans l'élément. La comparaison pour trouver l'élément à retirer ignore casse, accents et pluriel (règles de normalisation du back).
- **Rationale**: aucun changement de contrat (FR-018). Le back normalise et fusionne les doublons (contrat `Profile`).
- **Risque accepté**: course lecture-puis-écriture si l'interface modifie le profil en même temps ; usage mono-utilisateur local, jugé négligeable.
- **Alternatives**: ajouter `POST/DELETE /api/profile/allergens` au contrat : plus propre et atomique mais rouvre le contrat gelé (entrée `CHANGELOG.md` + modifications back/front) — proposé comme évolution ultérieure.
- **Conclusion (T014, vérifiée dans le code du back, spec 009)**: la normalisation vit uniquement dans le back, `service/IngredientNameNormalizer` (`tokens`), appelée par `ProfileService.replaceProfile`. Règle : minuscules sans accents (ligature œ → oe), coupure sur tout caractère non alphanumérique, retrait d'un `s`/`x` final par mot si le mot garde au moins 4 caractères, mots rejoints par un espace. `GET /api/profile` renvoie déjà les allergènes sous cette forme normalisée. Le module ne l'expose pas : `AllergenTools` en reproduit une copie minimale, uniquement pour comparer l'élément à retirer avec la liste normalisée renvoyée par le back (sans la considérer comme une règle de validation ; le back reste maître de la normalisation, des doublons et des limites à l'ajout). Risque : si le back change cette règle, la comparaison au retrait doit être mise à jour (un retrait raté donne « allergène absent », sans effet destructeur).

## D5 — Désignation des ingrédients

- **Decision**: modification/suppression par `id` (champ renvoyé par le back, spec 006/007). L'outil de modification accepte aussi les champs partiels côté outil : l'outil relit l'ingrédient puis envoie un `PUT` complet.
- **Rationale**: l'agent travaille mieux avec des paramètres optionnels (« change la quantité ») ; le contrat exige `name`, `quantity`, `unit` sur `PUT`.
- **Alternatives**: exiger les trois champs à chaque modification : plus de risques d'erreurs de l'agent.

## D6 — Traduction des erreurs

- **Decision**: chaque réponse d'erreur `ApiError` (`INVALID_REQUEST`, `INGREDIENT_NOT_FOUND`, `INGREDIENT_ALREADY_EXISTS`) et chaque échec de connexion devient un message français signalé comme erreur d'outil MCP, avec la cause et la correction possible (ex. liste des unités valides). Aucun détail technique interne.
- **Rationale**: FR-012, SC-004.

## D7 — Tests

- **Decision**: tests unitaires des outils avec un back HTTP simulé ; un test d'intégration du protocole MCP (liste des outils + un appel). Pas de LLM réel (principe II).
- **Alternatives**: tests contre un vrai back démarré : plus lents et dépendants de l'état H2 ; réservés à la validation manuelle du quickstart.
