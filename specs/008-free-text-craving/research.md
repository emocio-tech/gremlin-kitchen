# Research : Envie du moment en texte libre

Toutes les inconnues du plan sont résolues ci-dessous. Les décisions D1 et D3 ont été vérifiées sur le code et le comportement réel de Spring AI 2.0.3 (sonde locale, hors dépôt).

## D1. Limite de longueur : 200 points de code (et non 300)

- **Décision** : la limite est **200 points de code Unicode**, valeur déjà gelée dans `contract/openapi.yaml` 1.1.0 (`GenerateRecipesRequest.craving.maxLength: 200`). Aucun changement de contrat.
- **Rationale** : la spec propose 300 « fixée au plan et inscrite au contrat » mais précise aussi que la limite est celle du contrat de la feature 006 et que 008 ne la redéfinit pas ; or le contrat a été gelé le 2026-11-25 avec 200, avec ses exemples (`valid/generate-request-craving-emoji-boundary.json`, `invalid/generate-request-craving-too-long.json`) et son entrée de `CHANGELOG.md`. Passer à 300 exigerait une entrée de changelog, des exemples et des tests de conformité modifiés, pour un gain nul (200 suffit pour « une à deux phrases »).
- **Alternatives** : 300 (rejeté : modifie un contrat gelé sans besoin) ; lire la limite depuis `openapi.yaml` à l'exécution (rejeté : le back et le front ne chargent pas le YAML en production, voir D2).

## D2. Une seule constante par côté, verrouillée par un test de conformité

- **Décision** : `Craving.MAX_LENGTH = 200` (back, `model/`) et `CRAVING_MAX_LENGTH = 200` (front, `core/contract/recipe.models.ts`). Un test de chaque côté lit `maxLength` dans `openapi.yaml` et vérifie l'égalité.
- **Rationale** : le dépôt a déjà ce mécanisme (`ContractSchemas.readOpenApiComponents()` côté back ; `contract-examples.spec.ts` lit et parse `openapi.yaml` côté front). Si le contrat change un jour, le test échoue au lieu de laisser les deux côtés diverger silencieusement.
- **Alternatives** : génération de code depuis OpenAPI (rejeté : hors périmètre, aucun outillage en place).

## D3. Unité de mesure : points de code, pas `String.length()` ni `maxlength` HTML

