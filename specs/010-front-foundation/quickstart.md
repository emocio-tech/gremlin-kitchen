# Quickstart : valider le socle front

Prérequis : Node.js 24 LTS, `npm install` fait dans `frontend/`. Le back est nécessaire seulement pour les parcours 3 et 4 (`./mvnw spring-boot:run` depuis `backend/`).

## 1. Tests automatisés (depuis `frontend/`)

```
ng test --watch=false
```

Attendu : toute la suite passe, y compris les tests existants (SC-005). Cibles utiles :

- Routes et navigation : `ng test --watch=false --include=src/app/app.routes.spec.ts`
- Coque : `ng test --watch=false --include=src/app/core/layout/shell/shell.component.spec.ts`
- Écran Recettes : `ng test --watch=false --include=src/app/features/recipes/pages/recipes/recipes.component.spec.ts`
- Gestion partagée des appels : `ng test --watch=false --include=src/app/core/api/`

Build de production (vérifie AOT, budgets et remplacement d'environnement) : `ng build`.

## 2. Navigation (US1, SC-001, SC-006, SC-007)

1. `ng serve`, ouvrir `http://localhost:4200` : « Garde-manger » s'affiche, en-tête et trois destinations visibles, destination courante signalée.
2. Cliquer Profil (message d'attente), Recettes (panneau de génération), Garde-manger : un clic suffit, aucun rechargement complet de la page (onglet Réseau : pas de nouvelle requête de document).
3. Dans l'onglet Réseau, vérifier qu'un fichier de code distinct est chargé au premier accès à chaque destination.
4. Recharger sur `/profile`, `/recipes`, `/pantry` et `/health` : le même écran se rouvre.
5. Ouvrir `/nimportequoi` : « page introuvable » dans la coque, lien de retour vers le garde-manger.
6. Clavier : Tab atteint chaque destination, focus visible, la destination courante est annoncée (`aria-current="page"`).
7. Réduire la fenêtre à 320 px : aucun défilement horizontal de la page.

## 3. Non-régression et migration (US2, US5, SC-009)

1. Back lancé : Garde-manger affiche la liste en lecture seule ; plus de panneau de génération dessous.
2. Recettes : « Générer des recettes » fonctionne comme en 005 (chargement, liste ou erreur).
3. `/health` affiche l'état du serveur.
4. Arrêter le back, recharger sur Recettes : coque et navigation présentes, bouton désactivé avec la raison, Profil toujours atteignable (SC-002).

## 4. Configuration d'adresse (US3, SC-003)

1. Changer `apiBaseUrl` dans `src/environments/environment.ts` vers une adresse inexistante, relancer `ng serve` : garde-manger, santé et génération visent cette adresse (onglet Réseau) et affichent « service indisponible ».
2. Remettre `http://localhost:8080`.
3. Vérifier qu'aucune adresse de serveur n'est écrite en dur dans le code des features :

```
grep -rn "localhost:8080" frontend/src/app --include=*.ts --exclude=*.spec.ts
```

Attendu : aucun résultat.

## 5. Erreurs partagées (US4, SC-004)

Couvert par les tests de `core/api/` et du garde-manger (succès, lenteur, erreur à code du contrat, serveur injoignable, délai dépassé, réponse inattendue). À la main : arrêter le back, ouvrir Garde-manger, constater le message et « Réessayer ».
