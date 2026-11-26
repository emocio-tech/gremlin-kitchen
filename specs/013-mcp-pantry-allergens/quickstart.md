# Quickstart : valider le serveur MCP

Guide de validation de bout en bout. Contrat des outils : [contracts/mcp-tools.md](contracts/mcp-tools.md). Données : [data-model.md](data-model.md).

## Prérequis

- Java 25, back démarré : `./mvnw spring-boot:run` depuis `backend/` (`curl http://localhost:8080/api/health` répond).
- Specs 007 (CRUD garde-manger) et 009 (profil d'allergènes) livrées.
- Front facultatif : `ng serve` depuis `frontend/`, pour constater les changements à l'écran.

## 1. Construire et tester le serveur MCP

Depuis `mcp-server/` :

```bash
./mvnw clean package     # build
./mvnw test              # tests unitaires + test de protocole (sans LLM)
```

Attendu : tous les tests passent.

## 2. Déclarer le serveur dans un agent

Ajouter, dans la configuration MCP de l'agent (par exemple `.mcp.json` pour Claude Code), un serveur de type stdio qui lance le jar construit en 1 (`java -jar mcp-server/target/<jar>`). La syntaxe exacte sera documentée dans le README du module à l'implémentation (FR-016).

Attendu : l'agent liste 7 outils, chacun avec description et paramètres ; aucun outil de recettes.

## 3. Scénarios à jouer avec l'agent

| # | Demande à l'agent | Attendu |
|---|-------------------|---------|
| 1 | « Liste mon garde-manger » | même contenu que l'interface |
| 2 | « Ajoute 500 g de farine » | présente dans l'agent et dans l'interface |
| 3 | « Ajoute de la farine » (doublon) | message « existe déjà », liste inchangée |
| 4 | « Mets la farine à 1 kg » | quantité et unité mises à jour partout |
| 5 | « Supprime la farine » | disparue partout |
| 6 | « Supprime l'ingrédient inconnu » | message « introuvable » |
| 7 | « Ajoute -3 g de sel » | refus avec règles et unités valides |
| 8 | « Je suis allergique aux arachides » | allergène ajouté, anciens conservés |
| 9 | « Retire le gluten » | seul « gluten » retiré ; absent → message clair |
| 10 | Générer des recettes depuis l'interface | aucune recette avec « arachides » (spec 009) |
| 11 | Arrêter le back puis demander une liste | message « application injoignable » |

## 4. Fin

Les ingrédients ajoutés disparaissent au redémarrage du back (jeu de départ rechargé, spec 007) ; les allergènes restent mémorisés.
