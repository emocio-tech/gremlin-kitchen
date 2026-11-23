# Features du MVP1 « ça génère » (jalon 24h)

Source : `CAHIER_DES_CHARGES.md` §4 (jalon 24h). Chaque feature ci-dessous est à passer à `/speckit-specify`, dans l'ordre. Le bloc « Description » est le texte à coller tel quel après la commande : il décrit le **quoi** et le **pourquoi** (pas la technique, qui relève de `/speckit-plan`).

**Critère de sortie du MVP1** : un clic produit des recettes cohérentes avec le contenu des placards.
**État de l'appli au MVP1** : fonctionne en local, garde-manger non modifiable, aucune préférence.

## Vue d'ensemble

| # | Feature | Dépend de | Tranche verticale démontrable |
|---|---------|-----------|-------------------------------|
| 001 | Squelette technique et lancement local | - | Une page affiche l'état du serveur |
| 002 | Contrat d'échange entre l'interface et le serveur | 001 | Contrat figé et validé par des exemples |
| 003 | Garde-manger de départ affiché | 001, 002 | La page liste les ingrédients et quantités |
| 004 | Génération de recettes (avec LLM de test) | 002, 003 | Un appel renvoie des recettes valides |
| 005 | Écran de génération de recettes | 003, 004 | Un clic affiche les recettes |
| 006 | Connexion au vrai LLM | 004 | Les recettes viennent d'un vrai modèle |

Parallélisation possible à 3 : après 002, une personne sur 003+005 (front), une sur 004 (back), une sur 006 dès que l'accès au LLM est confirmé.

Hors spec-kit (pas de feature à spécifier) : la constitution est déjà posée ; les « règles communes » du jalon (CLAUDE.md partagé, agents et skills, convention de tests) sont couvertes par la constitution, `CLAUDE.md` et `.claude/`. Seul reste à faire : compléter `CLAUDE.md` avec les commandes de build/test dès que 001 existe.

---

## 001 - Squelette technique et lancement local

**Short name** : `technical-skeleton`

**Description** :
> Mettre en place le squelette de l'application Gremlin Kitchen pour que l'équipe puisse la lancer en local et la faire évoluer. L'application comporte une interface web et un serveur, avec une base de données embarquée qui ne demande aucune installation. Le développeur lance chaque partie avec une procédure documentée simple et ouvre l'interface dans son navigateur. L'interface affiche une page d'accueil Gremlin Kitchen qui indique si le serveur répond (vérification de santé). Les commandes de build, de lancement et de test (dont un test seul) sont documentées. Aucun conteneur, déploiement ou service cloud n'est nécessaire, et aucun secret n'est versionné.

**Critères de sortie attendus** : à partir d'un clone propre, deux commandes documentées lancent serveur et interface ; la page d'accueil affiche « serveur disponible » ; les tests des deux parties s'exécutent.

**Points à trancher dans la spec** : base embarquée (H2 proposée, à confirmer) ; versions minimales des outils.

---

## 002 - Contrat d'échange entre l'interface et le serveur

**Short name** : `api-contract`

