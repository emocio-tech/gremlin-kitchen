# Contrats d'interface interne (front)

Cette feature **ne modifie pas** le contrat back/front (`contract/openapi.yaml`, version 1.0.0) : elle ne crée donc aucune entrée de `contract/CHANGELOG.md`. Les contrats ci-dessous sont les points d'appui que 007, 008 et 009 réutilisent. Décisions : [../research.md](../research.md) ; types : [../data-model.md](../data-model.md).

## 1. Table des routes

| Adresse | Chargement | Écran | Propriétaire du contenu |
|---|---|---|---|
| `/` | redirection vers `/pantry` | — | 010 |
| `/pantry` | `loadComponent` | Garde-manger (lecture seule) | 003 (étendu par 007) |
| `/profile` | `loadComponent` | Profil, message d'attente | 010 (rempli par 009) |
| `/recipes` | `loadChildren` (fichier de routes de la feature) | Recettes : panneau de génération migré | 005 (champ d'envie par 008, avis par 009) |
| `/health` | `loadComponent` | État du serveur (hors navigation) | 001 |
| `**` | `loadComponent` | Page introuvable, lien vers `/pantry` | 010 |

Toutes sont enfants de la route `''` portée par `ShellComponent` (en-tête, navigation, zone de contenu). Aucune feature n'est importée dans les routes racine autrement que par `import()` dynamique.

## 2. Configuration de l'adresse d'API

- Jeton : `API_BASE_URL` (`InjectionToken<string>`, `core/config/`), valeur par défaut tirée de `environments/environment.ts`.
- Règle pour toute feature : construire l'URL avec `` `${inject(API_BASE_URL)}${PATH}` `` ; ne jamais écrire `http://…`.
- Tests : surcharger avec `{ provide: API_BASE_URL, useValue: '…' }`.

## 3. Gestion partagée d'un appel (`core/api/`)

- `createApiCall<T>(source: () => Observable<T>)` → `{ status, data, error, run(), retry() }` (signals en lecture seule). À appeler dans un contexte d'injection (service d'état de la feature).
- `toApiError(error: unknown): ApiError` : classement des erreurs (table dans le modèle de données).
- `messageFor(error: ApiError, overrides?: Partial<Record<…, string>>): string` : message français (commun, ou substitué par la feature). Aucune règle métier de feature dans `core/api/`.

## 4. Composants partagés (`shared/`)

| Composant | Entrées | Sorties | Accessibilité |
|---|---|---|---|
| `LoadingIndicatorComponent` | `label` (texte français) | — | `role="status"` |
| `ErrorMessageComponent` | `message` (texte français) | `retry` | `role="alert"`, bouton « Réessayer » |

Composants « dumb » : aucun service injecté.

## 5. Points d'accueil prévus

| Destination | Point d'accueil | Feature suivante |
|---|---|---|
| Recettes | `RecipesComponent` (modèle de page) | 008 : champ d'envie ; 009 : affichage des avis |
| Profil | `ProfileComponent` | 009 : écran allergènes |
| Garde-manger | `PantryComponent` | 007 : édition, autocomplétion |
