# Modèle de données (côté front uniquement)

Aucune persistance ni entité serveur : cette feature ne modifie ni le contrat (`contract/`) ni le back. Les types ci-dessous sont des types TypeScript internes. Voir [research.md](research.md) pour les décisions.

## Destination (`core/layout/`)

| Champ | Type | Règle |
|---|---|---|
| `label` | string | libellé français affiché : « Garde-manger », « Profil », « Recettes » |
| `path` | string | adresse d'URL : `pantry`, `profile`, `recipes` |

Constante `DESTINATIONS`, ordre : Garde-manger, Profil, Recettes. L'écran de santé (`health`) n'en fait pas partie (spec, hypothèses).

## Configuration d'environnement (`environments/`, `core/config/`)

| Champ | Type | Règle |
|---|---|---|
| `apiBaseUrl` | string | sans `/` final ; `http://localhost:8080` en développement local |

Exposée par le jeton `API_BASE_URL`. Les chemins d'API (`/api/pantry`, `/api/health`, `/api/recipes/generate`) restent dans les services d'accès de chaque feature.

## ApiError (`core/api/`)

| Champ | Type | Règle |
|---|---|---|
| `kind` | `'CONTRACT' \| 'UNREACHABLE' \| 'TIMEOUT' \| 'UNEXPECTED'` | cause classée par `toApiError` |
| `code` | `ApiErrorCode` (optionnel) | présent seulement si `kind === 'CONTRACT'` ; valeurs du contrat 1.0.0 |

Classement :

| Situation | `kind` |
|---|---|
| HTTP 422 / 502 / 503 avec `code` connu du contrat | `CONTRACT` (+ `code`) |
| `HttpErrorResponse` de statut 0 (réseau) | `UNREACHABLE` |
| `TimeoutError` rxjs | `TIMEOUT` |
| autre statut, corps non conforme, `code` inconnu, erreur non HTTP | `UNEXPECTED` |

## État d'un appel (`core/api/`, `createApiCall`)

| Champ | Type | Règle |
|---|---|---|
| `status` | `'idle' \| 'loading' \| 'success' \| 'error'` | `idle` avant le premier `run()` |
| `data` | `T \| null` | conservé jusqu'au prochain succès |
| `error` | `ApiError \| null` | effacé dès `run()` / `retry()` |

Transitions : `idle → loading → success` ou `error` ; `success`/`error → loading` sur `run()`/`retry()`. Un `run()` pendant `loading` est ignoré. Le mapping vers les statuts historiques du garde-manger (`'loading' | 'loaded' | 'error'`) reste dans `PantryStateService`.

## Message d'erreur affiché (`core/api/`)

Table `cause → message français` : trois entrées pour les codes du contrat (`GENERATION_IMPOSSIBLE`, `MODEL_RESPONSE_INVALID`, `SERVICE_UNAVAILABLE`, textes repris de `recipe-error-messages.ts`), une pour `UNREACHABLE` (« service indisponible »), une pour `TIMEOUT` (« délai dépassé »), une générique pour `UNEXPECTED`. Une feature peut substituer son message (le garde-manger conserve son texte actuel).

## Erreur de navigation (`core/layout/`, `NavigationErrorService`)

| Champ | Type | Règle |
|---|---|---|
| `failedUrl` | string \| null | adresse visée par la navigation qui a échoué ; `null` s'il n'y a pas d'erreur |

Effacée au prochain `NavigationStart`. Sert à afficher le message et à relancer la navigation.

## Disponibilité du garde-manger pour « Recettes » (`features/recipes/`)

Type existant `PantryAvailability` (`'loading' | 'ready' | 'empty' | 'unavailable'`), dérivé dans la page « Recettes » de l'état de `RecipesPantryService` : en cours → `loading` ; erreur → `unavailable` ; succès avec liste vide → `empty` ; succès avec contenu → `ready`.
