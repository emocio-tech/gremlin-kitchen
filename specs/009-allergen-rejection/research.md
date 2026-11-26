# Research : Rejet des recettes contenant un allergène déclaré

Aucun `NEEDS CLARIFICATION` restant. Décisions prises pour fixer ce que la spec renvoie « au plan ».

## R1. Erreur du fail-closed (profil illisible)

- **Decision** : `SERVICE_UNAVAILABLE` (503). Choix validé par l'utilisatrice le 2026-11-26.
- **Rationale** : panne technique, retry possible ; `GENERATION_IMPOSSIBLE` signifierait « aucune
  recette sûre ». Aucun nouveau code (contrat gelé).
- **Alternatives** : `GENERATION_IMPOSSIBLE` (trompeur), `MODEL_RESPONSE_INVALID` (faux : le modèle n'est
  pas en cause).

## R2. Format et emplacement de la table de correspondances

- **Decision** : ressource classpath `backend/src/main/resources/allergen-table.txt`, texte brut,
  un groupe par bloc (voir `contracts/allergen-table-format.md`), chargée au démarrage par
  `AllergenTable` ; erreur de démarrage si le fichier est mal formé.
- **Rationale** : même approche que `ingredient-suggestions.txt` (existant) ; relisible en revue,
  diffable, sans dépendance. Un test lit la table réelle, donc la relecture est outillée.
- **Alternatives** : constante Java (moins lisible en revue), JSON/YAML (parseur ou dépendance
  supplémentaire sans bénéfice), table en base (surdimensionné).

## R3. Algorithme de correspondance (mots entiers + exclusions)

