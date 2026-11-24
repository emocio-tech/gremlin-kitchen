# Phase 0 Research: Squelette technique et lancement local

## Versions et outillage backend

**Decision**: Java 25 (LTS) + Spring Boot 4.1.x, construit avec Maven (`pom.xml`, `mvnw` fourni).

**Rationale**: Java 25 (sortie le 16/09/2025) est la LTS courante — Oracle recommande explicitement
de migrer de Java 21 vers 25, et Java 21, bien que toujours supporté, n'est plus la dernière LTS.
La ligne Spring Boot 3.x est en fin de support open source depuis le 30/06/2026 ; Spring Boot 4.1
est la version actuellement supportée (support Java 17 à 25) et c'est elle qui doit servir de socle
à un nouveau projet, pour ne pas démarrer directement sur une ligne déjà EOL. Spring Boot fournit
`spring-boot-starter-actuator` pour une vérification de santé standard (`/actuator/health`) sans
code à écrire, et `spring-boot-starter-data-jpa` + le pilote H2 pour une base embarquée prête à
l'emploi sans configuration manuelle (FR-002, FR-003). Maven est choisi plutôt que Gradle car le
wrapper (`mvnw`/`mvnw.cmd`) évite toute installation locale d'outil de build, ce qui simplifie la
procédure documentée (FR-006, FR-007) et fonctionne hors-ligne après le premier `mvn install` avec
le dépôt local déjà peuplé.

**Alternatives considered**:
- Spring Boot 3.4.x/3.5.x : rejeté, cette ligne est en fin de support OSS depuis le 30/06/2026 ;
  démarrer un projet neuf dessus créerait une dette de migration immédiate.
- Gradle : équivalent fonctionnellement, mais pas de gain net ici ; Maven est plus répandu dans les
  tutoriels Spring Boot et réduit la charge cognitive pour une équipe qui découvre le projet.
- Exposer un endpoint de santé « maison » plutôt que l'Actuator : rejeté, ré-implémenterait ce que
  Spring fournit déjà, contraire au principe DRY des consignes globales.

**Point de vigilance** : Spring Boot 4 introduit des changements significatifs par rapport à la
ligne 3.x (Jackson 3 — package `tools.jackson` au lieu de `com.fasterxml.jackson` pour une bonne
partie de l'API —, renommage de certains starters, nouveaux défauts Spring Security 7, baseline
Jakarta EE 11). Comme ce squelette démarre le projet from scratch, cela n'impose aucune migration ;
mais si une documentation Spring Boot 3.x est consultée en cours d'implémentation, vérifier qu'elle
s'applique bien à la 4.x.

## Versions et outillage frontend

**Decision**: Angular 22 (CLI, composants standalone, zoneless par défaut, OnPush par défaut) +
Node.js 24 LTS, tests via Vitest (défaut généré par `ng new` depuis Angular 21, conservé en 22).

