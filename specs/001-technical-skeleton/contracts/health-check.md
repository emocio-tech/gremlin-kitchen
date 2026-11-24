# Contrat : vérification de santé

**Figé pour le jalon 24h** (principe I de la constitution : le contrat back/front doit être figé
au début du jalon 24h). Toute modification ultérieure doit être explicite et documentée.

## `GET /api/health`

Endpoint exposé par le backend, consommé par le frontend (`core/health/health.service.ts`).

### Requête

Aucun paramètre, aucun corps.

### Réponse — succès (serveur opérationnel)

- **Statut HTTP** : `200 OK`
- **Corps** :

```json
{
  "status": "UP"
}
```

### Réponse — serveur dégradé

- **Statut HTTP** : `503 Service Unavailable`
- **Corps** :

```json
{
  "status": "DOWN"
}
```

### Absence de réponse (serveur arrêté ou injoignable)

Le frontend ne reçoit aucune réponse (connexion refusée) ou dépasse un délai de 3 secondes sans
réponse : dans les deux cas, l'interface traite la situation comme `status: "DOWN"` côté affichage
(FR-005, edge case « serveur lent à répondre »).

### Règles

- Le corps JSON ne contient que le champ `status` (`UP` ou `DOWN`) : pas de détail interne de
  composants (contrairement au format natif de Spring Boot Actuator), pour garder un contrat stable
  côté interface (voir `research.md`, section « Vérification de santé exposée à l'interface »).
- Le endpoint ne nécessite aucune authentification (Assumptions du spec : aucune authentification
  à ce stade).
- Le endpoint doit fonctionner hors-ligne, sans dépendance réseau externe (FR-010).
