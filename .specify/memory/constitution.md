<!--
Sync Impact Report
- Version change: 1.0.0 → 2.0.0 (BROUILLON : amendement à valider par les trois développeurs, cf. Governance)
- Modified principles: II (LLM derrière une interface) : l'obligation d'un stub de l'interface
  est supprimée et remplacée par l'usage de mocks de l'interface dans les tests ; l'interdiction
  d'appeler un LLM réel dans les tests est conservée. Motif : fusion des specs 004 et 006,
  suppression du générateur de test.
- Added sections: none
- Removed sections: none
- Deferred items:
  - Fournisseur/accès Nova Lite, propriétaire de la clé et budget (CAHIER_DES_CHARGES.md §6) : non figé,
    la constitution impose seulement l'interface LLM, pas le fournisseur.
  - Base embarquée : H2 proposée, à confirmer (CAHIER_DES_CHARGES.md §6).
  - Politique de couverture de tests chiffrée : non définie par le projet, volontairement omise.
- Source: CLAUDE.md et CAHIER_DES_CHARGES.md (aucune entrée utilisateur fournie).
- Template resolver script not run (denied by permission classifier); core template read directly
  (.constitution-template.json: source "core", no preset/extension overrides).
-->
# Gremlin Kitchen Constitution

## Core Principles

### I. Tranches verticales démontrables
Chaque jalon (24h, 48h, 72h) MUST livrer une application complète, exécutable en local et
démontrable de bout en bout, avec un critère de sortie vérifiable. Une fonctionnalité MUST NOT
être répartie en couches horizontales livrées séparément (tout le back, puis tout le front).
Le contrat back/front MUST être figé au début du jalon 24h et tout changement ultérieur MUST être
explicite et documenté.
Rationale : le projet dure une semaine à 3 développeurs ; une appli démontrable à chaque jalon
limite le risque d'intégration tardive.

### II. LLM derrière une interface (NON-NEGOTIABLE)
Tout appel au LLM MUST passer par une interface dédiée, afin de changer de modèle sans modifier
le reste du code. Les tests automatisés MUST simuler cette interface par des mocks : un test
automatisé MUST NOT appeler un LLM réel, avec ou sans clé configurée. Les recettes MUST être
générées uniquement par le LLM ; une API de catalogue de recettes MUST NOT être utilisée.
Rationale : le modèle (Nova Lite a priori) n'est pas définitif, et les tests doivent être
déterministes, gratuits et hors-ligne.

### III. Réponses LLM non fiables, sécurité alimentaire côté back
Les réponses du LLM MUST être traitées comme non fiables : le JSON structuré MUST être validé et
une nouvelle tentative MUST être prévue en cas de réponse invalide. Le contrôle des allergènes
déclarés MUST être effectué côté back, indépendamment du LLM : une recette contenant un allergène
déclaré MUST être rejetée.
Rationale : une allergie déclarée ne doit jamais apparaître dans une recette proposée (critère de
sortie du jalon 48h) ; on ne peut pas s'en remettre au seul modèle.

### IV. Tests et spec-driven development
Le développement MUST suivre le workflow spec-driven (spec-kit) : spécification, plan, tâches,
puis implémentation. Chaque règle d'une spec MUST être couverte par au moins un test. Le code
métier MUST être livré avec ses tests unitaires ; les parcours utilisateur MUST être couverts par
des tests d'intégration ou e2e. Les tests MUST passer avant toute fusion.
Rationale : la méthode retenue au cahier des charges est « sdd, tests et code propre ».

### V. Code propre et conventions
Tous les identifiants (variables, méthodes, classes, tests) MUST être en anglais ; la
documentation et les messages de commit MUST être en français. Le back (Java / Spring Boot) MUST
respecter le Clean Code (noms explicites, fonctions courtes, responsabilité unique) et Effective
Java 3e édition. Le front (Angular) MUST respecter l'architecture décrite dans CLAUDE.md :
features autonomes chargées en lazy loading, composants de rendu uniquement, logique et appels
HTTP dans des services, état géré par des services à signals (état privé, exposé en lecture
seule, mutations uniquement via les méthodes du service).
Rationale : trois développeurs et des agents doivent produire un code homogène et relisible.

## Contraintes techniques

- Application web **Angular + Spring Boot**, exécution **en local uniquement** : pas de Docker,
  de déploiement ni d'AWS.
- Base de données embarquée (H2 proposée, à confirmer) ; aucune base externe à installer.
- Le lancement local MUST rester simple (une procédure documentée par partie).
- Un secret (clé d'API du LLM, etc.) MUST NOT être commité.

## Workflow de développement

- Les agents (sous-agents compris) MUST NOT commiter sans la permission explicite de leur
  utilisateur.
- Les skills `speckit-*` structurent le travail : `constitution` → `specify` → `clarify`
  (optionnel) → `plan` → `tasks` → `checklist`/`analyze` (optionnels) → `implement`, plus
  `converge` pour ajouter les tâches restantes.
- En cas de contexte insuffisant, un agent MUST poser des questions précises ou proposer des
  options recommandées plutôt que deviner, et MUST réutiliser le code existant avant d'en créer.
- Les commits MUST suivre le format conventionnel déjà en usage (`feat:`, `docs:`, ...), en français.

## Governance

Cette constitution prévaut sur les autres pratiques du projet. Un amendement MUST être proposé
par une modification de ce fichier, validé par les trois développeurs, avec mise à jour de la
version et du rapport de synchronisation, et, si nécessaire, un plan de migration du code existant.

Versionnement sémantique : MAJOR pour la suppression ou la redéfinition incompatible d'un
principe ; MINOR pour l'ajout d'un principe ou une extension substantielle ; PATCH pour les
clarifications et corrections de forme.

Conformité : chaque spec, plan et revue de code MUST vérifier le respect de cette constitution ;
toute dérogation MUST être justifiée par écrit. Le guide de développement courant est CLAUDE.md.

**Version**: 2.0.0 | **Ratified**: 2026-11-23 | **Last Amended**: 2026-11-24
