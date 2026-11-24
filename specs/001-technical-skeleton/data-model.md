# Data Model: Squelette technique et lancement local

Cette feature ne persiste aucune donnée métier (voir spec, *Key Entities* : « Aucune donnée métier
n'est persistée dans cette feature »). La base H2 embarquée est initialisée et accessible, mais
sans schéma métier à ce stade ; elle sert uniquement à prouver que le serveur démarre avec une
base prête à l'emploi (FR-002).

## Entité transverse : Statut du serveur

Valeur calculée à la demande, non persistée, échangée entre le serveur et l'interface.

| Champ | Type | Valeurs possibles | Description |
|---|---|---|---|
| `status` | enum (string) | `UP`, `DOWN` | Disponibilité du serveur, telle que restituée par `GET /api/health`. |

Côté interface, l'état affiché ajoute une troisième valeur locale qui n'existe pas côté serveur :

| Champ | Type | Valeurs possibles | Description |
|---|---|---|---|
| `healthState` | enum (string) | `checking`, `up`, `down` | État affiché sur la page d'accueil : `checking` tant que la première réponse (ou un timeout) n'est pas arrivée, puis `up`/`down` selon la réponse de `GET /api/health` ou l'absence de réponse. |

Pas de relations, pas de transitions d'état complexes : `checking` → (`up` | `down`), puis chaque
nouvel appel repart de l'état précédent et le remplace directement par `up` ou `down` (pas de retour
à `checking` après le premier chargement, sauf rechargement de la page).

## Schéma H2

Aucune table métier définie par cette feature. Hibernate (`ddl-auto=update`) initialise uniquement
le schéma technique nécessaire à Spring Boot (aucune entité `@Entity` n'est déclarée ici). Les
features suivantes (garde-manger, recettes) ajouteront leurs propres entités sans remettre en
cause cette base.
