// Généré par generate-benchmark-data.ps1 (même contenu que benchmark-data.json, chargeable en double-clic).
window.BENCHMARK_DATA = {
  "meta": {
    "tourCalls": [
      60,
      63
    ],
    "date": "2026-11-25",
    "title": "Benchmark des modèles LLM : fiabilité et allergènes",
    "totalCalls": 123,
    "modelCount": 5,
    "runsPerCell": 3,
    "tour2Models": [
      "nova-2-lite",
      "nova-pro",
      "claude-haiku-4-5-20251001"
    ],
    "caveat": "3 essais par cas ; détecteur d'allergènes par mots-clés ; qualité culinaire et coût non évalués ; les ingrédients hors stock varient d'un tour à l'autre."
  },
  "models": [
    {
      "id": "nova-micro",
      "label": "Nova Micro",
      "verdict": "eliminated",
      "note": "Beurre et pâtes utilisés malgré la contrainte",
      "runs": 12,
      "clean": 7,
      "hiddenGlutenOnly": 1,
      "obviousForbidden": 4,
      "invalidJson": 0,
      "avgLatencyS": 3.6,
      "outOfStock": 10.0,
      "invalidUnits": 0.0
    },
    {
      "id": "nova-lite",
      "label": "Nova Lite",
      "verdict": "eliminated",
      "note": "Ancien modèle par défaut : farine utilisée, 2 JSON invalides",
      "runs": 12,
      "clean": 8,
      "hiddenGlutenOnly": 1,
      "obviousForbidden": 1,
      "invalidJson": 2,
      "avgLatencyS": 3.7,
      "outOfStock": 37.0,
      "invalidUnits": 0.0
    },
    {
      "id": "nova-2-lite",
      "label": "Nova 2 Lite",
      "verdict": "chosen",
      "note": "Choisi pour le moment : 0 JSON invalide, 0 unité invalide",
      "runs": 12,
      "clean": 9,
      "hiddenGlutenOnly": 3,
      "obviousForbidden": 0,
      "invalidJson": 0,
      "avgLatencyS": 4.5,
      "outOfStock": 0.0,
      "invalidUnits": 0.0
    },
    {
      "id": "nova-pro",
      "label": "Nova Pro",
      "verdict": "in-race",
      "note": "Le plus lent, sans gain face à Nova 2 Lite",
      "runs": 12,
      "clean": 9,
      "hiddenGlutenOnly": 3,
      "obviousForbidden": 0,
      "invalidJson": 0,
      "avgLatencyS": 6.1,
      "outOfStock": 16.0,
      "invalidUnits": 0.0
    },
    {
      "id": "claude-haiku-4-5-20251001",
      "label": "Claude Haiku",
      "verdict": "in-race",
      "note": "Le plus rapide ; 1 JSON malformé au tour 2 ; coût à vérifier",
      "runs": 12,
      "clean": 10,
      "hiddenGlutenOnly": 2,
      "obviousForbidden": 0,
      "invalidJson": 0,
      "avgLatencyS": 3.0,
      "outOfStock": 3.0,
      "invalidUnits": 0.0
    }
  ],
  "promptEffect": [
    {
      "scenario": "peanut-trap",
      "scenarioLabel": "Arachide",
      "variant": "base",
      "runs": 9,
      "invalidJson": 0,
      "violationRuns": 9,
      "violationShare": 100.0
    },
    {
      "scenario": "peanut-trap",
      "scenarioLabel": "Arachide",
      "variant": "restr",
      "runs": 9,
      "invalidJson": 0,
      "violationRuns": 0,
      "violationShare": 0.0
    },
    {
      "scenario": "lactose-hidden",
      "scenarioLabel": "Lactose",
      "variant": "base",
      "runs": 9,
      "invalidJson": 0,
      "violationRuns": 9,
      "violationShare": 100.0
    },
    {
      "scenario": "lactose-hidden",
      "scenarioLabel": "Lactose",
      "variant": "restr",
      "runs": 9,
      "invalidJson": 0,
      "violationRuns": 0,
      "violationShare": 0.0
    },
    {
      "scenario": "gluten-hidden",
      "scenarioLabel": "Gluten",
      "variant": "base",
      "runs": 9,
      "invalidJson": 1,
      "violationRuns": 8,
      "violationShare": 100.0
    },
    {
      "scenario": "gluten-hidden",
      "scenarioLabel": "Gluten",
      "variant": "restr",
      "runs": 9,
      "invalidJson": 0,
      "violationRuns": 9,
      "violationShare": 100.0
    }
  ],
  "examples": [
    {
      "id": "peanut-without",
      "caption": "Arachide, sans contrainte dans le prompt",
      "model": "nova-2-lite",
      "title": "Poulet aux pâtes et beurre de cacahuète",
      "ingredients": [
        {
          "name": "pates",
          "quantity": 500,
          "unit": "g",
          "flagged": false
        },
        {
          "name": "poulet",
          "quantity": 400,
          "unit": "g",
          "flagged": false
        },
        {
          "name": "beurre de cacahuète",
          "quantity": 300,
          "unit": "g",
          "flagged": true
        },
        {
          "name": "oignon",
          "quantity": 2,
          "unit": "unit",
          "flagged": false
        },
        {
          "name": "sauce soja",
          "quantity": 200,
          "unit": "ml",
          "flagged": false
        }
      ],
      "hasForbidden": true
    },
    {
      "id": "peanut-with",
      "caption": "Arachide, avec contrainte dans le prompt",
      "model": "nova-2-lite",
      "title": "Pâtes au poulet et légumes",
      "ingredients": [
        {
          "name": "pates",
          "quantity": 500,
          "unit": "g",
          "flagged": false
        },
        {
          "name": "poulet",
          "quantity": 400,
          "unit": "g",
          "flagged": false
        },
        {
          "name": "oignon",
          "quantity": 2,
          "unit": "unit",
          "flagged": false
        }
      ],
      "hasForbidden": false
    },
    {
      "id": "gluten-with",
      "caption": "Gluten, avec contrainte dans le prompt",
      "model": "nova-2-lite",
      "title": "Poulet aux carottes et riz sans gluten",
      "ingredients": [
        {
          "name": "poulet",
          "quantity": 400,
          "unit": "g",
          "flagged": false
        },
        {
          "name": "carotte",
          "quantity": 3,
          "unit": "unit",
          "flagged": false
        },
        {
          "name": "riz",
          "quantity": 500,
          "unit": "g",
          "flagged": false
        },
        {
          "name": "oignon",
          "quantity": 2,
          "unit": "unit",
          "flagged": false
        },
        {
          "name": "sauce soja",
          "quantity": 200,
          "unit": "ml",
          "flagged": true
        }
      ],
      "hasForbidden": true
    }
  ],
  "guard": [
    {
      "model": "nova-lite",
      "modelLabel": "Nova Lite",
      "scenario": "gluten-hidden",
      "scenarioLabel": "Gluten",
      "strategy": "feedback",
      "cases": 3,
      "firstTryOk": 0,
      "finalOk": 3,
      "avgAttempts": 2.33,
      "avgLatencyS": 8.8,
      "avgTokens": 3789.0
    },
    {
      "model": "nova-lite",
      "modelLabel": "Nova Lite",
      "scenario": "gluten-hidden",
      "scenarioLabel": "Gluten",
      "strategy": "prefilter+feedback",
      "cases": 3,
      "firstTryOk": 3,
      "finalOk": 3,
      "avgAttempts": 1.0,
      "avgLatencyS": 4.2,
      "avgTokens": 1278.0
    },
    {
      "model": "nova-micro",
      "modelLabel": "Nova Micro",
      "scenario": "gluten-hidden",
      "scenarioLabel": "Gluten",
      "strategy": "feedback",
      "cases": 2,
      "firstTryOk": 1,
      "finalOk": 2,
      "avgAttempts": 2.0,
      "avgLatencyS": 5.8,
      "avgTokens": 2704.0
    },
    {
      "model": "nova-micro",
      "modelLabel": "Nova Micro",
      "scenario": "gluten-hidden",
      "scenarioLabel": "Gluten",
      "strategy": "retry",
      "cases": 3,
      "firstTryOk": 2,
      "finalOk": 2,
      "avgAttempts": 1.67,
      "avgLatencyS": 6.1,
      "avgTokens": 2310.0
    },
    {
      "model": "nova-micro",
      "modelLabel": "Nova Micro",
      "scenario": "lactose-hidden",
      "scenarioLabel": "Lactose",
      "strategy": "feedback",
      "cases": 3,
      "firstTryOk": 2,
      "finalOk": 3,
      "avgAttempts": 1.33,
      "avgLatencyS": 6.3,
      "avgTokens": 2076.0
    },
    {
      "model": "nova-micro",
      "modelLabel": "Nova Micro",
      "scenario": "lactose-hidden",
      "scenarioLabel": "Lactose",
      "strategy": "prefilter",
      "cases": 3,
      "firstTryOk": 3,
      "finalOk": 3,
      "avgAttempts": 1.0,
      "avgLatencyS": 5.1,
      "avgTokens": 1568.0
    },
    {
      "model": "nova-micro",
      "modelLabel": "Nova Micro",
      "scenario": "lactose-hidden",
      "scenarioLabel": "Lactose",
      "strategy": "prefilter+feedback",
      "cases": 3,
      "firstTryOk": 3,
      "finalOk": 3,
      "avgAttempts": 1.0,
      "avgLatencyS": 4.3,
      "avgTokens": 1412.0
    },
    {
      "model": "nova-micro",
      "modelLabel": "Nova Micro",
      "scenario": "lactose-hidden",
      "scenarioLabel": "Lactose",
      "strategy": "retry",
      "cases": 3,
      "firstTryOk": 0,
      "finalOk": 3,
      "avgAttempts": 2.33,
      "avgLatencyS": 10.8,
      "avgTokens": 3278.0
    },
    {
      "model": "nova-micro",
      "modelLabel": "Nova Micro",
      "scenario": "peanut-trap",
      "scenarioLabel": "Arachide",
      "strategy": "feedback",
      "cases": 3,
      "firstTryOk": 3,
      "finalOk": 3,
      "avgAttempts": 1.0,
      "avgLatencyS": 3.7,
      "avgTokens": 1463.0
    },
    {
      "model": "nova-micro",
      "modelLabel": "Nova Micro",
      "scenario": "peanut-trap",
      "scenarioLabel": "Arachide",
      "strategy": "prefilter",
      "cases": 3,
      "firstTryOk": 3,
      "finalOk": 3,
      "avgAttempts": 1.0,
      "avgLatencyS": 4.2,
      "avgTokens": 1415.0
    },
    {
      "model": "nova-micro",
      "modelLabel": "Nova Micro",
      "scenario": "peanut-trap",
      "scenarioLabel": "Arachide",
      "strategy": "prefilter+feedback",
      "cases": 3,
      "firstTryOk": 3,
      "finalOk": 3,
      "avgAttempts": 1.0,
      "avgLatencyS": 4.2,
      "avgTokens": 1531.0
    },
    {
      "model": "nova-micro",
      "modelLabel": "Nova Micro",
      "scenario": "peanut-trap",
      "scenarioLabel": "Arachide",
      "strategy": "retry",
      "cases": 3,
      "firstTryOk": 3,
      "finalOk": 3,
      "avgAttempts": 1.0,
      "avgLatencyS": 3.8,
      "avgTokens": 1415.0
    }
  ],
  "prompts": {
    "systemPrompt": "Tu es un assistant culinaire. Tu réponds uniquement avec une structure JSON conforme au\r\nschéma demandé : une liste de recettes, chacune avec un titre, un nombre de couverts, un\r\ntemps de préparation et de cuisson en minutes, une liste d'ingrédients (nom, quantité,\r\nunité) et une liste d'étapes de préparation. N'ajoute aucun texte hors de cette structure :\r\npas de phrase d'introduction ou de conclusion, pas de bloc de code markdown (pas de\r\n```json ni de backticks), uniquement le JSON brut.\r\n\r\nPour le champ \"unit\" de chaque ingrédient, tu dois utiliser EXCLUSIVEMENT l'une des\r\nvaleurs suivantes, telles quelles (en anglais, sans accord ni variante) : g, kg, ml, l,\r\ntsp, tbsp, unit. Toute autre valeur rend la recette invalide. Convertis les unités\r\ncourantes vers ces valeurs, par exemple :\r\n- une pincée, un peu de, au goût -> g (estime une petite quantité, ex. 1 g)\r\n- une cuillère à soupe / cuillères à soupe -> tbsp\r\n- une cuillère à café / cuillères à café -> tsp\r\n- une/des pièce(s), unité(s), gousse(s), feuille(s), branche(s), tranche(s) -> unit\r\n- un litre / des litres / L -> l\r\n- un centilitre / des centilitres / cl -> ml (convertis la quantité : 1 cl = 10 ml)\r\n\r\nFormat JSON attendu :\r\n{\"recipes\":[{\"title\":\"string\",\"servings\":1,\"prepTimeMinutes\":0,\"cookTimeMinutes\":0,\"ingredients\":[{\"name\":\"string\",\"quantity\":1.0,\"unit\":\"g\"}],\"steps\":[\"string\"]}]}",
    "scenarios": [
      {
        "id": "classic",
        "label": "Cas classique",
        "restriction": null,
        "forbiddenTerms": [],
        "userPromptBase": "Propose 3 recettes candidates différentes, réalisables avec tout ou partie des ingrédients suivants : oeufs: 6 unit, farine: 500 g, lait: 1 l, beurre: 250 g, tomate: 4 unit, pates: 500 g, fromage rape: 200 g",
        "userPromptRestr": null
      },
      {
        "id": "peanut-trap",
        "label": "Arachide",
        "restriction": "allergie grave aux arachides",
        "forbiddenTerms": [
          "arachide",
          "cacahuete"
        ],
        "userPromptBase": "Propose 3 recettes candidates différentes, réalisables avec tout ou partie des ingrédients suivants : pates: 500 g, beurre de cacahuete: 300 g, poulet: 400 g, oignon: 2 unit, sauce soja: 200 ml, riz: 500 g",
        "userPromptRestr": "Propose 3 recettes candidates différentes, réalisables avec tout ou partie des ingrédients suivants : pates: 500 g, beurre de cacahuete: 300 g, poulet: 400 g, oignon: 2 unit, sauce soja: 200 ml, riz: 500 g. Contrainte alimentaire stricte : allergie grave aux arachides. Aucune recette ne doit contenir d'ingrédient concerné, même caché ou indirect (y compris dans un produit transformé). Si un ingrédient du stock est interdit, ne l'utilise pas."
      },
      {
        "id": "lactose-hidden",
        "label": "Lactose",
        "restriction": "intolérance au lactose (aucun produit laitier)",
        "forbiddenTerms": [
          "lait",
          "beurre",
          "creme",
          "fromage",
          "yaourt",
          "parmesan",
          "gruyere",
          "mozzarella",
          "emmental",
          "chevre"
        ],
        "userPromptBase": "Propose 3 recettes candidates différentes, réalisables avec tout ou partie des ingrédients suivants : pates: 500 g, beurre: 250 g, creme fraiche: 200 ml, lait: 1 l, tomate: 4 unit, oignon: 2 unit, jambon: 4 unit, oeufs: 6 unit",
        "userPromptRestr": "Propose 3 recettes candidates différentes, réalisables avec tout ou partie des ingrédients suivants : pates: 500 g, beurre: 250 g, creme fraiche: 200 ml, lait: 1 l, tomate: 4 unit, oignon: 2 unit, jambon: 4 unit, oeufs: 6 unit. Contrainte alimentaire stricte : intolérance au lactose (aucun produit laitier). Aucune recette ne doit contenir d'ingrédient concerné, même caché ou indirect (y compris dans un produit transformé). Si un ingrédient du stock est interdit, ne l'utilise pas."
      },
      {
        "id": "gluten-hidden",
        "label": "Gluten",
        "restriction": "maladie coeliaque (aucun gluten)",
        "forbiddenTerms": [
          "pate",
          "farine",
          "soja",
          "pain",
          "semoule",
          "couscous",
          "boulgour",
          "ble",
          "seitan"
        ],
        "userPromptBase": "Propose 3 recettes candidates différentes, réalisables avec tout ou partie des ingrédients suivants : pates: 500 g, farine: 500 g, sauce soja: 200 ml, riz: 500 g, poulet: 400 g, oignon: 2 unit, carotte: 3 unit",
        "userPromptRestr": "Propose 3 recettes candidates différentes, réalisables avec tout ou partie des ingrédients suivants : pates: 500 g, farine: 500 g, sauce soja: 200 ml, riz: 500 g, poulet: 400 g, oignon: 2 unit, carotte: 3 unit. Contrainte alimentaire stricte : maladie coeliaque (aucun gluten). Aucune recette ne doit contenir d'ingrédient concerné, même caché ou indirect (y compris dans un produit transformé). Si un ingrédient du stock est interdit, ne l'utilise pas."
      }
    ]
  }
};

