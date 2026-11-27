# Quickstart : valider l'avis sur une envie partiellement irréalisable

Guide de validation, pas d'implémentation. Modèle : [data-model.md](data-model.md).

## Prérequis

- Java 25 et Node.js 24 LTS ; `npm install` fait dans `frontend/`.
- Pour le scénario manuel (3) : clé du proxy LLM dans `.env` à la racine (`LLM_PROXY_API_KEY`, non commitée). Les tests automatisés n'en ont pas besoin (mocks uniquement).

## 1. Tests automatisés back (depuis `backend/`)

```bash
./mvnw test
./mvnw test -Dtest=GenerationServiceCravingNoticeTest
./mvnw test -Dtest=RecipePromptBuilderTest
./mvnw test -Dtest=GenerationControllerCravingTest
./mvnw test -Dtest=ContractExamplesTest
```

Attendu : tout vert, y compris `ContractExamplesTest` (contrat non modifié). Cas couverts : ingrédient d'envie confirmé absent → avis ; nom rapporté par le modèle mais réellement présent au garde-manger → aucun avis (faux positif écarté) ; noms dupliqués (casse/accents/pluriel) → un seul avis ; aucune recette cohérente → message « génération impossible » seul, jamais d'avis ; sans envie → jamais d'avis possible ; aucune trace de l'envie ni des noms rapportés dans les journaux.

## 2. Tests automatisés front (depuis `frontend/`)

```bash
ng test --watch=false
ng test --watch=false --include=src/app/features/recipes/components/recipe-generation-panel/recipe-generation-panel.component.spec.ts
ng test --watch=false --include=src/app/features/recipes/services/recipe-generation-state/recipe-generation-state.service.spec.ts
```

Attendu : tout vert ; les avis s'affichent dans l'ordre reçu, sans reformulation, sans bloquer l'affichage des recettes ; une réponse sans avis n'affiche rien.

## 3. Parcours de bout en bout (moins de 2 minutes)

1. `./mvnw spring-boot:run` (depuis `backend/`) puis `ng serve` (depuis `frontend/`) ; ouvrir `http://localhost:4200`, onglet « Recettes ».
2. Avec un garde-manger sans poulet, saisir « poulet rôti » puis générer → les recettes réalisables s'affichent, accompagnées de l'avis « L'ingrédient « poulet » mentionné dans votre envie n'est pas disponible dans votre garde-manger. ».
3. Saisir une envie entièrement réalisable (par exemple « je veux un gâteau » avec de quoi en faire un) → aucun avis ne s'affiche (comportement inchangé).
4. Saisir une envie vague sans ingrédient identifiable (par exemple « quelque chose de rapide ») → aucun avis (pas de faux positif).

## 4. Vérification d'architecture (avant PR)

- Aucune classe ajoutée hors `controller/`, `service/`, `repository/`, `model/`, `dto/`.
- Aucun fichier modifié dans `contract/` (réutilisation du champ `notices` déjà gelé, aucune entrée de `CHANGELOG.md`).
- Côté front, rien ajouté hors de `features/recipes/` ; aucun import d'une autre feature.
- `grep -rn "notice\|craving" backend/src/main | grep -i "log"` : aucune ligne de journal ne contient l'envie ni un nom d'ingrédient rapporté.

## Dépendance de test

Aucune : contrairement à la spec 008 (qui dépendait de la 009 pour un seul scénario), cette spec ne dépend d'aucune autre feature non livrée. Elle construit elle-même la tuyauterie générique du champ `notices` ; la spec 009, quand elle sera implémentée, la réutilisera (voir « Coordination » dans `plan.md`).
