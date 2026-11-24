# Recherche et décisions : contrat d'échange

Aucun point « NEEDS CLARIFICATION » ne subsiste. Les décisions 1, 2, 3, 4 et 5 ont été validées par l'utilisateur ; la 7 reprend la spec 004 ; les autres (6, 8, 9, 10) sont des propositions du plan, à relire avant le gel.

## 1. Format du contrat

- **Décision** : OpenAPI 3.1 écrit à la main (contract-first), schémas en JSON Schema 2020-12, exemples en fichiers JSON.
- **Justification** : source unique écrite avant le code (constitution I) ; OpenAPI 3.1 est aligné sur JSON Schema 2020-12, donc le même schéma valide les exemples côté Java et côté TypeScript (FR-012).
- **Alternatives écartées** : contrat généré par le code Spring (springdoc) : dépend d'un back qui n'existe pas, empêche le travail en parallèle ; JSON Schema seul + Markdown : endpoints et erreurs non vérifiables ; Markdown + types : pas de vérification commune.

## 2. Swagger UI

- **Décision** : page statique `contract/index.html` qui affiche `openapi.yaml` avec Swagger UI, servie localement (`npx http-server contract`), facultative et hors build et hors tests.
- **Justification** : lecture interactive du contrat sans coupler le contrat à un outil. La page ne s'ouvre pas en `file://` (le navigateur bloque le chargement du YAML), d'où le petit serveur local.
- **Alternatives** : extension VS Code OpenAPI (Swagger Viewer) en remplacement équivalent ; ni l'un ni l'autre n'est requis pour valider.

## 3. Emplacement

- **Décision** : `contract/` à la racine du dépôt.
- **Justification** : neutre pour le back et le front, lisible par les agents, pas de dépendance à la structure de la feature 001.

## 4. Champs inconnus

- **Décision** : le client (interface) ignore les champs inconnus d'une réponse du serveur ; les schémas n'utilisent pas `additionalProperties: false` sur les réponses. Pour la réponse du LLM, le serveur valide strictement les champs obligatoires et leurs types, et supprime les champs inconnus avant de les renvoyer.
- **Justification** : permet les ajouts compatibles de champs facultatifs (FR-016) sans casser l'interface.
- **Conséquence** : un champ inconnu n'est jamais une cause d'invalidité ; il n'y a donc pas d'exemple invalide pour ce cas, seulement un exemple valide qui en contient un.

## 5. Unités

- **Décision** : `g`, `kg`, `ml`, `l`, `tsp`, `tbsp`, `unit` (énumération fermée). Quantité : nombre strictement positif.
- **Justification** : jeu métrique simple, cuillères, et `unit` pour les pièces (œufs, oignons). Conversions simples g↔kg et ml↔l pour la feature 004.
- **Évolution** : les quantités approximatives (« une poignée ») sont prévues au jalon 72h, par ajout d'un champ facultatif ou d'une unité, avec entrée de CHANGELOG.

## 6. Validation mécanique

- **Décision** : un test de conformité dans chaque partie lit `contract/examples/manifest.json`, valide chaque exemple contre le schéma indiqué et compare au verdict attendu. Bibliothèque JSON Schema 2020-12 à choisir à l'implémentation de chaque côté (version à figer alors, une fois la feature 001 livrée).
- **Justification** : respecte FR-011/FR-012 et le critère SC-002 sans copie divergente.

## 7. Politique pour une recette invalide dans une réponse du LLM

- **Décision** : cohérente avec la spec 004 : la structure globale invalide (non JSON, `recipes` absent) rend la réponse invalide ; une recette individuellement invalide est écartée et les autres sont conservées. La réponse du serveur à l'interface ne contient que des recettes conformes. Zéro recette restante : erreur `GENERATION_IMPOSSIBLE`.
- **Précision** : le contrat de l'API décrit la réponse du serveur, donc la validité d'une *recette* y est binaire ; l'écartement est un comportement du serveur documenté, pas un cas de réponse de l'API.

## 8. Opérations, chemins et statuts HTTP

- **Décision** (proposition) :
  - `GET /api/pantry` → 200 `{ "ingredients": [...] }`, liste vide si garde-manger vide.
  - `POST /api/recipes/generate` avec corps `{}` → 200 `{ "recipes": [...] }` (1 à 3 recettes).
  - Erreurs, format `{ "code", "message" }` : `GENERATION_IMPOSSIBLE` → 422 ; `MODEL_RESPONSE_INVALID` → 502 ; `SERVICE_UNAVAILABLE` → 503.
  - La vérification de santé de la feature 001 n'est pas redéfinie.
- **Justification** : statuts distincts permettant à l'interface de réagir sans lire le message ; pas de versionnage d'URL (hors MVP1).
- **Alternatives** : `GET /api/recipes` pour générer (écarté : génération coûteuse et non idempotente) ; enveloppe `{ "error": {...} }` (écarté : plus lourd sans gain).

## 9. Limites de valeurs

- **Décision** (proposition) : 1 à 3 recettes par réponse (défaut de la spec 004) ; `title` 1 à 120 caractères ; `servings` entier 1 à 20 ; `prepTimeMinutes` et `cookTimeMinutes` entiers ≥ 0 ; `ingredients` et `steps` d'au moins 1 élément ; `name` et étapes non vides.
- **Justification** : bornes larges qui détectent les valeurs aberrantes du LLM sans rejeter les recettes plausibles.

## 10. Versionnement du contrat

- **Décision** : version sémantique dans `info.version` d'OpenAPI (1.0.0 au gel) ; `contract/CHANGELOG.md` avec, par entrée : version, date, motif, nature (compatible ou non), parties impactées. Un changement non compatible incrémente le MAJOR.
- **Règle de gel** : toute modification du contrat passe d'abord par une entrée de CHANGELOG, avant la modification du code concerné.
