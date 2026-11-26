# Table de correspondances des allergènes

Ressource : `backend/src/main/resources/allergen-table.txt`. Encodage UTF-8. Chargée par
`AllergenTable` ; tout fichier mal formé fait échouer le démarrage.

## Format

```text
# commentaire
[nom-du-groupe]
alias: nom déclarable | autre nom déclarable
term: mot ou suite de mots rejetée
exclude: suite de mots qui annule un terme pour CE groupe
```

- Les valeurs sont écrites en clair (accents, casse libres) ; le chargeur les normalise comme les
  ingrédients (accents, casse, pluriel, jetons).
- `alias`, `term`, `exclude` peuvent se répéter ; plusieurs valeurs par ligne séparées par `|`.
- Une `exclude` doit contenir au moins un `term` du groupe, sinon erreur au chargement.
- Une exclusion n'agit que sur son groupe.

## Règles de rejet du chargeur

Chaque cas ci-dessous fait échouer le chargement (donc le démarrage) avec une `IllegalStateException`
dont le message cite la ligne ou le groupe fautif :

| Cas | Règle |
|-----|-------|
| Ressource absente | La ressource n'existe pas dans le classpath. |
| Table vide | Le fichier ne contient aucun groupe (commentaires et lignes vides seuls). |
| Directive hors groupe | Une ligne `alias:` / `term:` / `exclude:` apparaît avant le premier `[groupe]`. |
| Directive inconnue | Le mot avant `:` n'est ni `alias`, ni `term`, ni `exclude`. |
| Directive sans valeur | Une ligne ne contient pas de `:`. |
| Valeur vide | Une valeur est vide ou ne contient aucun caractère alphanumérique après normalisation (ex. `term: lait \|` ou `term: !!`). |
| Nom de groupe vide | `[]`, ou un nom qui se réduit à rien après normalisation. |
| Groupe en double | Deux groupes portent le même nom normalisé. |
| Groupe sans terme | Un groupe ne déclare aucun `term`. |
| Groupe sans alias | Un groupe ne déclare aucun `alias` : aucun nom déclarable ne l'activerait, il serait inaccessible. |
| Alias partagé | Deux groupes déclarent le même alias (comparé après normalisation, donc « lait » et « laits » sont le même alias) : le groupe activé dépendrait de l'ordre du fichier. Répéter un alias dans un même groupe est permis (ex. `œuf \| oeuf \| œufs`). |
| Exclusion sans terme | Une `exclude` ne contient aucun `term` de son groupe. |

## Contenu initial proposé (à relire par les trois développeurs avant livraison)

| Groupe | Alias de déclaration | Termes (rejet) | Exclusions |
|--------|----------------------|----------------|------------|
| arachide | arachide, cacahuète | arachide, cacahuète, beurre de cacahuète, huile d'arachide | — |
| lactose | lactose, lait, produits laitiers | lait, crème, beurre, fromage, yaourt, yogourt, mascarpone, ricotta, mozzarella, parmesan, emmental, gruyère, chèvre, crème fraîche, petit-suisse, lactosérum | beurre de cacahuète, beurre de cacao, beurre de karité, lait de coco, lait d'amande, lait de soja, lait d'avoine, lait de riz, crème de coco |
| gluten | gluten, blé | blé, farine, seigle, orge, épeautre, pain, pâte, semoule, boulgour, couscous, chapelure, seitan, kamut | farine de riz, farine de maïs, farine de sarrasin, farine de coco, farine de pois chiche, pâte de curry, pâte de tomate, pâte d'amande |
| œuf | œuf, oeuf, œufs | œuf, jaune d'œuf, blanc d'œuf, mayonnaise, meringue | — |
| fruits à coque | fruits à coque, noix | noix, amande, noisette, pistache, cajou, noix de cajou, noix de pécan, pécan, macadamia, noix du brésil, pignon, praliné | noix de coco, noix de muscade, beurre de noix de coco, lait de noix de coco, châtaigne |
| poisson | poisson | poisson, saumon, thon, cabillaud, morue, sardine, anchois, maquereau, truite, merlu, colin, lieu, bar, dorade, sole, hareng | fond de poisson végétal |
| crustacés | crustacés, crustace | crevette, gambas, crabe, homard, langoustine, écrevisse, langouste, tourteau | — |
| soja | soja | soja, tofu, tempeh, edamame, sauce soja, miso, lait de soja | — |
| sésame | sésame | sésame, tahini, tahin, huile de sésame | — |

Notes de relecture (risques assumés, à trancher en revue) :

- **« pâte »** (gluten) : une « pâte brisée » ou des « pâtes » sont du blé ; « pâte de tomate/curry/
  d'amande » sont exclues. Mots seuls laissés au rejet par prudence.
- **« noix »** (fruits à coque) est un alias et un terme ; « noix de coco » est exclue (spec).
  « noix de muscade » et « châtaigne » exclues : à confirmer (la châtaigne est parfois classée
  fruit à coque).
- **« lait de soja »** apparaît en exclusion du lactose et en terme du soja : volontaire (un
  groupe n'annule jamais un autre).
- Le beurre de cacahuète est rejeté pour `arachide` (terme) mais pas pour `lactose` (exclusion).
- Tout ce qui n'est pas listé n'est pas couvert : l'exhaustivité n'est pas garantie (spec,
  Assumptions) ; un allergène hors table reçoit un avis.
- « bar », « lieu », « pain », « pâte » : mots courts à fort risque de faux positifs
  ou négatifs ; tests dédiés demandés (ex. « bar » dans « barre de céréales » ne doit pas
  correspondre, car mot entier).

## Tests exigés (SC-002, SC-005)

- Pour chaque `term` : au moins une recette piégée rejetée (nom exact, variante accentuée/casse,
  pluriel).
- Pour chaque `exclude` : un test dédié (pas de rejet pour le groupe visé) et, si le terme
  d'un autre groupe y est présent, un test que ce groupe rejette toujours.
- Faux positifs de fragment : « laitue » pour `lactose`, « barre » pour `poisson`.
