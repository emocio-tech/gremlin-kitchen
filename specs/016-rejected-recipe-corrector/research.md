# Research: Correcteur de recettes rejetées

Les faits de code viennent d'une exploration du repo (non revérifiés ligne à ligne) ; les faits de bibliothèque de la documentation Spring AI 2.0 (via Context7). Les décisions `Dn` de la spec sont dans `docs/sdd/016-rejected-recipe-corrector/decisions-by-sdd.md`.

## R1 : Ordre entre relances du générateur et correcteur

- **Decision** : la boucle `attemptGeneration` (jusqu'à `maxAttempts`) reste inchangée ; le correcteur agit une fois la boucle terminée, sur les recettes rejetées du dernier essai exploitable, si D3 s'applique (au moins un rejet et moins de `recipesPerRequest` valides). Choix de l'assistante sur délégation de l'utilisatrice (réponse « relances d'abord, correcteur ensuite ») ; enregistré comme D17.
- **Rationale** : aucun changement du comportement existant (specs 009, 014, constitution III).
- **Alternatives considered** : correcteur sans relance (change la boucle `maxAttempts` et des tests existants) ; correcteur seulement pour allergène et stock (contredit D4).

## R2 : Choisir un autre modèle sans second client

- **Decision** : réutiliser le `ChatClient.Builder` existant et surcharger le modèle par appel via `OpenAiChatOptions.builder().model(...)`, la documentation Spring AI 2.0 décrivant cette surcharge par requête. Le nom du modèle vient d'une propriété de configuration. L'appel exact côté `ChatClient` (`.options(...)`) est à confirmer à l'implémentation.
- **Rationale** : même proxy, même clé, pas de second bean de client ni de qualifiers ; suit D8 (modèle configurable).
- **Alternatives considered** : second `ChatClient` entièrement configuré (plus de configuration pour le même proxy).

## R3 : Propriété du modèle du correcteur

- **Decision** : `generation.corrector-model` dans `GenerationProperties` (record, défaut `claude-haiku-4-5-20251001`), surchargeable dans `application.properties`, comme `spring.ai.openai.chat.options.model` l'est pour le générateur. Nom proposé par l'assistante (D8 le laissait au plan).
- **Rationale** : `GenerationProperties` porte déjà les réglages de génération et leurs défauts ; la clé API n'y entre pas.
- **Alternatives considered** : `spring.ai.openai.chat.options.corrector-model` (hors espace de noms Spring AI, trompeur).

## R4 : Conserver recette et raison des rejets

- **Decision** : `RecipeValidationResult.rejected` conserve la recette (aujourd'hui `recipe = null`) et porte la valeur fautive ; `RejectionReason` reçoit `ALLERGEN`. `AllergenGuard` expose l'allergène trouvé (le matcher le connaît déjà via `firstMatchingAllergen`), `PantryConsistencyChecker` l'ingrédient fautif. Pour une raison de structure, aucune valeur fautive n'existe (`validateStructure` n'indique pas le champ) : champ vide (D4).
- **Rationale** : réemploi des classes de contrôle existantes ; FR-001.
- **Alternatives considered** : nouveau type de rejet parallèle (duplique les contrôles).

## R5 : Journalisation

- **Decision** : un log par demande où le correcteur est appelé, au niveau INFO pour le résultat et WARN pour l'échec, avec les seuls compteurs et raisons de D14, via le logger déjà utilisé par `GenerationService`.
- **Rationale** : FR-011, aucune fuite de recette ni d'envie.

## R6 : Contrat d'API

- **Decision** : aucune entrée `contract/CHANGELOG.md` : statuts, codes d'erreur et schémas inchangés (D7, D10).
- **Rationale** : règle de gel ; un nouveau code serait MAJOR.
