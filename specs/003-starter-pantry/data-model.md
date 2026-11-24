# Modèle de données : Garde-manger de départ affiché

**Feature** : `003-starter-pantry` | **Date** : 2026-11-24

Les champs exposés à l'interface sont définis par le contrat de la feature 002 (`openapi.yaml`, schémas `Pantry`, `Ingredient`, `Unit`) : ils ne sont pas redéfinis ici. Ce document décrit le stockage, le jeu de départ et l'état côté front.

## Entités

### PantryIngredient (back, table `pantry_ingredient`)

| Colonne | Type | Contrainte | Règle |
|---|---|---|---|
| `id` | bigint, généré | clé primaire | interne, jamais exposé |
| `name` | varchar(100) | `NOT NULL`, `UNIQUE` | français, accents acceptés, nom unique (FR-002, SC-002) |
| `quantity` | decimal(10,3) | `NOT NULL`, `> 0` (`CHECK`) | numérique, strictement positive (FR-002) |
| `unit` | varchar(10) | `NOT NULL` | valeur de l'enum `Unit` persistée en `STRING` |

- **Garde-manger** : au MVP1, un seul garde-manger implicite, sans propriétaire ni compte : il est l'ensemble des lignes de `pantry_ingredient` (pas de table dédiée). Un futur propriétaire s'ajoutera par une colonne, sans changer la forme exposée (FR-010).
- **Unit** (enum Java) : `G`, `KG`, `ML`, `L`, `TSP`, `TBSP`, `UNIT`, sérialisée en `g`, `kg`, `ml`, `l`, `tsp`, `tbsp`, `unit` (contrat 002).
- **Jeu de départ** : contenu de `backend/src/main/resources/data.sql` (insertion idempotente, voir `research.md` §3). Pas d'entité propre : c'est un script.

### DTOs exposés (back)

| Type | Champs | Remarque |
|---|---|---|
| `PantryResponse` (record) | `ingredients: List<IngredientResponse>` | liste vide si aucune ligne |
| `IngredientResponse` (record) | `name`, `quantity`, `unit` | conformes au contrat ; l'`id` n'est pas inclus |

### Modèle front (`features/pantry/pantry.model.ts`)

| Type | Définition |
|---|---|
| `Unit` | union littérale `'g' \| 'kg' \| 'ml' \| 'l' \| 'tsp' \| 'tbsp' \| 'unit'` |
| `PantryIngredient` | `{ name: string; quantity: number; unit: Unit }` (lecture seule) |
| `PantryResponse` | `{ ingredients: PantryIngredient[] }` |
| `PantryStatus` | `'loading' \| 'loaded' \| 'error'` |

### État du garde-manger (service d'état, signals)

| Élément | Nature | Règle |
|---|---|---|
| `status` | signal privé, exposé en lecture seule | `loading` au départ |
| `ingredients` | signal privé, exposé en lecture seule | liste reçue, jamais modifiée par les composants |
| `sortedIngredients` | `computed` | tri `Intl.Collator('fr')` sur `name` (FR-006) |
| `count` | `computed` | nombre d'ingrédients (« N ingrédients ») |
| `isEmpty` | `computed` | `status === 'loaded'` et aucune ligne |

**Transitions** : `loading → loaded` (réponse 200, liste vide ou non) ; `loading → error` (échec réseau, timeout ou statut ≥ 400) ; `error → loading` via `retry()`. Il n'y a aucune autre mutation (FR-008, FR-009).

**Affichage de la quantité** (pipe) : `500 g`, `1,5 kg`, `1 L`, `10 c. à soupe`, et pour `unit` le nombre seul (`6`). Séparateur décimal français.

## Jeu de départ (40 ingrédients)

Noms inspirés des ingrédients les plus fréquents de `ingrds_500.txt`, traduits et quantifiés par l'équipe (apostrophe typographique `’`). À relire et ajuster par l'équipe ; seule contrainte : 35 à 45 lignes, noms uniques, quantités > 0, unités du contrat. Les sachets (levure, sucre vanillé) sont exprimés en `unit`, faute d'unité dédiée dans le contrat.

