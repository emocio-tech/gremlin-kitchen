# Recherche (Phase 0) : socle front et navigation

Aucun `NEEDS CLARIFICATION` ne subsiste dans le contexte technique : la stack est celle du dépôt (Angular 22, signals, Vitest via `ng test`). Les points ci-dessous sont les décisions de conception à figer avant la conception détaillée. Les constats sur l'existant viennent de `frontend/src/app/`.

## État de l'existant (constats)

- `app.routes.ts` : routes plates `pantry`, `health`, redirection `''` → `pantry` ; `app.html` ne contient que `<router-outlet />`.
- Adresse en dur dans 3 services : `PANTRY_URL` (`pantry-api.service.ts`), `HEALTH_CHECK_URL` (`health-api.service.ts`), `GENERATE_RECIPES_URL` (`recipe-generation-api.service.ts`). Les specs de ces services importent ces constantes.
- Aucun dossier `environments/` ni `fileReplacements` dans `angular.json` (la config de build par défaut est `production`).
- Le panneau de génération (005) est monté dans `PantryComponent`, qui fournit `RecipeGenerationApiService` / `RecipeGenerationStateService` et dérive `pantryAvailability` de `PantryStateService`.
- `PantryStateService` est `providedIn: 'root'` et charge **une seule fois** à sa création.
- `HealthApiService` ne propage jamais d'erreur (`catchError` → `'down'`) ; `PantryApiService` propage l'erreur brute ; `RecipeGenerationApiService` mappe déjà vers `GenerationError` (4 valeurs) avec ses propres messages (`recipe-error-messages.ts`).
- `core/contract/recipe.models.ts` importe `Unit` depuis `features/pantry/` (dépendance `core` → feature préexistante, hors périmètre).

## D1 — Adresse de l'API : jeton d'injection alimenté par `environments/`

- **Décision** : `src/environments/environment.ts` (valeur par défaut, `apiBaseUrl: 'http://localhost:8080'`) et `environment.production.ts`, remplacés au build par `fileReplacements` (configuration `production`). Un `InjectionToken<string>` `API_BASE_URL` (dans `core/config/`) a pour fabrique la valeur de l'environnement ; les services construisent `` `${inject(API_BASE_URL)}/api/...` ``. Les constantes `*_URL` deviennent des chemins `*_PATH` (`/api/pantry`…).
- **Pourquoi** : un seul endroit de configuration par environnement (FR-010), et les tests surchargent l'adresse par simple `provide: API_BASE_URL` sans toucher aux features (FR-012). Sans surcharge, la valeur par défaut `http://localhost:8080` rend les URL des tests existants identiques.
- **Écart connu** : les deux fichiers d'environnement ont la même valeur aujourd'hui (exécution locale uniquement, aucun déploiement). Ils existent pour que le point de changement soit en place (SC-003), pas pour une cible précise.
- **Alternatives écartées** : proxy `ng serve` (`proxy.conf.json`, URL relatives) — ne couvre pas les « autres postes » ni les tests et change le comportement actuel ; fichier `config.json` chargé au démarrage — asynchrone, plus de pièces pour un besoin local.
- **Adresse absente ou invalide (cas limite spec)** : pas de validation au démarrage ; l'appel échoue et est classé « injoignable » (D3). Aucune valeur par défaut cachée dans les features.

## D2 — Gestion partagée de l'état d'un appel : fonction fabrique de signals dans `core/api/`

- **Décision** : `createApiCall<T>(source: () => Observable<T>)` (dans `core/api/`), non injectable, instanciée par le service d'état de chaque feature. Elle expose en lecture seule `status` (`'idle' | 'loading' | 'success' | 'error'`), `data`, `error` (`ApiError | null`) et les méthodes `run()` / `retry()`. `run()` efface l'erreur avant de relancer (FR-015) et ignore un appel déjà en cours. L'abonnement est lié à la destruction du contexte d'injection.
- **Pourquoi** : le projet interdit l'état partagé entre features et impose un service d'état par feature (CLAUDE.md) ; un helper pur mutualise le mécanisme sans créer d'état global ni de logique métier (FR-018).
- **Alternatives écartées** : service `root` unique d'état d'appels — état partagé, interdit ; classe de base héritée — couplage par héritage, moins testable.
- **Périmètre d'adoption** : `PantryStateService` adopte `createApiCall` (FR-017). Les statuts historiques `PantryStatus` (`'loading' | 'loaded' | 'error'`) restent exposés tels quels par le service pour ne pas modifier les tests ni le comportement visible. `RecipeGenerationStateService` et `RecipeGenerationApiService` **ne sont pas** migrés : la spec impose zéro changement de comportement de 005 (FR-019) et son mappage d'erreurs est spécifique à la feature (FR-018). `HealthStateService` n'est pas migré (état à 3 valeurs, `catchError` volontaire, hors périmètre FR-017).

