# Phase 0 — Research : contrat 1.1.0 (jalon 48h)

Toutes les inconnues de la spec sont des choix de valeurs ou de noms de champs laissés au plan
(spec.md, Assumptions). Il n'y a pas de dépendance technique ou de bibliothèque à évaluer : cette
feature ne modifie que `contract/` (OpenAPI, README, CHANGELOG, exemples, manifeste), sans code
applicatif.

## Noms de champs nouveaux

- **Decision** : l'envie du moment est portée par un champ `craving` (texte libre, facultatif) dans
  `GenerateRecipesRequest`.
  **Rationale** : nom court, anglais, sans ambiguïté avec `Recipe` ou `Ingredient` existants ;
  évite un faux-ami avec « desire »/« wish » qui prêterait à confusion avec un vœu générique.
  **Alternatives considered** : `wish` (trop générique), `desiredDish` (suppose un plat précis, plus
  restrictif que « envie » qui peut être un ingrédient ou une ambiance).
- **Decision** : la ressource profil est `Profile` (`GET`/`PUT /api/profile`), avec un seul champ au
  48h : `allergens: string[]`.
  **Rationale** : conforme à la clarification de spec.md (ressource unique, même nom qu'au 72h).
  **Alternatives considered** : `AllergenProfile` (renommage à prévoir au 72h, violerait FR-012 qui
  exige de ne pas renommer l'existant).
- **Decision** : les avis facultatifs de la réponse de génération sont portés par un champ
  `notices: string[]` dans `GenerateRecipesResponse`.
  **Rationale** : pluriel cohérent avec `recipes`/`steps`, type simple (chaîne lisible) suffisant
  puisque FR-022 ne demande qu'un message affichable tel quel, pas de structure (code, sévérité…).
  **Alternatives considered** : `warnings` (connotation d'erreur, alors que l'avis n'empêche pas le
  succès), objet structuré `{code, message}` (surdimensionné : rien dans FR-022 ni les scénarios
  n'exige que l'interface distingue des types d'avis).
- **Decision** : l'identifiant technique de l'ingrédient est `id: string` (facultatif dans le
  schéma de lecture, toujours renvoyé en pratique par le serveur).
  **Rationale** : imposé par la clarification de spec.md ; `string` plutôt que `integer` pour ne pas
  présumer de la stratégie de génération d'identifiants côté serveur (feature 007).
- **Decision** : la suggestion d'autocomplétion est une chaîne simple (le nom), portée par
  `GET /api/pantry/ingredients/suggestions?query=...` → `{ suggestions: string[] }`.
  **Rationale** : conforme à la clarification « le nom seul » (FR-017) ; pas de ressource dédiée car
  la suggestion n'est pas persistée ni manipulée par l'interface au-delà de l'affichage.

## Limites chiffrées (points de code Unicode)

Valeurs raisonnables fixées au plan, sans durcissement d'une règle 1.0.0 existante (FR-003) :
toutes les limites ci-dessous s'appliquent à des champs ou schémas nouveaux en 1.1.0.

- **Decision** : `craving` — `maxLength: 200`.
  **Rationale** : une envie du moment est une phrase courte (« je veux un gâteau »), 200 points de
  code laissent de la marge sans permettre un texte-fleuve transmis tel quel au LLM.
  **Alternatives considered** : 500 (jugé disproportionné pour une « envie du moment ») ; 50 (trop
  court pour une phrase complète avec quelques mots de contexte).
- **Decision** : `allergens` — `maxItems: 20`, chaque élément `maxLength: 50`.
  **Rationale** : au-delà de 20 allergènes déclarés le profil n'est plus réaliste pour un seul foyer
  (cahier des charges) ; 50 points de code couvrent les noms d'allergènes composés les plus longs
  (« crustacés et mollusques », etc.) avec marge.
  **Alternatives considered** : liste illimitée (rejetée par FR-012, qui exige une limite
  documentée) ; 10 éléments (jugé trop restrictif face à des régimes cumulant plusieurs allergies).
- **Decision** : nom d'ingrédient dans les schémas d'écriture du CRUD (`IngredientCreateRequest`,
  `IngredientUpdateRequest`) — `maxLength: 100`. Ce maximum ne s'applique qu'aux nouveaux schémas de
  demande ; `Ingredient` (schéma de lecture, 1.0.0) garde `minLength: 1` sans maximum, donc aucune
  règle 1.0.0 n'est durcie.
  **Rationale** : aligné sur les noms composés les plus longs de la liste curée (spec 007), avec
  marge confortable.
- **Decision** : `query` de l'autocomplétion — `minLength: 1`, `maxLength: 60` ; réponse
  `suggestions` — `maxItems: 10`.
  **Rationale** : une saisie partielle d'ingrédient ne dépasse pas quelques mots ; 10 suggestions est
  un maximum usuel d'UI pour une liste déroulante sans pagination.
- **Decision** : `notices` — `maxItems: 5`, chaque élément `maxLength: 200`.
  **Rationale** : un avis par cause plausible (ingrédient ignoré, allergène non couvert) ; 5 couvre
  largement le nombre de garde-mangers réalistes sans borne artificielle trop basse.

## Codes d'erreur nouveaux

- **Decision** : `INVALID_REQUEST` (400, générique, FR-020/FR-025 du README à mettre à jour),
  `INGREDIENT_NOT_FOUND` (404), `INGREDIENT_ALREADY_EXISTS` (409).
  **Rationale** : même style que les trois codes existants (`GENERATION_IMPOSSIBLE`,
  `MODEL_RESPONSE_INVALID`, `SERVICE_UNAVAILABLE`) : majuscules, snake-case par underscore, un nom
  qui décrit la cause sans détail technique.
  **Alternatives considered** : un code par champ invalide (rejeté par la clarification de spec.md :
  un 400 générique {code, message}, le détail par champ étant une validation front hors contrat).

## Comportement des champs inconnus

- **Decision** : un champ inconnu dans une demande (génération, garde-manger, profil) est ignoré par
  le serveur, comme c'est déjà le cas pour les réponses en 1.0.0 (`info.description`).
  **Rationale** : cohérence avec la règle 1.0.0 existante et avec FR-004 ; évite qu'un futur champ
  optionnel envoyé par un client plus récent casse un serveur plus ancien pendant la transition.

## Documentation à synchroniser

- **Decision** : `contract/README.md` reçoit une section par bloc (CRUD garde-manger, profil,
  envie, autocomplétion, avis) suivant la structure déjà en place pour le MVP1, plus une mention
  explicite du périmètre 48h du profil (FR-021).
  **Rationale** : garder un point d'entrée humain unique, cohérent avec `openapi.yaml`.
