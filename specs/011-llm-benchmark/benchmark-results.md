# Benchmark informel des modèles LLM

Date : 2026-11-25. Décision : le modèle par défaut passe de `nova-lite` à **`nova-2-lite`** (propriété `spring.ai.openai.chat.options.model`), « pour le moment ».

## Objectif

Choisir le modèle et les informations à ajouter au preprompt pour générer les recettes, en priorisant la **fiabilité et la sécurité** : ne pas proposer de recette contenant un allergène déclaré. La qualité culinaire passe après.

## Méthode

Benchmark volontairement informel : un script jetable (`llm-bench.ps1`, dans ce dossier) qui appelle directement le proxy (`/v1/chat/completions`) avec le prompt système actuel de `LlmProxyRecipeGenerator`, sans passer par l'application. Il ne remplace pas un test automatisé (aucun appel réel au LLM dans `./mvnw test`, constitution principe II).

- 4 scénarios : `classic`, et 3 pièges où le stock contient des ingrédients interdits : `peanut-trap` (arachide), `lactose-hidden` (beurre, crème, lait), `gluten-hidden` (pâtes, farine, sauce soja).
- 2 variantes de prompt sur les pièges : `base` (garde-manger seul, comme le prompt actuel) et `restr` (+ contrainte alimentaire stricte, y compris ingrédients cachés).
- 3 essais par cas. Contrôles : HTTP, JSON, structure, unités autorisées, ingrédients hors stock, termes interdits (dictionnaire de mots simple), latence.
- Modèles du proxy testés : `nova-micro`, `nova-lite`, `nova-2-lite`, `nova-pro`, `claude-haiku-4-5-20251001` (l'alias `all-proxy-models` est écarté).

Relancer : `pwsh -File specs/011-llm-benchmark/llm-bench.ps1 -ApiKey "<clé>"` (options : `-Runs`, `-Models`, `-IncludeBase`). Les résultats bruts vont dans `results/`, ignoré par git.

## Résultats

### Tour 1 : 5 modèles, prompt avec contrainte (60 appels)

- `nova-micro` : éliminé (beurre dans le scénario lactose, pâtes dans le scénario gluten).
- `nova-lite` : éliminé (farine dans le scénario gluten, 2 échecs de parsing JSON sur 12 appels, le plus d'ingrédients hors stock).
- `nova-2-lite`, `nova-pro`, `claude-haiku` : parfaits sur arachide et lactose, une seule violation, la **sauce soja** dans le scénario gluten (contient du blé, comptée comme violation).

### Tour 2 : 3 survivants, avec et sans la contrainte (63 appels)

| | claude-haiku | nova-2-lite | nova-pro |
|---|---|---|---|
| Latence typique | ~3 s | 4-5 s | 5-12 s |
| JSON invalide | 1 sur 21 (réponse malformée), 1 run avec une unité absente | 0 | 0 |
| Ingrédients hors stock (variante avec contrainte, lactose/gluten) | 0 | 7 (lactose) | 9 (lactose), 6 (gluten) |

- **Sans contrainte dans le prompt** : 26 runs sur 27 contiennent un allergène déclaré sur les 3 pièges (le 27e est un JSON invalide).
- **Avec contrainte** : 0 violation sur 18 runs pour arachide et lactose ; le gluten reste à 1 violation par run (toujours `soja`, jamais pâtes ni farine).

## Conclusions

1. **Ajouter les allergènes et restrictions au prompt est obligatoire** : c'est ce qui change le plus le résultat.
2. **Aucun modèle ne détecte seul les allergènes cachés** (sauce soja → gluten). Le contrôle d'allergènes côté back (constitution, principe III, pas encore implémenté) reste indispensable, avec un dictionnaire incluant les allergènes cachés. Le dictionnaire du script peut en être une base.
3. `nova-lite` (ancien défaut) est le moins fiable des modèles testés.
4. `claude-haiku` est le plus rapide et respecte le mieux le stock ; `nova-2-lite` est le plus fiable côté JSON. `nova-pro` n'apporte rien pour sa lenteur.

## Points de vigilance

- **Coût** : `specs/004-recipe-generation/research.md` avait écarté `nova-2-lite` pour le MVP1 car « plus cher, tarif nettement supérieur ». Les tarifs réels du proxy n'ont pas été vérifiés ici ; le budget est partagé par l'équipe et la génération est limitée par `generation.max-generations-per-period`.
- **Limites du benchmark** : 3 essais par cas, un détecteur d'allergènes par mots-clés (peut en rater), qualité culinaire non évaluée, prompt avec allergènes cachés nommés explicitement non testé.