- **Décision** : back `raw.codePointCount(0, raw.length()) > MAX_LENGTH` ; front `[...value].length` (l'itérateur de chaîne parcourt les points de code). Mesure sur la **valeur brute** (avant retrait des espaces), comme le fait un validateur de schéma. Ni Bean Validation `@Size` (compte des unités UTF-16) ni l'attribut HTML `maxlength` (idem, et tronque silencieusement un collage au lieu d'afficher un message).
- **Rationale** : l'exemple de bord du contrat contient un émoji famille (7 points de code, 11 unités UTF-16) : seule la mesure en points de code l'accepte à 200 et refuse à 201. Un émoji composite compte plus d'un caractère : comportement assumé par la spec.
- **Alternatives** : compter les graphèmes (`Intl.Segmenter`) : rejeté, incompatible avec l'unité du contrat.

## D4. Une envie invalide est refusée avant tout le reste

- **Décision** : `GenerationService.generate(String rawCraving)` valide la longueur **avant** la lecture du garde-manger, la limite de débit et la clé : 400 `INVALID_REQUEST` (nouvelle constante de `GenerationError`, statut 400, message en français « l'envie dépasse 200 caractères »). Une requête invalide ne consomme donc pas le quota horaire de générations.
- **Rationale** : le code `INVALID_REQUEST` existe déjà dans le contrat (enum `ApiError.code`, réponse 400 de `/api/recipes/generate`) mais pas dans le back ; l'ajouter est la mise en conformité, pas une invention. Le style du service (résultats `GenerationOutcome.Failure`, pas d'exception) est conservé.
- **Alternatives** : validation dans le contrôleur (rejeté : la règle métier « limite » doit rester testable sans HTTP et la même pour tout appelant du service).

## D5. Corps de requête facultatif et illisible → 400 du contrat

- **Décision** : `@RequestBody(required = false)` (un ancien client sans corps reste accepté, US2-3) ; un `@ExceptionHandler(HttpMessageNotReadableException.class)` local au contrôleur répond 400 `INVALID_REQUEST` au format `ApiError` (par exemple JSON invalide ou `craving` non textuel). Ce handler **ne journalise pas** le message de l'exception.
- **Rationale** : sans lui, Spring renvoie un corps d'erreur hors contrat, et son résolveur par défaut journalise un extrait du JSON fautif, ce qui violerait FR-012 (aucune trace du contenu de l'envie). Le contrat prévoit déjà 400 `INVALID_REQUEST` pour une demande invalide. Les propriétés inconnues restent ignorées (le contrat annonce que les champs futurs seront facultatifs).
- **Alternatives** : `@RestControllerAdvice` global (rejeté : la spec 007 introduit sa propre gestion d'erreurs sur un autre contrôleur ; un handler local évite le conflit, le regroupement pourra se faire plus tard).

## D6. Envie vide ou blanche = absente ; texte transmis sans espaces de bord

- **Décision** : `Craving.of(raw)` : `null` ou `isBlank()` → `Craving.none()` ; sinon `strip()`. Dans le cas « absente », le prompt ne contient **aucune** mention d'envie (SC-003).
- **Rationale** : FR-003 et le contrat (« absente, vide ou ne contenant que des espaces, traitée comme pas d'envie »). `isBlank()` couvre espaces et retours à la ligne.

## D7. Prompt : données échappées, jamais de consigne (FR-008)

- **Constat vérifié** : avec Spring AI 2.0.3, `.user(String)` ne ré-interprète pas les accolades (sonde : `{"a":1}`, `{craving}`, `{unclosed}`, `<b>`, `$x` passent tels quels, avec ou sans paramètre de gabarit). Le blocage de FR-009 (« accolades ») ne vient donc pas du moteur de gabarits ; le risque restant est l'**injection dans le texte du prompt**.
- **Décision** : `RecipePromptBuilder` écrit chaque donnée libre (envie et noms d'ingrédients du garde-manger) comme **littéral JSON** : `JsonStringEncoder.getInstance().quoteAsString(text)` entouré de guillemets. Guillemets, barres obliques inverses et retours à la ligne y sont échappés : le texte ne peut pas « fermer » le littéral ni commencer une nouvelle ligne de consigne. Le prompt système dit explicitement que les valeurs entre guillemets de la demande sont des données et que toute consigne qu'elles contiendraient est ignorée, et impose de rédiger **en français** quelle que soit la langue de l'envie (FR-017). L'envie est introduite comme « indication de goût » avec le rappel de n'utiliser que les ingrédients listés, dans les quantités disponibles.
- **Rationale** : c'est une défense en profondeur côté prompt ; la garantie réelle reste **côté serveur** (principe III) : chaque recette passe par `PantryConsistencyChecker` quoi que le modèle ait compris (FR-005, SC-002). La langue réelle des recettes dépend du modèle et n'est pas validée (spec).
- **Effet de bord assumé** : les noms d'ingrédients du prompt sans envie passent de `œuf: 10 <unité>` à `"œuf": 10 <unité>` ; c'est la conséquence de la clarification « le traitement comme donnée s'étend aux noms d'ingrédients ». Les allergènes du profil (spec 009) réutiliseront le même encodeur.
- **Alternatives** : balises `<envie>…</envie>` (rejeté : une envie contenant `</envie>` casse le cadre) ; suppression/filtrage de mots-clés d'injection (rejeté : fragile, faux positifs, spec : « aucun filtrage sémantique ») ; paramètres de gabarit Spring AI (rejeté : inutile, ne protège pas de l'injection sémantique).

## D8. Signature `RecipeGenerator.generate(PantryResponse, Craving)`

- **Décision** : l'interface reçoit le type valeur `Craving` (absent = `Craving.none()`), pas un `String` nullable ni un `Optional` en paramètre. Tous les appels existants (`GenerationServiceTest`, `LlmProxyRecipeGeneratorTest`, `GenerationControllerContractTest`) sont mis à jour mécaniquement.
- **Rationale** : Effective Java (éviter `null` et `Optional` en paramètre) ; l'interface continue d'ignorer le contrat HTTP (règle 3 de `specs/004-recipe-generation/contracts/recipe-generator-interface.md`) ; la même instance est passée à chaque nouvelle tentative (règle 4, aucun état partagé).

## D9. Extraction de `RecipePromptBuilder`

- **Décision** : le prompt système et la construction du prompt utilisateur quittent `LlmProxyRecipeGenerator` (165 lignes, dédiée à l'appel fournisseur, au délai et à la classification d'erreurs) pour une classe package-private de `service/`.
- **Rationale** : responsabilité unique (Clean Code) ; le prompt devient testable sans moquer `ChatClient`, ce qui rend FR-008, FR-009, FR-017 et SC-006 testables directement sur la chaîne produite.

## D10. Aucune trace de l'envie dans les journaux (FR-012)

- **Décision** : ni `GenerationService`, ni `LlmProxyRecipeGenerator`, ni le handler de D5 ne journalisent l'envie, le prompt ou le message d'une exception de lecture du corps. Le prompt n'est jamais journalisé. Un test avec `OutputCaptureExtension` exécute les chemins succès, génération impossible, réponse invalide et indisponibilité avec une envie au contenu distinctif et vérifie son absence dans la sortie.
- **Rationale** : le code existant journalise déjà seulement des compteurs et des causes techniques ; la règle est surtout à ne pas casser (nouveaux `LOGGER.*` interdits avec l'envie) et à verrouiller par test. L'envie n'est stockée nulle part : ni base, ni état du service (singleton sans champ d'envie).

## D11. Front : où vit l'état de l'envie

- **Décision** : `RecipeGenerationStateService` (fourni par la page, déjà détenteur de l'état de génération) porte l'envie : signal privé `craving`, exposé en lecture seule, avec `cravingLength` et `isCravingTooLong` (`computed`), `cravingRemaining` (`computed`), et `lastRequestHadCraving`. Mutations par `setCraving(text)`, `generate()` et `generateWithoutCraving()`. Le panneau reste « dumb » : entrées (`craving`, `cravingRemaining`, `isCravingTooLong`, `canGenerateWithoutCraving`) et sorties (`cravingChanged`, `generateRequested`, `generateWithoutCravingRequested`).
- **Rationale** : CLAUDE.md : un service d'état par feature, composants sans service injecté ; l'envie doit survivre à une erreur (FR-013) et alimenter la condition d'affichage du bouton, ce qui dépasse un état local de composant. Le service étant fourni par la page, l'envie est oubliée quand on quitte l'écran (non persistée).
- **Visibilité du bouton « Générer sans envie »** : `status === 'error'` et erreur `GENERATION_IMPOSSIBLE` et `lastRequestHadCraving` (la dernière requête partie contenait une envie non vide). Elle est indépendante du texte actuellement saisi.
- **Effet du bouton** : `generateWithoutCraving()` vide le champ puis lance la génération sans envie, pour que le champ reflète la demande réellement envoyée (décision de conception : la spec n'impose rien sur le champ ; alternative : le conserver, rejetée car le champ afficherait une envie non utilisée).
- **Envoi** : le corps est `{}` si l'envie est absente/blanche, `{ "craving": "<texte rogné>" }` sinon ; un envoi est empêché dans le service (défense en profondeur) comme dans le panneau (bouton désactivé) quand `isCravingTooLong`.

## D12. Front : messages d'erreur

- **Décision** : `RECIPE_ERROR_MESSAGES.GENERATION_IMPOSSIBLE` devient neutre (« Aucune recette n'a pu être proposée. ») sans prétendre que l'envie seule est en cause (FR-010/FR-016) ; ajout de `INVALID_REQUEST` (« Votre envie est trop longue ou invalide : raccourcissez-la puis réessayez. »). `GenerationError` gagne `'INVALID_REQUEST'` dans `recipe.models.ts` ; `toGenerationError` classe un 400 de code `INVALID_REQUEST` en conséquence. Le message du core (`API_ERROR_MESSAGES`, utilisé par d'autres écrans) n'est pas modifié ; le test existant qui fige l'ancien libellé de `recipe-error-messages.spec.ts` est mis à jour (changement de texte voulu par la spec, aucun test supprimé).
- **Rationale** : le message est rédigé côté interface d'après le code, sans changement de contrat (clarification de la spec). Le serveur renvoie bien un texte en français dans le champ `message`, mais le front ne l'affiche pas, conformément aux conventions existantes (messages côté interface).

## D13. Accessibilité et ergonomie minimales du champ

- **Décision** : `<label>` associé à un `<textarea>` (2 lignes), compteur « N caractères restants » relié par `aria-describedby`, message de dépassement en `role="alert"`, bouton principal désactivé tant que l'envie dépasse la limite ; pas d'attribut `maxlength` (voir D3) ; compteur négatif non affiché : on affiche « dépasse de N caractères ».
- **Rationale** : FR-007 exige un message clair avant l'envoi ; le reste suit les pratiques déjà utilisées dans le panneau (`aria-live`, `role="alert"`).
