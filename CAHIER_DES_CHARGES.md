# Cahier des charges - Gremlin Kitchen

## 1. Contexte et objectif

Projet informatique d'apprentissage, réalisé par 3 développeurs avec Claude Code, en une semaine.

Gremlin Kitchen est un assistant culinaire décisionnaire : il connaît le contenu du garde-manger de l'utilisateur et lui propose des recettes réalisables avec ce qu'il possède vraiment, en tenant compte de ses goûts, de ses restrictions alimentaires et du nombre de couverts.

Les recettes sont générées par un LLM. Aucune API de catalogue de recettes (TheMealDB, Spoonacular, Zestful) n'est utilisée.

## 2. Décisions actées

| Sujet | Décision |
|-------|----------|
| Plateforme | Application web |
| Stack | Angular + Spring Boot |
| Recettes | Générées par LLM uniquement |
| LLM | Nova Lite a priori ; le modèle n'est pas définitif. L'appel est isolé derrière une interface pour pouvoir en changer sans toucher au reste |
| Livraison | Exécution en local sur un poste. Pas de Docker, pas de déploiement, pas d'AWS |
| Découpage | Tranches verticales : chaque jalon est une application complète et démontrable |
| Méthode | Développement avec des LLM en mode sdd, tests et code propre |

## 3. Périmètre

### Dans le périmètre
- Garde-manger (d'abord en dur, puis saisi à la main)
- Génération de recettes à partir du garde-manger
- Goûts, allergies, régimes, nombre de couverts, temps de cuisine, équipement
- Demande libre de l'utilisateur (ex. « je veux un gâteau »)
- Substitutions d'ingrédients
- Liste de courses, comptes, suggestion d'autres contenants (jalons ultérieurs)

### Hors périmètre
- Génération de la liste d'ingrédients à partir d'une photo du frigo
- Récupération de recettes via une API de catalogue

## 4. Jalons

### Jalon 24h - MVP1 « ça génère »
- Squelette technique : projet Angular, projet Spring Boot, base de données embarquée, lancement local simple.
- Garde-manger : jeu de départ en dur (ingrédients et quantités).
- Génération : un endpoint envoie le garde-manger au LLM et renvoie des recettes en JSON structuré. L'appel LLM passe par une interface ; les tests automatisés simulent cette interface par des mocks et n'appellent jamais le vrai LLM.
- Écran : un bouton de génération et la liste des recettes.
- Règles communes posées : CLAUDE.md partagé, agents et skills sdd, convention de tests.
- **État de l'appli** : fonctionne en local, garde-manger non modifiable, aucune préférence.
- **Critère de sortie** : un clic produit des recettes cohérentes avec le contenu des placards.

### Jalon 48h - MVP2 « ça s'adapte »
- Socle front : coque d'application et navigation Garde-manger / Profil / Recettes, livrés avant les autres features du jalon.
- Ajout, modification et suppression d'ingrédients, avec autocomplétion (liste curée en français).
- Envie du moment en texte libre.
- Profil limité aux allergènes, mémorisés côté serveur et transmis au LLM.
- Contrôle côté back : une recette contenant un allergène déclaré est rejetée, sans se fier au seul LLM.
- **État de l'appli** : le garde manger est modifiable (remis au jeu de départ à chaque démarrage du back) ; les allergènes du profil sont mémorisés.
- **Critère de sortie** : une allergie déclarée n'apparaît jamais dans les recettes proposées.

### Jalon 72h - MVP3 « ça se remplit »
- Le prompt combine garde-manger, profil complet et envie.
- Profil utilisateur complété : régimes, goûts, nombre de couverts, temps de cuisine, équipement (les allergènes existent déjà depuis le 48h).
- Substitutions : proposer un remplaçant à un ingrédient manquant.
- Quantités approximatives (cas « une poignée de farine »).
- Icônes d'ingrédients : optionnelles.
- **État de l'appli** : utilisable de bout en bout, un seul utilisateur.
- **Critère de sortie** : l'utilisateur peut décrire son garde-manger lui-même et obtenir des recettes adaptées.

### Après 72h (par priorité, jusqu'à la fin de la semaine)
1. Liste de courses selon les placards et le profil.
2. Comptes utilisateur : connexion et espace personnel.
3. Suggestion d'autres contenants (congélateur, frigo, jardin) selon l'historique.
4. Bonus : recettes favorites.

## 5. Risques
- Réponses LLM non fiables (JSON invalide, quantités incohérentes) : prévoir validation et nouvelle tentative.
- Accès à l'API du LLM (fournisseur, clé, quota, budget) : à confirmer avant le jalon 24h, c'est le premier point bloquant possible.
- Substitutions : sujet susceptible de déborder.
- Contrat back/front : à figer au début du jalon 24h.

## 6. Points à trancher
- Fournisseur et mode d'accès exact à Nova Lite, sans AWS : à définir, ainsi que le propriétaire de la clé et le budget.
- Base de données embarquée retenue pour le POC (proposition : H2), à confirmer.
- Skills, agents et règles Claude Code communs à placer dans le repo.
- Liste d'ingrédients de départ : liste curée en français pour l'autocomplétion (tranché ; `ingrds_500.txt` du dépôt hackora/Food sert seulement d'inspiration, sans copie dans le dépôt).
