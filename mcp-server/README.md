# Serveur MCP Gremlin Kitchen

Module séparé du back et du front. Il expose à un agent (Claude Code, Claude Desktop...) le garde-manger et la liste d'allergènes de l'utilisateur, en appelant l'API HTTP du back (`contract/openapi.yaml`, inchangé). Transport : **stdio**. Aucun outil de recettes.

## Prérequis

- Java 25 (le wrapper Maven `./mvnw` est fourni).
- Le back démarré : `./mvnw spring-boot:run` depuis `backend/` (vérification : `curl http://localhost:8080/api/health`).

## Construire

Depuis `mcp-server/` :

```bash
./mvnw clean package
```

Le jar produit est `target/mcp-server-0.0.1-SNAPSHOT.jar`. Tests seuls : `./mvnw test`.

## Déclarer le serveur dans un agent

Le serveur se lance avec `java -jar`. Utiliser le **chemin absolu** du jar. L'URL du back est configurable par la propriété `gremlinkitchen.api.base-url` (défaut `http://localhost:8080`).

### Claude Code (`.mcp.json`)

```json
{
  "mcpServers": {
    "gremlin-kitchen": {
      "type": "stdio",
      "command": "java",
      "args": [
        "-jar",
        "C:/chemin/absolu/vers/gremlin-kitchen/mcp-server/target/mcp-server-0.0.1-SNAPSHOT.jar",
        "--gremlinkitchen.api.base-url=http://localhost:8080"
      ]
    }
  }
}
```

Vérifier la connexion avec la commande `/mcp` : 7 outils doivent apparaître.

### Claude Desktop (`claude_desktop_config.json`)

```json
{
  "mcpServers": {
    "gremlin-kitchen": {
      "command": "java",
      "args": [
        "-jar",
        "C:/chemin/absolu/vers/gremlin-kitchen/mcp-server/target/mcp-server-0.0.1-SNAPSHOT.jar",
        "--gremlinkitchen.api.base-url=http://localhost:8080"
      ]
    }
  }
}
```

Redémarrer Claude Desktop après modification. L'argument `--gremlinkitchen.api.base-url=...` peut être omis si le back tourne sur `http://localhost:8080`.

## Outils exposés

| Outil | Rôle |
| --- | --- |
| `list_pantry_ingredients` | Liste le garde-manger |
| `add_pantry_ingredient` | Ajoute un ingrédient (`name`, `quantity` > 0, `unit` : `g`, `kg`, `ml`, `l`, `tsp`, `tbsp`, `unit`) |
| `update_pantry_ingredient` | Modifie un ingrédient (`id` + au moins un de `name`, `quantity`, `unit`) |
| `delete_pantry_ingredient` | Supprime un ingrédient (`id`) |
| `list_allergens` | Liste les allergènes déclarés |
| `add_allergen` | Ajoute un allergène (sans effet s'il est déjà présent) |
| `remove_allergen` | Retire un allergène (erreur lisible s'il est absent) |

Détail : `specs/013-mcp-pantry-allergens/contracts/mcp-tools.md`.

## Exemples de demandes à l'agent

- « Liste mon garde-manger »
- « Ajoute 500 g de farine »
- « Mets la farine à 1 kg »
- « Supprime la farine »
- « Je suis allergique aux arachides »
- « Retire le gluten de mes allergènes »

Les ingrédients ajoutés disparaissent au redémarrage du back (jeu de départ rechargé) ; les allergènes restent mémorisés.

## Journal

Stdout est réservé au protocole MCP : le serveur n'y écrit **rien** d'autre. Le journal va dans un fichier, `mcp-server.log`, créé dans le répertoire de travail de l'agent au lancement du serveur. C'est le premier endroit à consulter en cas de problème.

## Dépannage

- **« application injoignable »** : le back n'est pas démarré ou n'écoute pas à l'adresse configurée. Lancer `./mvnw spring-boot:run` depuis `backend/`, vérifier `curl http://localhost:8080/api/health`, ou corriger `gremlinkitchen.api.base-url` si le back utilise un autre port.
- **Le serveur n'apparaît pas dans l'agent** : vérifier que le jar existe (`./mvnw clean package`), que le chemin est absolu, que `java -version` indique 25, puis consulter `mcp-server.log`.
- **Un outil renvoie une erreur de validation** : le message indique les règles et unités valides ; corriger la demande.
