# Phase 0 Research: Génération de recettes par LLM

## Fournisseur et accès au modèle (Nova Lite, sans AWS)

**Decision**: Accéder à Nova Lite via le proxy LLM interne au projet, hébergé sur AWS App Runner
(`https://g3jnmn4dyf.eu-west-3.awsapprunner.com/v1`, swagger sur `/#/`), derrière une façade
OpenAI-compatible, avec le starter `spring-ai-openai` (Spring AI 2.0.x) configuré sur ce `base-url`
et le modèle `nova-lite`.

**Rationale**: Le cahier des charges (§6) pose Nova Lite comme modèle visé mais exclut AWS comme
mode d'accès direct ; Nova Lite est nativement servi par Amazon Bedrock, qui impose un compte AWS et
la signature SigV4. Le proxy interne (lui-même adossé à OpenRouter côté fournisseur, mutualisé pour
l'équipe) expose Nova Lite derrière une API compatible OpenAI (`/chat/completions`), avec une
authentification par simple clé API — pas de compte AWS ni OpenRouter personnel à créer, pas de SDK
propriétaire. `GET /v1/models` sur ce proxy confirme les modèles actuellement exposés : `nova-micro`,
`nova-lite`, `nova-2-lite`, `nova-pro`, `claude-haiku-4-5-20251001`, ainsi qu'un alias
`all-proxy-models`. Spring AI 2.0 (ligne compatible Spring Boot 4.0/4.1, donc avec le squelette
retenu en 001) fournit un client OpenAI dont le `base-url` est reconfigurable par propriété
(`spring.ai.openai.base-url`), ce qui permet de pointer vers ce proxy sans code spécifique à un
fournisseur. Ce choix satisfait directement FR-003 (interface unique), FR-006 (fournisseur/modèle/
clé configurables hors code) et la contrainte « sans AWS » du cahier des charges (le service AWS App
Runner n'est qu'un point d'entrée HTTP, aucun SDK ni credential AWS côté application).

**Alternatives considered**:
- Amazon Bedrock direct (SDK AWS, `software.amazon.awssdk:bedrockruntime`) : rejeté, exige un
  compte AWS et la gestion de credentials IAM, explicitement écarté par le cahier des charges (§6).
- Un appel HTTP manuel (sans Spring AI) vers le proxy : rejeté, réinventerait ce que
  `spring-ai-openai` fournit déjà (client, retries bas niveau, parsing JSON), contraire au principe
  DRY des consignes globales.
- Compte OpenRouter personnel en accès direct (`https://openrouter.ai/api/v1`) : écarté au profit du
  proxy interne partagé, qui évite à chaque développeur de créer et facturer sa propre clé.
- Nova 2 Lite plutôt que Nova Lite : écarté pour le MVP1, modèle plus récent et plus cher
  (contexte 1M tokens, tarif nettement supérieur) ; Nova Lite reste le choix du cahier des charges,
  à revisiter si besoin via la seule configuration (FR-005).

**Point de vigilance**: les tarifs et la disponibilité exacte des modèles derrière ce proxy évoluent
vite (passerelle tierce, pas l'éditeur du modèle) ; revérifier la disponibilité de `nova-lite` via
`GET /v1/models` au moment de configurer la clé, et prévoir qu'un développeur sans clé travaille
sans accès (US3 de la spec : démarrage normal, génération en « service indisponible »).

## Bibliothèque d'appel au modèle côté Spring Boot

**Decision**: `spring-ai-openai` (Spring AI 2.0.x, compatible Spring Boot 4.0/4.1 et Java 25 déjà
retenus en 001), utilisé uniquement via son `ChatClient` pour obtenir une réponse structurée
(`BeanOutputConverter` / sortie structurée Spring AI mappée sur les DTOs de la feature 002).

**Rationale**: Évite d'écrire un client HTTP et un parseur JSON maison (DRY) ; le support de sortie
structurée de Spring AI limite les réponses mal formées côté prompt (le modèle est guidé vers le
schéma attendu), sans dispenser du contrôle de structure obligatoire côté back (principe III de la
constitution — la sortie structurée du SDK n'est qu'une aide, pas une garantie).

**Alternatives considered**:
- `WebClient` + désérialisation manuelle Jackson : rejeté, duplique ce que Spring AI fait déjà et
  complique le changement de fournisseur (principe II de la constitution).
- Intégration directe du SDK officiel OpenAI (`spring-ai-openai-sdk`, nouveau module Spring AI 2.0) :
  alternative viable et plus proche de l'API OpenAI native, mais moins documentée pour un usage
  « base-url personnalisée » que le starter historique `spring-ai-openai` ; pas de bénéfice net pour
  ce MVP, à reconsidérer si le starter classique pose un problème concret en implémentation.

## Interface d'abstraction du générateur (principe II)

**Decision**: Une interface `RecipeGenerator` (package dédié, ex. `generation.spi`), avec une seule
méthode prenant le garde-manger en entrée et renvoyant soit une liste de recettes candidates
(structure brute, non encore validée), soit un échec technique explicite (timeout, clé refusée,
quota, indisponibilité). Une seule implémentation réelle (`LlmProxyRecipeGenerator`) interroge
Spring AI ; les tests utilisent des mocks Mockito de cette interface (jamais d'implémentation de
test dans le code de production — cf. amendement constitution v2.0.0 : mocks dans les tests, pas de
stub applicatif).

**Rationale**: Répond explicitement à FR-003/FR-004/FR-005 et à l'US5 (changer de modèle sans
toucher au reste). Sépare la couche « j'obtiens une réponse brute du modèle » de la couche
« je valide et je contrôle la cohérence » (principe de responsabilité unique, SOLID) : la
validation de structure et le contrôle garde-manger restent identiques quel que soit le générateur
branché derrière l'interface.

**Alternatives considered**:
- Exposer directement le `ChatClient` Spring AI aux couches métier : rejeté, violerait l'inversion
  de dépendance (consignes globales) et coup lerait le reste du code à Spring AI/OpenAI plutôt qu'à
  une abstraction métier.

## Validation structurelle et nouvelle tentative

**Decision**: Validation par Jakarta Bean Validation (`spring-boot-starter-validation`, déjà
disponible via Spring Boot) sur les DTOs de réponse (recette, ingrédient), complétée par des règles
explicites non exprimables en annotations (ex. « au moins une étape », cohérence de types). La
boucle de nouvelle tentative est un simple compteur borné (3 par défaut, configurable) dans le
service d'orchestration, sans bibliothèque de retry dédiée.

**Rationale**: `spring-boot-starter-validation` est déjà l'outil standard Spring pour ce besoin
(DRY, pas de nouvelle dépendance) ; le nombre de tentatives étant petit et la politique simple
(retry inconditionnel sur réponse invalide, pas de backoff exponentiel requis par la spec), une
boucle explicite reste plus lisible qu'une bibliothèque de résilience (Resilience4j, Spring Retry)
qui ajouterait une abstraction non demandée par la spec (FR-011, FR-012).

**Alternatives considered**:
- Spring Retry / Resilience4j : rejeté pour ce MVP, complexité non justifiée par le besoin (3
  tentatives, pas de backoff ni de circuit breaker demandés) ; à reconsidérer si un jalon ultérieur
  demande des politiques de retry plus riches.
- Validation JSON Schema pure (sans DTOs Java) : rejeté, le contrat (feature 002) sert déjà de
  schéma de référence côté 002 ; dupliquer la validation en JSON Schema côté back ajouterait une
  deuxième source de vérité pour les mêmes règles.

## Contrôle de cohérence garde-manger (ingrédients, quantités, unités)

**Decision**: Comparaison des noms d'ingrédients normalisée (minuscules, sans accents, singulier
naïf par suppression du « s » final) ; conversion d'unités limitée à un petit tableau fixe
(g ↔ kg, ml ↔ l) sur les 7 unités fermées désormais fixées par le contrat 002 gelé (`g`, `kg`,
`ml`, `l`, `tsp`, `tbsp`, `unit`) ; liste courte d'ingrédients de base tolérés hors garde-manger
(eau, sel, poivre, huile) définie en configuration, pas en dur dans le code métier.

**Rationale**: Couvre les edge cases de la spec (« œuf »/« œufs », « Tomate »/« tomates », g vs kg)
sans construire un moteur linguistique disproportionné pour un MVP à jalon 24h ; garder la liste
tolérée en configuration permet de l'ajuster sans redéploiement de code (cohérent avec FR-006 du
même esprit que la configuration fournisseur).

