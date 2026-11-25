# Research: Écran de génération de recettes

Les points laissés « au plan » par la spec et les choix techniques sont tranchés ici.

## 1. Comportement en cas d'échec avec des recettes déjà affichées

- **Decision**: conserver la liste précédente et afficher le message d'erreur au-dessus.
- **Rationale**: c'est le défaut de la spec ; l'utilisateur ne perd pas un résultat utile à cause d'un échec transitoire.
- **Alternatives**: retirer la liste (perte silencieuse, rejeté) ; retirer avec avertissement (plus de code pour aucun gain).

## 2. Étapes repliées ou dépliées

- **Decision**: tout affiché en permanence (cartes ouvertes, étapes en liste ordonnée `<ol>`).
- **Rationale**: 1 à 3 recettes seulement ; supprime l'état d'ouverture/fermeture et son accessibilité ; SC-003 (tous les champs visibles) est satisfait trivialement.
- **Alternatives**: `<details>` replié (champs non visibles par défaut, contredit SC-003).

## 3. Messages d'erreur français

- **Decision**: table dans `recipe-error-messages.ts` :
  - `GENERATION_IMPOSSIBLE` : « Impossible de créer des recettes avec ce garde-manger. Réessayez dans un instant. »
  - `MODEL_RESPONSE_INVALID` : « La réponse du générateur de recettes n'était pas exploitable. Réessayez. »
  - `SERVICE_UNAVAILABLE` : « Le service est indisponible pour le moment. Réessayez dans quelques instants. »
  - Cas générique (réponse non conforme, erreur inconnue) : « Une erreur est survenue. Réessayez. »
- **Rationale**: le `message` renvoyé par le back n'est jamais affiché tel quel (pourrait contenir du détail technique ; FR-006). Le texte dépend uniquement du `code`.
- **Alternatives**: afficher `ApiError.message` (rejeté : langue/détail non maîtrisés).

## 4. Correspondance échec réseau / HTTP → erreur

- **Decision**: statut 422 / 502 / 503 avec `code` connu → l'erreur du contrat ; erreur réseau (statut 0, serveur arrêté) ou 503 sans corps valide → `SERVICE_UNAVAILABLE` (scénario 4 de la story 3) ; tout autre cas (corps 200 non conforme, JSON invalide, `recipes` vide, code inconnu, autre statut) → erreur générique.
- **Rationale**: la spec traite « aucune recette » comme `GENERATION_IMPOSSIBLE` (edge case) : un 200 avec `recipes` vide est mappé à `GENERATION_IMPOSSIBLE`.
- **Alternatives**: une seule erreur générique (viole SC-005).

## 5. Vérification de la forme de la réponse (FR-010)

- **Decision**: garde de type manuelle et légère dans le service d'API (tableau non vide ; par recette : `title` string, `servings`/`prepTimeMinutes`/`cookTimeMinutes` nombres, `ingredients` et `steps` tableaux ; ingrédient : `name`, `quantity`, `unit`). Les champs inconnus sont ignorés ; les bornes métier (max 3 recettes, 120 caractères…) ne sont pas revérifiées.
- **Rationale**: FR-009 interdit la validation métier côté UI ; on ne vérifie que ce qui ferait planter le rendu. Pas de nouvelle dépendance (Ajv n'est utilisé que dans le test de conformité du contrat).
- **Alternatives**: Ajv dans l'app (dépendance runtime et poids pour peu de valeur) ; aucune vérification (rendu qui plante).

## 6. Anti double-clic (FR-003, SC-004)

- **Decision**: `generate()` du service d'état est un no-op si `status() === 'loading'` ; le bouton est en plus `disabled` en chargement.
- **Rationale**: la garde du service couvre les clics rapides avant le rendu de l'attribut `disabled`.

## 7. Abandon à la sortie de page (edge case)

- **Decision**: la souscription HTTP est annulée à la destruction du composant (`takeUntilDestroyed` / `DestroyRef`) ; aucun message d'erreur.
- **Rationale**: « aucune erreur visible, le résultat est abandonné ».

## 8. Délai maximal d'attente

- **Decision**: timeout client de 200 s (constante `GENERATE_TIMEOUT_MS`), mappé à `SERVICE_UNAVAILABLE`.
- **Rationale**: sans timeout, une requête bloquée laisserait le bouton désactivé indéfiniment. La valeur n'est pas fixée par la spec ni le contrat : **valeur confirmée par l'équipe : 200 s** (doit rester supérieur au temps de retry max du back, feature 004).
- **Alternatives**: pas de timeout (risque de blocage) ; 30 s (trop court pour plusieurs tentatives LLM).

## 9. URL de l'API

- **Decision**: constante exportée `GENERATE_RECIPES_URL = 'http://localhost:8080/api/recipes/generate'`, comme `HEALTH_CHECK_URL` dans `core/health/health-api.service.ts`.
- **Rationale**: cohérent avec le code existant (pas de dossier `environments/` ni de proxy dans le dépôt à ce jour).

## 10. Couplage avec le garde-manger (feature 003)

- **Decision**: `RecipeGenerationPanelComponent` reçoit `pantryStatus = input.required<'loading' | 'ready' | 'empty' | 'unavailable'>()`. `HomeComponent` fournit la valeur dérivée de l'état du garde-manger de la feature 003.
- **Rationale**: la feature 003 n'a pas encore de plan ni de code ; la dépendance se réduit à une valeur d'entrée, testable sans 003. Les cas « vide » et « indisponible » désactivent le bouton avec une explication (FR-007).
- **Point ouvert pour 003** : exposer un état exploitable par `HomeComponent` (signal de statut). À reporter dans le plan 003.

## 11. Accessibilité (FR-011)

- **Decision**: vrai `<button type="button">` avec libellé ; zone d'état avec `aria-live="polite"` pour le chargement (« Génération en cours… ») ; erreur dans un élément `role="alert"` ; bouton `aria-busy`/`disabled` en chargement ; titres de recettes en `<h3>` ; ingrédients en `<ul>`, étapes en `<ol>`.
- **Rationale**: éléments natifs plutôt que ARIA complexe.
