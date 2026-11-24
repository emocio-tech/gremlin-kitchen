# Contrat interne : traduction des erreurs fournisseur

Table de correspondance entre ce que renvoie OpenRouter (API OpenAI-compatible) et les causes
internes (`ProviderErrorCause`), puis l'erreur de contrat (feature 002) finalement renvoyée à
l'interface. Aucune de ces causes ne doit exposer de détail technique ou de secret à l'utilisateur
(FR-009, FR-019).

| Situation fournisseur | Signal observé (HTTP/SDK) | `ProviderErrorCause` | Erreur de contrat renvoyée |
|---|---|---|---|
| Clé absente, vide ou mal formée | Détecté au démarrage, avant tout appel | `INVALID_KEY` | `SERVICE_UNAVAILABLE` (US3 : pas d'appel réseau) |
| Clé invalide / refusée par OpenRouter | HTTP 401 | `INVALID_KEY` | `SERVICE_UNAVAILABLE` |
| Quota dépassé | HTTP 429 | `QUOTA_EXCEEDED` | `SERVICE_UNAVAILABLE` (message : réessayer plus tard) |
| Fournisseur indisponible | HTTP 5xx, erreur de connexion | `UNAVAILABLE` | `SERVICE_UNAVAILABLE` |
| Délai maximal dépassé | Timeout client (configurable, défaut 60 s) | `TIMEOUT` | `SERVICE_UNAVAILABLE` |

Chaque ligne **MUST** produire une entrée de journal distincte (FR-020, SC-006) incluant la cause
précise (`ProviderErrorCause` + code HTTP le cas échéant) mais jamais la clé d'accès ni le contenu
brut envoyé/reçu.

**Dépendance** : le nom exact du champ `code` et le message type de `SERVICE_UNAVAILABLE` sont
définis par le contrat de la feature 002 ; cette table ne fixe que la correspondance côté 004, à
aligner sur le gel du contrat 002 si les noms diffèrent.