**Alternatives considered**:
- Bibliothèque de stemming/lemmatisation française : rejeté, surdimensionné pour un besoin limité à
  un présent indicatif sur ~40 ingrédients fixes (jeu de départ, feature 003).
- Conversion d'unités généraliste (bibliothèque de type `indriya`/`units-of-measurement`) : rejeté,
  le besoin se limite à deux couples d'unités (masse, volume) déjà fixés par le contrat (feature
  002) ; une bibliothèque complète serait une dépendance disproportionnée.

## Journalisation et secrets

**Decision**: Les tentatives invalides, recettes écartées et erreurs fournisseur sont journalisées
via le logger Spring Boot standard (SLF4J), avec la cause précise (ex. « clé refusée (401) »,
« quota dépassé (429) ») mais sans jamais loguer la clé ni la réponse brute complète du modèle.

**Rationale**: Couvre FR-009 et FR-020 avec l'outillage déjà présent (pas de nouvelle dépendance de
logging). Garde une trace utile au diagnostic (US4) sans risque de fuite de secret.

**Alternatives considered**: Aucune, le besoin ne justifie pas d'outil de journalisation structurée
supplémentaire à ce stade.

## Résolution des inconnues

Aucun `NEEDS CLARIFICATION` ne subsiste dans le Technical Context : le fournisseur (Nova Lite via le
proxy LLM interne AWS App Runner), la bibliothèque d'appel (Spring AI 2.0.x / spring-ai-openai),
l'approche de validation (Bean Validation), de retry (boucle bornée) et de contrôle de cohérence sont
tous tranchés ci-dessus.

