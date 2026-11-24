# Quickstart : valider le squelette technique

Ce guide prouve que le squelette fonctionne de bout en bout (User Story 1), que les commandes de
build/test sont fiables (User Story 2) et qu'aucune dépendance externe n'est requise (User Story 3).
Détails du contrat : [contracts/health-check.md](./contracts/health-check.md). Détails des champs :
[data-model.md](./data-model.md).

## Prérequis

Voir les versions retenues dans [research.md](./research.md) : Java 25, Maven (wrapper fourni),
Node.js 24 LTS, Angular CLI 22. Aucun conteneur, aucun compte cloud, aucune base de données externe
à installer (User Story 3).

## 1. Démarrer le backend

```sh
cd backend
./mvnw spring-boot:run
```

**Résultat attendu** : le serveur démarre sur `http://localhost:8080`, la base H2 embarquée
s'initialise sans configuration manuelle (FR-002). Vérifier :

```sh
curl http://localhost:8080/api/health
# => {"status":"UP"}
```

## 2. Démarrer le frontend (dans un autre terminal)

```sh
cd frontend
npm install
ng serve
```

**Résultat attendu** : ouvrir `http://localhost:4200/health` dans le navigateur affiche la page
Gremlin Kitchen avec l'état « serveur disponible » (Acceptance Scenario US1.2). Depuis la
feature 003, `http://localhost:4200` redirige vers `/pantry`.

## 3. Vérifier l'état « serveur indisponible »

Arrêter le backend (`Ctrl+C` dans son terminal), laisser le frontend tourner, recharger
`http://localhost:4200/health`.

**Résultat attendu** : la page reste affichée (pas d'écran vide ni de plantage) et bascule sur
« serveur indisponible » en moins de 5 secondes (SC-006, Acceptance Scenario US1.3).

## 4. Build de chaque partie

```sh
cd backend && ./mvnw clean package
cd frontend && ng build
```

**Résultat attendu** : les deux builds réussissent sans accès réseau externe (FR-010, SC-003).

## 5. Lancer toute la suite de tests de chaque partie

```sh
cd backend && ./mvnw test
cd frontend && ng test --watch=false
```

**Résultat attendu** : tous les tests passent (SC-004), y compris au moins un test de santé
backend et un test d'affichage d'état frontend (FR-009).

## 6. Lancer un seul test

```sh
# Backend : un seul test d'une classe
cd backend && ./mvnw test -Dtest=HealthControllerTest#returnsUpWhenServerIsHealthy

# Frontend : un seul fichier de spec (passer par le builder CLI, pas npx vitest run directement :
# Angular 22 injecte sa config/ses globals de test via `ng test`, `npx vitest run` seul échoue
# avec "describe is not defined")
cd frontend && ng test --watch=false --include=src/app/features/home/pages/home/home.component.spec.ts
```

**Résultat attendu** : seule la cible indiquée s'exécute et passe (Acceptance Scenario US2.3).

## 7. Vérifier l'absence de secret versionné

```sh
git -C .. ls-files | grep -iE '\.env$|secret|credentials'
```

**Résultat attendu** : aucune sortie (ou uniquement `.env.example`), confirmant SC-005 et FR-011.
