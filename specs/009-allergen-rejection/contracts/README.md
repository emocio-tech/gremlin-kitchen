# Contrats de la feature 009

## Contrat back/front : aucun changement

Tout ce dont la feature a besoin est déjà gelé dans `contract/openapi.yaml` 1.1.0 (spec 006) :

| Besoin de la spec | Élément du contrat 1.1.0 |
|-------------------|--------------------------|
| Lire / remplacer les allergènes (FR-001, FR-013) | `GET` / `PUT /api/profile`, schéma `Profile` (≤ 20 éléments, ≤ 50 points de code), 400 `INVALID_REQUEST` |
| Avis de génération (FR-015, FR-017) | `GenerateRecipesResponse.notices` (≤ 5, ≤ 200 points de code, facultatif) |
| Rejet total (FR-008) | 422 `GENERATION_IMPOSSIBLE` existant |
| Profil illisible (FR-018) | 503 `SERVICE_UNAVAILABLE` existant |

Exemples déjà présents dans `contract/examples/` (profil valide/vide/lecture, réponse avec avis,
profil invalide) : aucun nouvel exemple requis. Règle de gel : si une dérive est découverte,
écrire d'abord l'entrée `contract/CHANGELOG.md`. Vérification de conformité :

- back : `./mvnw test -Dtest=ContractExamplesTest` (depuis `backend/`)
- front : `ng test --watch=false --include=src/app/core/contract/contract-examples.spec.ts`

## Artefact interne

- [allergen-table-format.md](./allergen-table-format.md) : format et contenu initial de la table de
  correspondances (hors contrat HTTP).
