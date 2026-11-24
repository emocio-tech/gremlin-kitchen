# Quickstart : valider le garde-manger de départ affiché

**Feature** : `003-starter-pantry` | Guide de validation de bout en bout, à exécuter une fois la feature implémentée.

## Prérequis

- Feature 001 (squelette) en place et feature 002 (contrat) fusionnée.
- Java 25 et Node.js 24 LTS installés ; dépendances front installées (`npm install` dans `frontend/`).
- Contrat : [contracts/pantry-read.md](contracts/pantry-read.md). Jeu de départ : [data-model.md](data-model.md).

## 1. Tests automatisés

| Quoi | Commande | Attendu |
|---|---|---|
| Back, suite complète | `./mvnw test` (depuis `backend/`) | tous verts |
| Back, un test | `./mvnw test -Dtest=PantryControllerTest` | vert |
| Front, suite complète | `ng test --watch=false` (depuis `frontend/`) | tous verts |
| Front, un test | `ng test --watch=false --include=src/app/features/pantry/pantry.component.spec.ts` | vert |

## 2. Back seul

1. Lancer `./mvnw spring-boot:run` (depuis `backend/`).
2. `curl http://localhost:8080/api/pantry` → `200`, JSON `{"ingredients":[…]}` de 40 éléments, chacun avec `name`, `quantity`, `unit` uniquement.
3. Relancer le serveur puis refaire l'appel : contenu identique, toujours 40 éléments, aucun doublon (FR-004, FR-011, SC-004).
4. `curl -X POST http://localhost:8080/api/pantry` (idem `PUT`, `PATCH`, `DELETE`) → `405` (FR-009).

## 3. Parcours complet (back + front)

1. Back lancé (étape 2), puis `ng serve` (depuis `frontend/`) → `http://localhost:4200`.
2. Ouvrir `/` : redirection vers `/pantry`, titre « Mon garde-manger », « 40 ingrédients », liste en ordre alphabétique français (« Épinards » entre « Cumin » et « Farine de blé »), chaque ligne avec nom et quantité/unité (ex. « 1 kg », « 12 »), « Œufs » et « Crème fraîche » bien affichés (US1, FR-006, SC-002).
3. Aucun bouton ni champ d'ajout, de modification ou de suppression (US3, FR-008, SC-005).
4. Temps d'affichage de la liste < 2 s (SC-001).
5. Réduire la fenêtre sous 640 px : la liste reste lisible et défile sans casser la mise en page.

## 4. États de la page (SC-006)

| État | Comment le provoquer | Attendu |
|---|---|---|
| Chargement | onglet Réseau des outils de développement : limiter le débit, recharger | indicateur de chargement à la place de la liste |
| Erreur | arrêter le back, recharger | message compréhensible + bouton « Réessayer » ; relancer le back puis cliquer : la liste apparaît |
| Vide | couvert par test (jeu de départ non vidable en usage normal) | message « Votre garde-manger est vide », sans erreur |
| Liste | cas nominal (étape 3) | liste complète |

## 5. Relecture du jeu de départ (US2, SC-003)

Relire [data-model.md](data-model.md) §Jeu de départ et §Recettes de validation : 40 lignes (35 à 45), six catégories couvertes, au moins cinq recettes réalisables dont un plat salé et un dessert.
