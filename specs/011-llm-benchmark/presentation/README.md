# Support de présentation du benchmark LLM

Page autonome, pensée pour se lire de haut en bas sans commentaire (pas de slides) : sommaire, contexte (question, critère, méthode), démarche en 3 étapes (entonnoir 5 → 3 → 1 avec le motif à chaque palier), trois chiffres clés, deux graphiques (effet de la contrainte dans le prompt, fiabilité par modèle), un exemple concret avant/après, un tableau de verdicts, une section « Protocole et prompts utilisés » (les 4 scénarios, les prompts utilisateur avec et sans contrainte, le prompt système) et la conclusion. Mode clair et sombre (bouton « Thème »), infobulles au survol, vue en tableau sous chaque graphique, adaptée au téléphone.

Les prompts affichés sont les textes exacts envoyés aux modèles : le prompt système est lu dans `../llm-bench.ps1`, les prompts utilisateur dans les fichiers bruts de résultats.

## Fichiers

| Fichier | Rôle |
|---|---|
| `index.html` | La page. Double-clic pour l'ouvrir dans le navigateur, puis capture d'écran dans les slides. |
| `benchmark-data.json` | Les chiffres (source des données). |
| `benchmark-data.js` | Même contenu que le JSON, chargé par la page (permet l'ouverture en double-clic, sans serveur). |
| `generate-benchmark-data.ps1` | Génère les deux fichiers de données depuis les `summary.csv` du benchmark. |

## Régénérer les chiffres

Après un nouveau run de `../llm-bench.ps1` (dossiers `results/<horodatage>/`) :

```
pwsh -File generate-benchmark-data.ps1 -Tour1Dir <dossier tour 1> -Tour2Dir <dossier tour 2> -GuardDirs <dossier garde-fous 1>,<dossier garde-fous 2>
```

- Tour 1 : 5 modèles, prompt avec contrainte.
- Tour 2 : modèles finalistes, lancé avec `-IncludeBase` (pièges avec et sans contrainte).
- Garde-fous (optionnel) : dossiers des runs `llm-bench.ps1 -Guard` (`guard-summary.csv`), fusionnés. Sans `-GuardDirs`, la section « Et avec des garde-fous ? » est vide.

Les verdicts et remarques par modèle (éliminé, en course, choisi) sont écrits dans `generate-benchmark-data.ps1` (`$modelMeta`) : à ajuster si le choix change.

## À savoir

- Les trois recettes de l'exemple avant/après sont de vraies réponses de Nova 2 Lite (tour 2), **choisies à la main** dans `generate-benchmark-data.ps1` (`$exampleSpecs` : scénario, variante, essai, numéro de recette). Seuls les ingrédients sont affichés. Si tu relances le benchmark, vérifie que les recettes choisies illustrent toujours le propos.
- Le bloc « En bref » en haut de page et les motifs d'élimination de l'entonnoir (champ `note` de chaque modèle, dans `$modelMeta`) sont rédigés à la main : à relire si le choix du modèle change.
- La latence, les ingrédients hors stock et les essais propres du tableau viennent du tour 1 uniquement (même protocole pour les 5 modèles).
- Les ingrédients hors stock varient beaucoup d'un tour à l'autre (3 essais par cas) : à présenter comme une tendance, pas comme une mesure précise.
- Limites complètes : `../benchmark-results.md`.