**Mise à jour post-vérification du proxy (2026-11-24)** : `GET /v1/models` sur
`https://g3jnmn4dyf.eu-west-3.awsapprunner.com/v1/models` confirme les identifiants de modèle
réellement exposés (`nova-lite`, `nova-2-lite`, `nova-pro`, `nova-micro`,
`claude-haiku-4-5-20251001`, `all-proxy-models`) — à utiliser tels quels pour
`spring.ai.openai.chat.options.model`, sans préfixe `amazon/` ni suffixe de version.

**Mise à jour post-gel du contrat 002 (2026-11-24)** : le contrat d'échange (`contract/openapi.yaml`,
v1.0.0) est désormais figé et mergé sur `main`. Il confirme et précise les hypothèses ci-dessus :
`GET /api/pantry`, `POST /api/recipes/generate`, 1 à 3 recettes par réponse, unités fermées (`g`,
`kg`, `ml`, `l`, `tsp`, `tbsp`, `unit`), et renomme l'erreur provisoirement appelée
`INVALID_MODEL_RESPONSE` en `MODEL_RESPONSE_INVALID` (statuts HTTP 422/502/503). Voir data-model.md
et contracts/ pour le détail aligné. La feature 003 (implémentation réelle de `GET /api/pantry`)
reste non livrée au moment de cette mise à jour : la dépendance restante est documentée dans
tasks.md (T021, T044).