## D3 — Classement et messages d'erreur : `core/api/`

- **Décision** : `toApiError(error: unknown): ApiError` classe une erreur d'appel en `{ kind, code? }` avec `kind` parmi `CONTRACT` (HTTP portant un `code` connu du contrat avec un statut cohérent 422/502/503), `UNREACHABLE` (statut 0, erreur réseau), `TIMEOUT` (`TimeoutError` de rxjs), `UNEXPECTED` (autre statut, corps non conforme, code inconnu). Un fichier de messages (`api-error-messages.ts`) associe à chaque cause un message français sans détail technique : trois messages pour les codes du contrat (reprise de la logique 005, mêmes textes), « service indisponible » (injoignable), « délai dépassé », et un message générique. Une feature peut fournir son propre message pour une cause ; à défaut, le message commun s'applique (FR-018).
- **Écart `message` du contrat vs formulation de `contract/README.md`** (point à lever au plan, cf. spec) : `contract/README.md` dit que l'interface « affiche `message` », alors que la spec acte que **le front rédige le message d'après le `code`**. **Décision** : le front ignore le champ `message` pour l'affichage (il reste informatif, utile au débogage) ; aucune modification de `contract/` (FR-025, règle de gel). L'écart de formulation du README est signalé dans `tasks.md` comme point de suivi à traiter par la spec 006 (qui touche déjà le contrat), pas ici.
- **Garde-manger** : `GET /api/pantry` ne renvoie aucune erreur à code au contrat 1.0.0 ; ses échecs sont donc `UNREACHABLE`, `TIMEOUT` ou `UNEXPECTED`. Pour respecter « comportement visible identique » (FR-017), la page garde-manger continue d'afficher son message actuel « Impossible de charger votre garde-manger. » quelle que soit la cause : c'est le message propre à la feature, fourni selon la règle ci-dessus.

## D4 — Éléments d'interface partagés dans `shared/`

- **Décision** : deux composants « dumb » sans service injecté : `LoadingIndicatorComponent` (`role="status"`, libellé en entrée) et `ErrorMessageComponent` (`role="alert"`, message en entrée, sortie `retry`, bouton « Réessayer »). Ils reprennent le balisage actuel du garde-manger pour ne pas changer son rendu.
- **Alternative écartée** : garder le balisage dupliqué dans chaque page — c'est ce que FR-013 / FR-015 veulent éviter pour 007, 008, 009.

## D5 — Coque et navigation

- **Décision** : `ShellComponent` dans `core/layout/shell/` (chargée une seule fois, routée comme route parente `''` eager car c'est le point d'entrée, jamais importée ailleurs). Elle contient `<header>` (nom de l'application), `<nav aria-label="Navigation principale">` avec trois `routerLink` + `routerLinkActive` (+ `ariaCurrentWhenActive="page"`), et la zone `<router-outlet />`. Les pages gardent leur `<main>` actuel (pas de `<main>` imbriqué dans la coque).
- **Destinations** : liste constante `DESTINATIONS` (`{ label, path }`) dans `core/layout/`, source unique pour la navigation.
- **Routes** : parent `''` (ShellComponent) avec enfants `pantry`, `profile`, `recipes`, `health`, `''` → `pantry`, `**` → page introuvable. Chaque enfant est chargé à la demande (`loadComponent` / `loadChildren`) ; la route `recipes` utilise `loadChildren` (fichier de routes de la feature) car elle porte des providers de feature.
- **Adresses** : `/pantry`, `/profile`, `/recipes`, `/health` (existante, conservée). Les libellés visibles restent en français ; les chemins d'URL sont des identifiants (anglais), conformément à la convention de nommage.
- **Rechargement sur adresse profonde (FR-007)** : le serveur de développement d'Angular renvoie déjà `index.html` pour les routes (comportement `ng serve`), à vérifier dans le quickstart ; aucune stratégie de `useHash` n'est nécessaire.
- **Page introuvable** : composant dans `features/not-found/pages/not-found/` (chargé à la demande), lien de retour vers `/pantry`. Placé en feature plutôt qu'en `shared/` car c'est un écran routable, pas un élément réutilisable.
- **Profil** : `features/profile/pages/profile/` avec un message d'attente en français, prêt à être rempli par 009.
- **Alternative écartée** : un `ShellComponent` dans `shared/` — `shared/` est réservé aux éléments réutilisables par plusieurs features ; la coque est unique et transverse, donc `core/`.

## D6 — Échec de chargement d'une destination à la demande (FR-009)

- **Décision** : `provideRouter(routes, withNavigationErrorHandler(...))` enregistre l'échec de navigation (cause + adresse visée) dans un service `NavigationErrorService` (`core/layout/`, `root`, état à signals). `ShellComponent` affiche `ErrorMessageComponent` à la place de la zone de contenu quand une erreur est présente ; « Réessayer » relance la navigation vers l'adresse mémorisée et l'erreur est effacée au prochain `NavigationStart`/réussite. L'en-tête et la navigation restent affichés.
- **À vérifier à l'implémentation** : le comportement exact de `withNavigationErrorHandler` en Angular 22 (retour du handler, effet sur l'URL courante) ; un test simule un `loadComponent` qui rejette. Si l'API diffère, l'abonnement aux événements `NavigationError` du `Router` est la solution de repli équivalente.