**Description** :
> Définir et figer le contrat d'échange entre l'interface et le serveur pour le MVP1, afin que le front et le back puissent être développés en parallèle. Le contrat décrit : la lecture du garde-manger (liste d'ingrédients avec nom, quantité et unité) ; la demande de génération de recettes ; la réponse de génération, composée de recettes structurées (titre, nombre de couverts, temps de préparation et de cuisson, ingrédients avec quantités, étapes) ; et le format des erreurs (génération impossible, réponse du modèle invalide, service indisponible). Le contrat est écrit dans un document partagé, accompagné d'exemples de réponses valides et invalides, et toute modification ultérieure doit être explicite et documentée.

**Critères de sortie attendus** : un document de contrat versionné ; des exemples réutilisables par les tests des deux côtés (dont des exemples servant de réponses du LLM de test).

**Points à trancher dans la spec** : unités de quantité autorisées ; champs obligatoires d'une recette ; forme exacte des erreurs.

---

## 003 - Garde-manger de départ affiché

**Short name** : `starter-pantry`

**Description** :
> L'utilisateur voit le contenu de son garde-manger. Au MVP1 ce contenu est un jeu de départ fixe, fourni avec l'application : une quarantaine d'ingrédients courants avec leurs quantités et unités (par exemple farine, œufs, lait, pâtes, tomates, oignons), de quoi permettre plusieurs recettes variées. L'utilisateur ne peut pas le modifier. La page présente la liste lisible des ingrédients avec leur quantité. Le jeu de départ est stocké de façon à pouvoir devenir modifiable plus tard sans refonte.

**Critères de sortie attendus** : la page affiche le garde-manger complet ; le contenu est identique à chaque lancement ; aucun moyen de le modifier depuis l'interface.

**Points à trancher dans la spec** : contenu exact du jeu de départ (cahier §6, source piste : `ingrds_500.txt` du dépôt hackora/Food) ; nombre d'ingrédients.

---

## 004 - Génération de recettes (avec LLM de test)

**Short name** : `recipe-generation`

**Description** :
> L'application génère des recettes réalisables avec le contenu du garde-manger. Sur demande, le serveur envoie le garde-manger à un générateur de recettes et renvoie à l'interface une liste de recettes structurées conformes au contrat. Le générateur est interchangeable : l'application ne dépend pas d'un modèle précis, et un générateur de test, déterministe et sans réseau, est fourni pour tous les tests automatisés. Les réponses du générateur sont considérées comme non fiables : leur structure est validée, une nouvelle tentative est faite si la réponse est invalide, puis une erreur claire est renvoyée si les tentatives échouent. Une recette qui utilise un ingrédient absent du garde-manger ou une quantité supérieure à celle disponible n'est pas proposée. Seul un modèle de langage produit les recettes : aucun catalogue de recettes externe n'est utilisé.

**Critères de sortie attendus** : avec le générateur de test, la demande renvoie des recettes valides ; une réponse invalide déclenche une nouvelle tentative puis une erreur claire ; une recette incohérente avec le garde-manger est écartée ; aucun test automatisé n'appelle un vrai modèle.

**Points à trancher dans la spec** : nombre de recettes par demande ; nombre de tentatives ; tolérance sur les ingrédients de base (sel, eau, huile) non listés ; durée maximale d'attente.

---

## 005 - Écran de génération de recettes

**Short name** : `recipe-screen`

**Description** :
> L'utilisateur obtient des recettes en un clic. Sur la page principale, sous son garde-manger, un bouton « Générer des recettes » lance la génération. Pendant l'attente, un indicateur de chargement est visible et le bouton ne peut pas être utilisé une seconde fois. Une fois la génération terminée, la liste des recettes s'affiche avec, pour chacune, son titre, le nombre de couverts, les temps, les ingrédients avec quantités et les étapes. Si la génération échoue, un message compréhensible s'affiche et l'utilisateur peut réessayer. Relancer la génération remplace la liste précédente.

**Critères de sortie attendus** : parcours complet démontrable (ouvrir la page, cliquer, lire les recettes) ; états chargement, succès, erreur et liste vide couverts par des tests.

**Points à trancher dans la spec** : affichage replié/déplié des recettes ; texte des messages d'erreur.

---

## 006 - Connexion au vrai LLM

**Short name** : `real-llm-provider`

**Description** :
> Brancher un vrai modèle de langage derrière l'interface de génération de recettes, pour que les recettes proposées soient réellement produites par un modèle (Nova Lite a priori, modèle non définitif). Le fournisseur, la clé d'accès et les paramètres se configurent hors du code, la clé n'est jamais versionnée, et l'application démarre avec le générateur de test si aucune clé n'est configurée. Le modèle reçoit le contenu du garde-manger et doit répondre dans le format structuré attendu. Changer de modèle ne demande aucune modification du reste de l'application. Les erreurs du fournisseur (clé invalide, quota dépassé, indisponibilité, délai dépassé) sont traduites en erreurs claires pour l'utilisateur. Les tests automatisés n'appellent jamais ce fournisseur.

**Critères de sortie attendus** : critère de sortie du MVP1 atteint : un clic produit des recettes cohérentes avec les placards, produites par un vrai modèle.

**Bloquant à lever avant** (cahier §5 et §6) : fournisseur et mode d'accès exact à Nova Lite sans AWS, propriétaire de la clé, budget et quota. Tant que ce point n'est pas tranché, 006 reste en attente et 001 à 005 avancent avec le générateur de test.

---

## Ordre de lancement conseillé

```
/speckit-specify <description 001>   # puis clarify (optionnel) → plan → tasks → implement
/speckit-specify <description 002>
...
```

Une feature à la fois par développeur : chaque `/speckit-specify` crée sa branche et son dossier `specs/NNN-...`.
