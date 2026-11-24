# Contrat interne : traduction des erreurs fournisseur

Table de correspondance entre ce que renvoie le proxy LLM interne (API OpenAI-compatible, AWS App
Runner) et les causes internes (`ProviderErrorCause`), puis l'erreur de contrat (feature 002)
finalement renvoyée à l'interface. Aucune de ces causes ne doit exposer de détail technique ou de
secret à l'utilisateur (FR-009, FR-019).

| Situation fournisseur | Signal observé (HTTP/SDK) | `ProviderErrorCause` | Erreur de contrat renvoyée (HTTP) |
|---|---|---|---|
| Clé absente, vide ou mal formée | Détecté au démarrage, avant tout appel | `INVALID_KEY` | `SERVICE_UNAVAILABLE` (503, US3 : pas d'appel réseau) |
| Clé invalide / refusée par le proxy | HTTP 401 | `INVALID_KEY` | `SERVICE_UNAVAILABLE` (503) |
| Quota dépassé | HTTP 429 | `QUOTA_EXCEEDED` | `SERVICE_UNAVAILABLE` (503, message : réessayer plus tard) |
| Fournisseur indisponible | HTTP 5xx, erreur de connexion | `UNAVAILABLE` | `SERVICE_UNAVAILABLE` (503) |
| Délai maximal dépassé | Timeout client (configurable, défaut 60 s) | `TIMEOUT` | `SERVICE_UNAVAILABLE` (503) |

Chaque ligne **MUST** produire une entrée de journal distincte (FR-020, SC-006) incluant la cause
précise (`ProviderErrorCause` + code HTTP le cas échéant) mais jamais la clé d'accès ni le contenu
brut envoyé/reçu.

**Contrat 002 figé (v1.0.0, 2026-11-24)** : le nom exact du champ (`ApiError.code =
SERVICE_UNAVAILABLE`), le statut HTTP (503) et le message type
(`contract/examples/valid/error-service-unavailable.json`) sont désormais définitifs ; cette table
ne fixe que la correspondance interne (cause fournisseur → code de contrat), déjà alignée.