## D7 — Écran « Recettes » : relecture du garde-manger à chaque ouverture

- **Décision** : `features/recipes/pages/recipes/recipes.component.ts` (routable) fournit **au niveau du composant** (`providers: [...]`) `RecipeGenerationApiService`, `RecipeGenerationStateService` et un nouveau `RecipesPantryService` (`features/recipes/services/recipes-pantry/`) qui lit `GET /api/pantry` via `HttpClient` et `API_BASE_URL`, avec `createApiCall`. Fournis au niveau du composant, ils sont recréés à chaque ouverture de l'écran et détruits à sa fermeture : la relecture à chaque ouverture (FR-026) découle du cycle de vie, sans état partagé ni import de la feature garde-manger.
- **Pourquoi pas des providers de route** : ils vivent aussi longtemps que l'application après la première activation ; le garde-manger ne serait pas relu (violerait FR-026).
- **Pourquoi pas `PantryStateService` de la feature pantry** : import d'une feature dans une autre (FR-023, FR-026) ; il charge en plus une seule fois.
- **Type local** : la feature recettes n'a besoin que de savoir si le garde-manger est vide ; elle déclare un type minimal local (`{ ingredients: readonly unknown[] }`) plutôt que d'importer `PantryResponse` de `features/pantry/`.
- **Dérivation** : le `PantryAvailability` (`'loading' | 'ready' | 'empty' | 'unavailable'`) est calculé dans la page à partir de l'état de `RecipesPantryService`, avec la même table que `PantryComponent` aujourd'hui (le code est déplacé, pas réécrit).
- **Double appel** : la page « Recettes » et la page « Garde-manger » appellent chacune `GET /api/pantry` ; c'est assumé par la spec (aucun état partagé).

## D8 — Migration du panneau de génération

- **Décision** : `PantryComponent` perd `RecipeGenerationPanelComponent`, ses providers et ses imports recettes ; le garde-manger redevient un écran de lecture seule. Les tests de génération situés dans `pantry.component.spec.ts` sont déplacés vers `recipes.component.spec.ts` avec seulement l'ajustement de montage (FR-019, FR-022). Les composants et services recettes existants (`recipe-generation-panel`, `recipe-card`, `recipe-generation-*`, `recipe-error-messages`) ne sont pas modifiés, hormis leurs constantes d'URL (D1).
- **Gestion des tests existants** : `app.routes.spec.ts` est ajusté (routes enfants de la coque) ; il garde les trois assertions existantes (redirection racine, chargement à la demande de pantry et de health), adaptées au nouveau découpage, et en ajoute pour profile / recipes / introuvable.

## D9 — Accessibilité et écran étroit

- **Décision** : styles de la coque dans le CSS du composant (jetons existants de `styles.css` : `--color-*`, `--space-*`), navigation en flex avec retour à la ligne (`flex-wrap`) sous 320 px, cibles tactiles d'au moins 44 px de haut, focus visible conservé (ne pas supprimer `outline`). Le budget `anyComponentStyle` (4 kB / 8 kB) est respecté.
- Vérification : test de la navigation (attributs `aria-current`, libellés) en Vitest ; vérification manuelle à 320 px dans le quickstart (aucun outil e2e n'est configuré dans le dépôt).

## Dépendances

Aucune dépendance npm ajoutée.
