# Phase 0 — Research : garde-manger modifiable avec autocomplétion

Aucun `NEEDS CLARIFICATION` ne subsiste. Les choix ci-dessous portent sur la mise en œuvre ; le
contrat (noms de champs, codes, limites) est déjà figé par la spec 006 et n'est pas rediscuté.
Les décisions marquées « validée » ont été confirmées par l'utilisatrice ; les autres sont des
propositions du plan, à relire à la validation du plan.

## 1. Remise à zéro du jeu de départ à chaque démarrage (FR-018)

- **Decision (validée)** : `data.sql` (déjà exécuté à chaque démarrage via
  `spring.sql.init.mode=always`) commence par `DELETE FROM pantry_ingredient;` puis conserve le
  `MERGE` existant.
- **Rationale** : zéro code Java, réemploie le script existant, et la base fichier H2 persiste
  entre deux démarrages (d'où la nécessité du vidage). Le profil d'allergènes (autre table, spec 009)
  n'est pas touché.
- **Alternatives considered** : `ApplicationRunner` Java (duplique ou oblige à migrer le jeu de
  départ) ; H2 en mémoire (perd aussi le profil d'allergènes, contredit FR-018).
- **Conséquence** : mettre à jour le commentaire d'en-tête de `data.sql` (« idempotent ») et adapter
  `StarterPantrySeedTest`.

## 2. Règle d'unicité des noms (FR-005)

- **Decision** : un normaliseur `IngredientNameNormalizer` (NFD, suppression des diacritiques,
  « œ »/« Œ » → « oe », trim, minuscules) calcule une clé de comparaison. Le service compare la clé
  du nom reçu à celles des ingrédients existants (hors l'ingrédient modifié) avant d'enregistrer.
- **Rationale** : `PantryConsistencyChecker.normalize()` existe mais est privé, retire un « s » final
  et ne gère pas « œ » ; le réutiliser changerait la sémantique de la génération. Comparer en service
  évite de recalculer des clés en SQL (le `MERGE` de `data.sql` ne sait pas normaliser) ; avec
  ~40 à quelques centaines de lignes, le coût est négligeable.
- **Alternatives considered** : colonne `normalized_name` unique (robuste face aux accès concurrents
  mais exige de la calculer dans `data.sql`) ; réutiliser `PantryConsistencyChecker` (sémantique
  différente, voir ci-dessus).
- **Limite assumée** : la contrainte unique en base ne porte que sur le nom exact ; deux requêtes
  concurrentes de noms équivalents mais non identiques pourraient passer. Acceptable (utilisatrice
  unique, bouton désactivé pendant l'envoi, FR-013). À revoir si le projet devient multi-utilisateur.
- **Nom enregistré** : la valeur est enregistrée sans espaces de bord, avec la casse saisie.

## 3. Validation côté back sans nouvelle dépendance (FR-004, FR-009)

- **Decision** : validation manuelle dans `PantryService` (nom non vide après trim, ≤ 100 points de
  code, quantité > 0 ; l'unité est validée par la désérialisation de l'énumération `Unit`). Une
  `InvalidIngredientException` ou une erreur de désérialisation produit un 400 `INVALID_REQUEST`
  générique.
- **Rationale** : `spring-boot-starter-validation` n'est pas installé ; l'ajouter demande un accord
  explicite. Les règles sont trois comparaisons simples.
- **Alternatives considered** : Bean Validation (plus idiomatique mais nouvelle dépendance, à
  proposer plus tard si d'autres validations arrivent).
- **Messages** : le 400 reste générique ; le détail par champ est produit par le front (FR-009).

## 4. Gestion des erreurs HTTP

- **Decision** : un `@RestControllerAdvice` (`PantryExceptionHandler`, package `controller/`) traduit
  `InvalidIngredientException` et `HttpMessageNotReadableException` en 400 `INVALID_REQUEST`,
  `IngredientNotFoundException` en 404 `INGREDIENT_NOT_FOUND`, `DuplicateIngredientException` en 409
  `INGREDIENT_ALREADY_EXISTS`, avec `ApiErrorResponse(code, message)`. Il est limité par **type
  d'exception** (pas par `assignableTypes`, ce qui rendrait le test isolé et le futur contrôleur de
  suggestions plus lourds) : `GenerationController` ne lève aucune de ces exceptions et ne lit
  aucun corps, donc son comportement est inchangé (il construit ses erreurs inline). Conséquence
  assumée : tout futur contrôleur recevant un corps JSON illisible obtient aussi un 400
  `INVALID_REQUEST`, ce qui est conforme au contrat 1.1.0.
- **Rationale** : aucun gestionnaire d'erreurs n'existe ; garder les contrôleurs minces.
- **Identifiant non numérique** dans `{id}` : traité comme introuvable (404), puisque l'`id` du
  contrat est une chaîne opaque.

## 5. Identifiant technique

- **Decision** : `id` exposé en chaîne (`String.valueOf(Long)`), comme le contrat 1.1.0.
  `PantryIngredient` gagne `getId()` ; le tri par défaut actuel (`id`) devient tri d'insertion côté
  serveur, le tri alphabétique restant affiché par le front (FR-015, `Intl.Collator('fr')` existant).
- **Rationale** : l'entité utilise déjà `Long` en `IDENTITY` ; aucun changement de schéma.
- **Mise à jour d'entité** : méthode `update(name, quantity, unit)` plutôt que des setters (entité
  sans setters aujourd'hui ; Effective Java, minimiser la mutabilité).

## 6. Source et filtrage des suggestions (FR-010, FR-012, FR-019)

- **Decision** : fichier `backend/src/main/resources/ingredient-suggestions.txt` (un nom par ligne,
  UTF-8, 150 à 500 noms écrits par l'équipe, sans copie de `ingrds_500.txt`), chargé une fois au
  démarrage par `IngredientSuggestionService`. Filtrage en mémoire avec le même normaliseur que
  l'unicité ; les noms qui **commencent** par la saisie normalisée passent avant ceux qui la
  **contiennent** ; résultat limité à 10 (`maxItems` du contrat) ; saisie sans correspondance =
  liste vide (200).
- **Rationale** : liste curée imposée par FR-019 ; indépendante du garde-manger (FR-012) ; le
  normaliseur partagé garantit que « oeuf », « ŒUFS », « creme » trouvent « Œufs » et « Crème
  fraîche » (US2 scénario 4).
- **Alternatives considered** : filtrage côté front (liste embarquée dans le bundle) — rejeté car le
  contrat 1.1.0 prévoit un endpoint de suggestions ; table SQL — surdimensionné.
- **Seuil de 2 caractères** : appliqué par le front (FR-010) ; le contrat accepte `minLength: 1`,
  le serveur ne durcit pas.

## 7. Autocomplétion accessible côté front (FR-011, FR-016)

- **Decision** : composant « dumb » `ingredient-name-autocomplete` suivant le motif ARIA combobox
  (`role="combobox"`, `aria-expanded`, `aria-controls`, `aria-activedescendant`, liste
  `role="listbox"` d'options `role="option"`, région `aria-live="polite"` annonçant le nombre de
  suggestions). Clavier : flèches haut/bas, Entrée pour choisir, Échap pour fermer. Les entrées
  (`query`, `suggestions`) et sorties (`queryChange`, `suggestionChosen`) sont portées par la page ;
  l'appel HTTP et l'antirebond (~200 ms) vivent dans un service `ingredient-suggestions`.
- **Rationale** : conforme à la règle front du projet (composants sans service injecté) ; pas de
  bibliothèque UI à installer.
- **Alternatives considered** : `<datalist>` natif (zéro code, mais annonce lecteur d'écran et
  rendu inégaux, pas de contrôle du nombre de suggestions) ; bibliothèque Angular Material/CDK
  (installation non autorisée).

## 8. Validation par champ et messages (FR-009, FR-013)

- **Decision** : une fonction pure `validateIngredientForm({name, quantity, unit})` renvoie une
  erreur par champ. Pour les erreurs serveur, on **réutilise** `toApiError` et `messageFor`
  (`core/api/`, spec 010) : on étend `ApiErrorCode` (`core/contract/recipe.models.ts`),
  `API_ERROR_CODES` et `CODED_ERROR_STATUSES` (+400, 404, 409) dans `api-error.ts`, et on ajoute un
  message commun par nouveau code dans `API_ERROR_MESSAGES` (le type `Record<ApiErrorCause, string>`
  l'exige). Un fichier `pantry-error-messages` ne contient que les surcharges propres au
  garde-manger (« Cet ingrédient existe déjà… », « Cet ingrédient n'existe plus… »), passées à
  `messageFor(error, overrides)`.
- **Écritures** : `createApiCall` n'est pas adapté (un seul appel sans paramètre, `run()` ignoré
  pendant un chargement) ; le service d'état garde pour les écritures un signal `SaveStatus`
  (`idle` / `saving` / `error`) qui désactive les boutons (FR-013) et un signal d'erreur
  `ApiError | null`. La saisie est conservée en cas d'échec. Le chargement initial de la liste
  continue d'utiliser `createApiCall`.
- **Affichage des erreurs d'écriture** : message `role="alert"` dans le formulaire ou la ligne ;
  `ErrorMessageComponent` n'est pas utilisé pour cela (il impose un bouton « Réessayer » et sert
  au chargement de la liste).
- **Rationale** : la validation par champ ne doit pas dépendre du serveur (400 générique) ; on évite
  de dupliquer le classement des erreurs déjà fait par la 010.

## 9. Confirmation de suppression (FR-003)

- **Decision** : confirmation **en ligne** dans la ligne de l'ingrédient (boutons « Confirmer » /
  « Annuler » qui remplacent « Supprimer »), pas de boîte de dialogue modale.
- **Rationale** : accessible au clavier sans gestion de focus piégé, aucun composant partagé à créer.
- **Alternatives considered** : `window.confirm` (non testable proprement, pas stylable) ; dialogue
  modal (plus de code d'accessibilité pour le même résultat).

## 10. Suivi de la liste et rafraîchissement (FR-014, FR-015)

- **Decision** : après chaque écriture réussie, le service d'état met à jour son signal local à partir
  de la réponse (ajout, remplacement, retrait) ; sur 404 (ingrédient disparu), il recharge la liste
  depuis le serveur (US3 sc. 5, US4 sc. 4). Le `@for` passe à `track ingredient.id`.
- **Rationale** : le tri `computed()` existant conserve l'ordre alphabétique sans rechargement.

## 11. Dépendances d'ordre et URL d'API

- **Constat** (après rebase sur `origin/main`) : les specs 006 (contrat 1.1.0) et 010 (socle front)
  sont fusionnées. Aucune modification de contrat n'est à faire ; les services front construisent
  leurs URLs avec `API_BASE_URL` + un chemin (`PANTRY_PATH`), la constante `PANTRY_URL` n'existe plus.
- **Decision** : back d'abord (tests de contrôleur appuyés sur les exemples de `contract/examples/`),
  puis front.
- **CORS** : les `@CrossOrigin(origins = "http://localhost:4200")` existants sont par méthode ; les
  nouvelles méthodes (POST, PUT, DELETE, suggestions) reçoivent la même annotation. À vérifier en
  implémentation par un test de requête pré-vol (PUT/DELETE depuis le front).

## 12. Longueur de la saisie envoyée aux suggestions

- **Constat** : le contrat 1.1.0 refuse (400) un `query` de plus de 60 caractères, alors qu'un nom
  d'ingrédient peut en avoir 100.
- **Decision** : le service front `ingredient-suggestions` n'interroge le serveur qu'avec les 60
  premiers caractères de la saisie (et seulement à partir de 2 caractères, FR-010) ; le serveur
  applique le 400 du contrat.
