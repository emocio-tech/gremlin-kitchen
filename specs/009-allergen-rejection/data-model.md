# Data Model : Rejet des recettes contenant un allergène déclaré

## Profile (entité persistée, ligne unique)

| Champ | Type | Règle |
|-------|------|-------|
| `id` | long | fixe (1) ; une seule utilisatrice |
| `allergens` | liste ordonnée de texte | table `profile_allergen` ; ≤ 20 ; chaque élément non vide, ≤ 50 points de code Unicode, forme normalisée ; sans doublon |

- **Création** : absente → lecture renvoie `{ "allergens": [] }` (aucune ligne créée par un GET).
- **Remplacement** (PUT) : la liste reçue remplace entièrement la précédente, en une transaction.
  Étapes : validation du brut (liste ≤ 20, élément texte ≤ 50) → ignorer vides/blancs →
  normaliser → fusionner doublons (ordre de première apparition) → mémoriser → renvoyer la liste
  mémorisée.
- **Invalide (400 INVALID_REQUEST)** : corps absent ou sans `allergens` tableau, élément non texte,
  > 20 éléments, élément > 50 points de code ; le profil mémorisé reste inchangé.
- **Persistance** : survit aux redémarrages ; exclue du `DELETE` de `data.sql`.
- **Évolution 72h** : champs facultatifs ajoutés sur la même entité (ajouts compatibles).

## AllergenGroup (table de correspondances, lecture seule, ressource `allergen-table.txt`)

| Champ | Description |
|-------|-------------|
| `name` | identifiant du groupe (ex. `lactose`) |
| `declarationAliases` | noms déclarables activant le groupe (normalisés) |
| `terms` | termes (un ou plusieurs mots) qui provoquent le rejet |
| `exclusions` | suites de mots qui annulent un terme **pour ce groupe seulement** |

Règles : termes et exclusions stockés sous forme de jetons normalisés ; un groupe sans terme est
invalide (échec au démarrage) ; une exclusion doit contenir au moins un terme du groupe (sinon
sans effet, échec au démarrage pour détecter les fautes de frappe).

## DeclaredAllergen (valeur dérivée, non persistée)

Nom normalisé du profil → soit un `AllergenGroup` (via `declarationAliases`), soit un terme unique
« nom exact » (allergène hors table, déclenche un avis).

## GenerationContext (valeur, `model/`)

| Champ | Description |
|-------|-------------|
| `allergens` | liste des allergènes déclarés (noms normalisés), éventuellement vide |

Passé à `RecipeGenerator.generate` ; extensible (envie, spec 008).

## GenerationOutcome.Success (étendu)

| Champ | Description |
|-------|-------------|
| `recipes` | recettes renvoyées (1 à 3), aucune ne contient d'allergène déclaré |
| `notices` | avis lisibles (0 à 5, ≤ 200 points de code, sans doublon) ; vide si rien à signaler |

## Avis de génération (valeur)

Texte en français. Deux causes : (a) ingrédient(s) du garde-manger ignoré(s) pour un allergène,
(b) allergène hors table. Sérialisé dans `notices` uniquement s'il y en a au moins un (champ absent
sinon, pour rester identique au 1.0.0).

## Transitions

```text
Requête de génération
  ├─ profil illisible ───────────────► SERVICE_UNAVAILABLE (aucun LLM appelé)
  ├─ garde-manger filtré vide ───────► GENERATION_IMPOSSIBLE (aucun LLM appelé)
  └─ LLM → validation structure → rejet allergène → cohérence → limit
        ├─ 0 recette ────────────────► GENERATION_IMPOSSIBLE
        └─ ≥ 1 recette ──────────────► 200 {recipes, notices?}
```