| # | Catégorie | Nom | Quantité | Unité |
|---|---|---|---|---|
| 1 | Féculents | Farine de blé | 1 | kg |
| 2 | Féculents | Pâtes | 500 | g |
| 3 | Féculents | Riz | 1 | kg |
| 4 | Féculents | Pommes de terre | 1,5 | kg |
| 5 | Féculents | Semoule | 500 | g |
| 6 | Féculents | Lentilles vertes | 500 | g |
| 7 | Féculents | Flocons d’avoine | 500 | g |
| 8 | Produits laitiers et œufs | Œufs | 12 | unit |
| 9 | Produits laitiers et œufs | Lait | 1 | l |
| 10 | Produits laitiers et œufs | Beurre | 250 | g |
| 11 | Produits laitiers et œufs | Crème fraîche | 200 | ml |
| 12 | Produits laitiers et œufs | Fromage râpé | 200 | g |
| 13 | Produits laitiers et œufs | Yaourt nature | 4 | unit |
| 14 | Légumes | Tomates | 6 | unit |
| 15 | Légumes | Oignons | 4 | unit |
| 16 | Légumes | Gousses d’ail | 10 | unit |
| 17 | Légumes | Carottes | 500 | g |
| 18 | Légumes | Courgettes | 3 | unit |
| 19 | Légumes | Poivrons | 2 | unit |
| 20 | Légumes | Champignons de Paris | 250 | g |
| 21 | Légumes | Épinards | 300 | g |
| 22 | Légumes | Tomates concassées | 800 | g |
| 23 | Fruits | Pommes | 4 | unit |
| 24 | Fruits | Citrons | 2 | unit |
| 25 | Fruits | Bananes | 3 | unit |
| 26 | Condiments et épices | Sel | 500 | g |
| 27 | Condiments et épices | Poivre noir | 50 | g |
| 28 | Condiments et épices | Paprika | 40 | g |
| 29 | Condiments et épices | Cumin | 30 | g |
| 30 | Condiments et épices | Herbes de Provence | 20 | g |
| 31 | Condiments et épices | Cannelle | 30 | g |
| 32 | Condiments et épices | Moutarde de Dijon | 200 | g |
| 33 | Condiments et épices | Vinaigre balsamique | 250 | ml |
| 34 | Matières grasses | Huile d’olive | 750 | ml |
| 35 | Matières grasses | Huile de tournesol | 1 | l |
| 36 | Pâtisserie | Sucre | 1 | kg |
| 37 | Pâtisserie | Chocolat noir | 200 | g |
| 38 | Pâtisserie | Levure chimique | 5 | unit |
| 39 | Pâtisserie | Miel | 250 | g |
| 40 | Pâtisserie | Sucre vanillé | 6 | unit |

La colonne « Catégorie » n'est qu'un outil de relecture (SC-003, FR-003) : elle n'est ni stockée, ni exposée.

### Recettes de validation (SC-003, relecture)

Chaque recette se fait avec le seul contenu ci-dessus (7 recettes, dont salés, desserts, pâtes et œufs) :

| Recette | Type | Ingrédients du garde-manger utilisés |
|---|---|---|
| Omelette tomates et fromage | salé, œufs | Œufs, Tomates, Fromage râpé, Gousses d’ail, Huile d’olive, Sel |
| Pâtes à l’ail et tomates | salé, pâtes | Pâtes, Tomates concassées, Gousses d’ail, Huile d’olive, Herbes de Provence |
| Soupe de lentilles aux carottes | salé | Lentilles vertes, Carottes, Oignons, Cumin, Huile de tournesol, Sel |
| Gratin de pommes de terre | salé | Pommes de terre, Crème fraîche, Fromage râpé, Gousses d’ail, Beurre |
| Crêpes | dessert | Farine de blé, Œufs, Lait, Beurre, Sucre |
| Gâteau au chocolat | dessert | Chocolat noir, Beurre, Sucre, Œufs, Farine de blé, Levure chimique |
| Compote de pommes à la cannelle | dessert | Pommes, Cannelle, Sucre, Citrons |

## Règles de la spec → vérification

| Exigence | Vérifiée par |
|---|---|
| FR-001, SC-003 (35 à 45) | test de seed : nombre de lignes après chargement du `data.sql` |
| FR-002, SC-002 | test de seed : noms uniques, `quantity` > 0, unités dans l'enum ; contrainte `UNIQUE`/`CHECK` testée par insertion refusée |
| FR-003, SC-003 (recettes) | test de seed : un ingrédient de référence par catégorie présent ; relecture du tableau des recettes |
| FR-004, SC-004 | test : exécuter le `data.sql` deux fois ne change pas le nombre de lignes |
| FR-005 | test d'intégration `GET /api/pantry` : 200, forme conforme au contrat |
| FR-006 | test du `computed` (tri français : « Épinards » avant « Farine », « Œufs » après « Lentilles ») |
| FR-007, SC-006 | tests du composant : 4 états (chargement, liste, vide, erreur + réessayer) |
| FR-008, SC-005 | test du composant : aucun contrôle d'ajout, de modification ni de suppression |
| FR-009 | test back : `POST`/`PUT`/`PATCH`/`DELETE /api/pantry` → 405 |
| FR-010 | revue : entité distincte des DTOs, `id` non exposé ; test : le corps JSON ne contient pas `id` |
| FR-011 | test d'intégration : deux lectures successives identiques |
| SC-001 | vérification manuelle (quickstart) : liste visible en moins de 2 s en local |