**Rationale**: Angular 22 (sorti le 3 juin 2026) est la version majeure activement supportée au
moment du plan (support actif jusqu'à 2027-06, LTS jusqu'à 2028-06) ; Angular 21 est déjà passé en
LTS. Angular 22 rend le mode zoneless et la détection de changement OnPush par défaut pour les
nouveaux composants, ce qui réduit encore le code de gestion d'état implicite à comprendre pour
une équipe qui découvre Angular, et renforce l'alignement avec la gestion d'état par signals
(requis par CLAUDE.md). Node 24 LTS couvre la plage supportée (Angular 22 abandonne le support de
Node 20). `ng new` conserve Vitest par défaut (hérité d'Angular 21) ; garder le défaut évite une
configuration manuelle et aligne le squelette sur l'outillage que l'équipe retrouvera en suivant
la documentation officielle Angular.

**Alternatives considered**:
- Angular 19, 20 ou 21 : rejeté, ce sont des versions majeures antérieures (21 est déjà en LTS, plus
  en support actif) sans justification de rester en retard alors que ce squelette démarre le projet
  from scratch ; aucune dépendance existante ne contraint à une version plus ancienne.
- Jasmine/Karma (au lieu du défaut Vitest) : rejeté, irait à l'encontre du principe DRY des
  consignes globales (réutiliser l'outillage déjà fourni plutôt que remplacer un choix par défaut
  sans raison) et de Karma qui est en voie de dépréciation dans l'écosystème Angular.
- React/Vue : hors sujet, la stack Angular est actée par la constitution (principe V) et le cahier
  des charges.

**Note de vigilance** : les versions majeures des frameworks évoluent vite (un cycle tous les ~6 à
12 mois). Cette décision doit être revérifiée si l'implémentation de cette feature démarre
significativement après la date de ce plan (2026-11-24).

## Base de données embarquée

**Decision**: H2 en mode fichier (`jdbc:h2:file:./backend/data/gremlin-kitchen`), créée et migrée
automatiquement au démarrage par Spring Boot/Hibernate (`ddl-auto=update` pour ce squelette, sans
schéma métier).

**Rationale**: Confirme la proposition du cahier des charges (§6, « base embarquée pour le POC »).
Le mode fichier (plutôt qu'en mémoire) permet au deuxième lancement du serveur de retrouver un état
stable sans manipulation manuelle (edge case du spec : « deuxième lancement »), tout en restant
sans aucune installation externe. Le dossier `data/` est ignoré par git (FR-011).

**Alternatives considered**:
- H2 en mémoire pure (`jdbc:h2:mem:...`) : rejeté, les données seraient perdues à chaque redémarrage,
  ce qui ne sert pas les features suivantes (garde-manger) qui devront persister un état.
- SQLite : alternative embarquée viable, mais H2 s'intègre plus directement avec Spring Data JPA et
  est explicitement proposée au cahier des charges ; pas de raison de diverger.

## Vérification de santé exposée à l'interface

**Decision**: Le frontend interroge `GET /api/health`, qui délègue en interne à l'état de santé
Spring Boot Actuator (`/actuator/health`) mais expose une réponse minimale et stable
(`{"status": "UP" | "DOWN"}`) pensée pour l'UI plutôt que le format verbeux natif de l'Actuator.

**Rationale**: Découple le contrat consommé par l'interface (FR-003, FR-004) du format interne de
l'Actuator, qui peut évoluer avec les dépendances Spring Boot. Garde un contrat simple et stable,
conforme au principe « contrat back/front figé » (constitution, principe I) dès cette première
tranche.

**Alternatives considered**:
- Appeler directement `/actuator/health` depuis le frontend : rejeté, couplerait l'UI au format
  interne de l'Actuator (qui inclut des détails de composants internes, pas nécessaires ici) et
  rendrait le contrat moins stable pour les features suivantes.

## Gestion de l'état « vérification en cours / disponible / indisponible » côté interface

**Decision**: Un service `HealthService` (`core/health/`, `providedIn: 'root'`) expose un signal
en lecture seule avec trois valeurs (`checking`, `up`, `down`), met à jour l'état via `HttpClient`
vers `GET /api/health`, avec un timeout court (ex. 3 s) qui bascule sur `down` si aucune réponse
n'arrive à temps.

**Rationale**: Répond à FR-004, FR-005 et à l'edge case « serveur lent à répondre » ainsi qu'à
SC-006 (bascule en moins de 5 s). Le service est global (`core/`) car l'état de santé est une
donnée transverse potentiellement réutilisée par d'autres features plus tard, conformément à la
convention CLAUDE.md (service global dans `core/`, `providedIn: 'root'`).

**Alternatives considered**:
- État géré directement dans le composant `HomeComponent` : rejeté, violerait la convention
  « logique métier et appels HTTP dans des services, composants dumb » de CLAUDE.md.

## Secrets et configuration locale

**Decision**: Aucun secret nécessaire pour ce squelette (pas d'appel LLM). `application.properties`
ne contient aucune valeur sensible ; un fichier `.env.example` existe déjà au niveau racine (voir
`.gitignore`) comme convention pour les secrets locaux futurs (clé LLM, feature 004+).

**Rationale**: Couvre FR-011 et User Story 3 sans introduire de mécanisme supplémentaire : la
convention `.env` / `.env.example` est déjà actée dans le `.gitignore` du dépôt.

**Alternatives considered**: Aucune, rien à trancher pour cette feature (pas de secret à gérer).

## Résolution des inconnues

Aucun `NEEDS CLARIFICATION` ne subsiste dans le Technical Context : toutes les décisions ci-dessus
couvrent langage/version, dépendances, stockage, tests, plateforme cible, type de projet, objectifs
de performance, contraintes et portée.
