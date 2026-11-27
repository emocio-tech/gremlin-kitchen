# Quickstart : valider le rejet des allergènes de bout en bout

Prérequis : Java 25, Node.js 24 LTS, `npm install` fait dans `frontend/`. Aucune clé LLM n'est
nécessaire pour les tests ; la démo manuelle utilise la configuration LLM habituelle du projet.

## 1. Tests automatisés

```bash
cd backend && ./mvnw test
cd backend && ./mvnw test -Dtest=ContractExamplesTest          # contrat inchangé, toujours vert
cd frontend && ng test --watch=false
```

Résultat attendu : tout passe, y compris les tests du jalon 24h sans modification (FR-010, SC-004),
hors tests déjà modifiés par la 007. Les tests de rejet utilisent un mock de `RecipeGenerator`
renvoyant des recettes piégées (SC-001, FR-014).

## 2. Démonstration locale (SC-006, moins de 2 minutes)

```bash
cd backend && ./mvnw spring-boot:run     # http://localhost:8080
cd frontend && ng serve                  # http://localhost:4200
```

1. Ouvrir l'écran **Profil**, déclarer « arachide » (puis « lactose »), enregistrer ; recharger la
   page : les allergènes sont toujours là.
2. Vérifier l'API : `curl http://localhost:8080/api/profile` → `{"allergens":[...]}` ; redémarrer le
   back, relire : le profil est conservé.
3. Ouvrir l'écran **Recettes**, générer : aucune recette ne contient d'ingrédient correspondant.
4. Si le garde-manger contient un ingrédient allergène, un avis s'affiche à côté des recettes,
   sans masquer celles-ci.
5. Déclarer un allergène hors table (ex. « kiwi ») : un avis signale que ses synonymes ne sont
   pas couverts.
6. Vider la liste d'allergènes : plus aucun rejet ni avis.

## 3. Scénarios limites à vérifier

| Scénario | Attendu |
|----------|---------|
| `PUT /api/profile` avec 21 éléments ou un élément de 51 caractères | 400 `INVALID_REQUEST`, profil inchangé |
| `PUT` avec `["", "  ", "Lait", "lait"]` | 200, liste mémorisée normalisée sans vides ni doublon |
| Toutes recettes piégées (mock) | 422 `GENERATION_IMPOSSIBLE`, relance possible |
| Profil illisible (mock du service profil) | 503 `SERVICE_UNAVAILABLE`, aucune recette, aucun appel LLM |
| « beurre de cacahuète », lactose seul | non rejeté ; avec arachide : rejeté |
| « laitue », lactose | non rejeté (mot entier) |
| « noix de coco », fruits à coque | non rejeté |

Les contrats (profil, avis, erreurs) sont décrits dans `contract/openapi.yaml` ; le modèle de
données dans [data-model.md](./data-model.md) ; le format de la table dans
[contracts/allergen-table-format.md](./contracts/allergen-table-format.md).
