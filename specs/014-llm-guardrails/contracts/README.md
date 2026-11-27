# Contrat back/front — spec 014

**Constat (FR-013)** : cette feature n'introduit aucun nouveau code d'erreur, aucun champ de DTO et
aucune modification de `contract/openapi.yaml`. Le retour correctif (`ForbiddenIngredient`,
`GenerationContext.forbiddenIngredients`) est interne au back, jamais exposé par l'API.

Aucune entrée `contract/CHANGELOG.md` n'est nécessaire pour cette spec.

Test de conformité existant (inchangé) : `./mvnw test -Dtest=ContractExamplesTest` continue de
couvrir le contrat gelé ; cette feature n'y ajoute rien.
