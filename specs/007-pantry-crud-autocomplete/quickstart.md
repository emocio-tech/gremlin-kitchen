# Quickstart — valider le garde-manger modifiable

Guide de validation de bout en bout. Les détails d'échanges sont dans
[contracts/pantry-crud-behavior.md](./contracts/pantry-crud-behavior.md) et le modèle dans
[data-model.md](./data-model.md).

## Prérequis

- Branche rebasée sur `origin/main` avec les specs 006 (contrat `contract/openapi.yaml` en 1.1.0)
  et 010 (coque d'application, `API_BASE_URL`, composants partagés) déjà fusionnées.
- Java 25 et Node.js 24 LTS installés ; `npm install` fait dans `frontend/`.
- Aucune clé de LLM nécessaire pour ce parcours (la génération n'est pas exercée ici, sauf étape 7).

## 1. Tests automatisés

Depuis `backend/` :

```text
./mvnw test
./mvnw test -Dtest=ContractExamplesTest
```

Depuis `frontend/` :

```text
ng test --watch=false
ng test --watch=false --include=src/app/core/contract/contract-examples.spec.ts
```

Attendu : tout est vert, y compris les tests adaptés (405 sur `/api/pantry`, jeu de départ remis à
zéro, `id` dans la lecture) et les nouveaux tests CRUD, suggestions, validation et états d'interface.

## 2. Lancement local

```text
cd backend  && ./mvnw spring-boot:run     # http://localhost:8080
cd frontend && ng serve                    # http://localhost:4200
```

## 3. Parcours manuel (SC-006, moins de 3 minutes)

1. Ouvrir `http://localhost:4200` (redirection vers `/pantry`, dans la coque de navigation) : le garde-manger affiche le jeu de départ, trié par ordre alphabétique.
2. **Autocomplétion** : taper « oeuf » dans le nom → « Œufs » est proposé ; flèches + Entrée (ou
   clic) remplit le champ. Un nom sans correspondance n'affiche ni liste ni erreur.
3. **Ajout** : ingrédient absent, quantité > 0, unité → il apparaît dans la liste (sans rechargement) ;
   recharger la page : il est toujours là.
4. **Refus** : ajouter « oeufs » (doublon de « Œufs ») → message de doublon, liste inchangée ; nom
   vide, quantité 0, unité absente → messages propres à chaque champ avant envoi.
5. **Modification** : changer quantité/unité d'un ingrédient, valider → valeurs mises à jour ; annuler
   → rien ne change ; renommer vers un nom existant → refus.
6. **Suppression** : Supprimer puis Annuler → l'ingrédient reste ; Supprimer puis Confirmer → il
   disparaît ; supprimer tout → « Votre garde-manger est vide » et l'ajout reste possible.
7. **Recettes** : après suppression d'un ingrédient, demander des recettes : il n'est plus dans le
   garde-manger envoyé (FR-008, SC-005).
8. **Redémarrage** : arrêter puis relancer le back → le garde-manger est exactement le jeu de départ
   (FR-018, SC-008) ; le profil d'allergènes (spec 009) est conservé.
9. **Panne** : arrêter le back, tenter un ajout → message compréhensible, saisie conservée.

## 4. Vérification avec curl (optionnelle)

```text
curl -X POST localhost:8080/api/pantry/ingredients -H "Content-Type: application/json" \
     -d '{"name":"Poivre","quantity":50,"unit":"g"}'          # 200 + id
curl "localhost:8080/api/pantry/ingredients/suggestions?query=creme"   # contient « Crème fraîche »
```

## 5. Contrôles de conformité avant clôture

- Aucune classe ajoutée hors de `controller/ service/ repository/ model/ dto/` (back) ni hors de
  `features/pantry/{pages,components,services,models}` (front).
- Composants front sans service injecté ; mutations d'état uniquement via `PantryStateService`.
- Aucun commit sans demande explicite.