- **Decision** :
  1. Normaliser l'ingrédient en **jetons** : `IngredientNameNormalizer.key` (œ→oe, sans accents,
     minuscules) puis découpage sur tout caractère non alphanumérique ; pluriel retiré par jeton
     (`s`/`x` final, jeton de longueur ≥ 4, pour ne pas abîmer « pois », « riz »…).
  2. Un **terme** de la table (un ou plusieurs mots) correspond s'il apparaît comme suite
     **contiguë de jetons** de l'ingrédient (jamais une sous-chaîne : « laitue » ≠ « lait »).
  3. Une **exclusion** (suite de jetons) l'emporte si elle contient l'occurrence du terme trouvée
     **dans la même ingrédient** et uniquement pour le groupe qui la déclare (« beurre de cacahuète »
     exclu pour `lactose`, mais rejeté pour `arachide` car « cacahuete » est un terme d'arachide).
  4. Un ingrédient est rejeté si au moins un terme d'un allergène déclaré correspond hors exclusion.
- **Rationale** : respecte FR-004/005/007 ; déterministe ; testable cas par cas.
- **Réutilisation** : `IngredientNameNormalizer` (existant) est étendu (jetons + pluriel) au lieu de
  réimplémenter la normalisation ; `PantryConsistencyChecker.normalize` (privé, exact-match) reste
  tel quel (hors périmètre ; refactor possible plus tard).
- **Alternatives** : sous-chaînes (faux positifs « laitue »), regex par allergène (illisible,
  fragile), lemmatiseur/NLP (dépendance non autorisée, surdimensionné).

## R4. Allergène déclaré absent de la table

- **Decision** : le nom normalisé (jetons, pluriel retiré) devient lui-même l'unique terme, sans
  exclusion ; un **avis** « Les synonymes de « X » ne sont pas couverts… » est ajouté (FR-006/015b).
- **Rationale** : minimum exigé par la spec, jamais de refus de déclaration.

## R5. Sélection du groupe pour un allergène déclaré

- **Decision** : chaque groupe de la table déclare des **alias de déclaration** (« lactose », « lait »,
  « produits laitiers »… sous forme normalisée) ; un allergène déclaré dont le nom normalisé égale
  un alias active le groupe.
- **Rationale** : « lait » et « lactose » doivent donner le même contrôle (spec : « lait/lactose »).

## R6. Normalisation à la mémorisation du profil

- **Decision** : à l'enregistrement, chaque allergène est « trim », vides/blancs ignorés, forme
  normalisée (casse/accents/pluriel, cf. contrat `Profile`), doublons fusionnés en conservant
  l'ordre de première apparition ; la réponse du PUT renvoie la liste mémorisée. Validation 400
  (`INVALID_REQUEST`) : corps non conforme, liste > 20 éléments, élément > 50 points de code
  Unicode, élément non texte. Les limites sont vérifiées **avant** fusion/nettoyage pour la liste
  brute (≤ 20) et sur chaque élément brut (≤ 50).
- **Rationale** : conforme à `contract/openapi.yaml` (`Profile.description`).
- **Alternatives** : mémoriser tel quel et normaliser à la lecture (le contrat dit « avant mémorisation »).

- **Affichage (décision du 2026-11-26)** : l'écran Profil affiche la liste telle que renvoyée par le
  serveur (forme normalisée, ex. « fruit a coque »), sans libellé d'origine conservé : aucun
  changement de contrat ni de base. L'écran indique que les noms sont enregistrés sous forme
  simplifiée.
- **Pluriel** : seuil et idempotence à tester (un jeton n'est amputé de son `s`/`x` final que s'il
  fait ≥ 5 caractères, de sorte que le résultat garde ≥ 4 caractères : « pois », « noix », « riz »
  restent intacts ; décision d'implémentation T004, 2026-11-26 ; normaliser deux fois donne le même
  résultat sauf pour un jeton finissant par « ss », sans effet sur la table). Un élément brut > 50 points de
  code est refusé même si son `trim` tient en 50 (la limite du contrat porte sur la valeur reçue).

## R6bis. Persistance du profil

- **Decision** : entité `Profile` à ligne unique (id fixe = 1) avec `@ElementCollection` ordonnée
  d'allergènes (table `profile_allergen`), créée par `ddl-auto=update`, absente du `DELETE` de
  `data.sql`. Remplacement en bloc dans une seule transaction (jamais de profil partiel).
- **Rationale** : table séparée du garde-manger (spec Assumptions), évolutive pour les champs du 72h.
- **Alternatives** : fichier JSON (hors stack JPA), une ligne par allergène sans entité parente
  (moins extensible au 72h).

## R7. Profil illisible (fail-closed)

- **Decision** : `ProfileService` lève `ProfileUnreadableException` (échec d'accès aux données ou
  contenu mémorisé incohérent) ; `GenerationService` la capte avant tout appel LLM et renvoie
  `Failure(SERVICE_UNAVAILABLE, message)`. `GET /api/profile` suit le gestionnaire d'erreurs existant.
- **Rationale** : FR-018/SC-008 ; on ne génère jamais sans contrôle fiable.

## R8. Flux de génération

- **Decision** (dans `GenerationService.generate`) :
  1. Lire le garde-manger ; garde-manger vide → comportement actuel.
  2. Lire le profil (fail-closed). Aucun allergène → chemin identique au 24h (aucun avis, aucun filtre),
     garantit FR-010.
  3. `AllergenGuard` : écarter du garde-manger tout ingrédient correspondant (avis FR-011/015a) ;
     si le garde-manger filtré est vide → `GENERATION_IMPOSSIBLE` sans appel LLM.
  4. Appeler `RecipeGenerator.generate(filteredPantry, context)` ; la consigne allergènes est
     ajoutée au prompt (FR-003).
  5. Après validation de structure, **avant** `limit(recipesPerRequest)` : rejeter les recettes
     dont un ingrédient correspond (FR-002/009), puis cohérence garde-manger, puis `limit`.
  6. Liste vide → `GENERATION_IMPOSSIBLE` ; sinon `Success(recipes, notices)` sans relance du modèle
     (FR-016). Avis dédoublonnés, tronqués à 5 (contrat), chacun ≤ 200 points de code.
- **Rationale** : le rejet avant le `limit` évite qu'une recette piégée prenne la place d'une saine.
  Le contrôle s'applique sur les ingrédients de la recette, pas sur les étapes (spec).
- **Question ouverte maîtrisée** : un ingrédient de recette « toléré » (eau, sel…) passe aussi par le
  matcher ; la table ne contient pas ces ingrédients, donc pas d'interférence.

## R9. Format des avis

- **Decision** : phrases en français, ex. « Ingrédient du garde-manger ignoré car il
  correspond à l'allergène déclaré « lactose » : crème fraîche. » et « Les synonymes des allergènes
  « kiwi », « mangue » ne sont pas couverts : seul leur nom exact est contrôlé. »
  Au plus **un avis par cause** : (a) un avis par allergène ayant provoqué l'exclusion
  d'ingrédients du garde-manger ; (b) **un seul avis** regroupant tous les allergènes hors table.
  Priorité si le total dépasse 5 : (b) d'abord, puis (a) par ordre de déclaration ; les avis (a) en
  excès sont fusionnés dans un dernier avis (« et N autres allergènes ont exclu des ingrédients du
  garde-manger »). Aucun avis de sécurité n'est supprimé en silence ; chaque avis ≤ 200 points de
  code, liste d'ingrédients tronquée avec « … ».
- **Rationale** : le front affiche tel quel (FR-017) ; contrat : `notices` ≤ 5 × 200.

## R10. Passage des allergènes au LLM

- **Decision** : `RecipeGenerator.generate(PantryResponse pantry, GenerationContext context)` ;
  `GenerationContext` (record dans `model/`) porte `allergens`. Le prompt utilisateur ajoute une
  consigne explicite d'éviter ces allergènes ET leurs dérivés. Un test unitaire vérifie la
  présence des allergènes dans le prompt construit, sans appel réseau.
- **Rationale** : objet de contexte extensible (envie 008, profil 72h) sans casser les signatures
  à chaque spec.
- **Alternatives** : ajouter un paramètre `List<String>` (conflit probable avec 008).

## R11. Front

- **Decision** :
  - Feature `profile` : `profile-api.service` (HTTP via `API_BASE_URL`, `createApiCall`),
    `profile-state.service` (signaux privés, lecture seule exposée, mutations par méthodes),
    composant `allergen-editor` « dumb », page `profile` qui relie.
  - Feature `recipes` : `recipe-generation-api.service` renvoie `{recipes, notices}` (notices par
    défaut `[]`), l'état expose `notices`, le panneau les affiche via un composant dumb
    `generation-notices` placé à côté des recettes ; aucun espace si vide ; texte non transformé.
  - Types dans `core/contract/` (partagés), pas d'import d'une feature dans l'autre.
- **Rationale** : respecte CLAUDE.md (lazy loading, composants dumb, services à signals).

## R12. Contenu initial de la table (à relire avant livraison)

Groupes : arachide, lactose, gluten, œuf, fruits à coque, poisson, crustacés, soja, sésame.
Contenu complet (termes + exclusions) dans `contracts/allergen-table-format.md`, section
« Contenu initial proposé ». Chaque terme a un test de rejet (SC-002), chaque exclusion un test
dédié (SC-005). Revue humaine des trois développeurs exigée avant livraison.

## R13. Contrat

- **Decision** : aucune modification de `contract/` (profil, `notices` et statuts déjà gelés en
  1.1.0). Si une dérive est découverte à l'implémentation, entrée `contract/CHANGELOG.md` d'abord
  (règle de gel).
