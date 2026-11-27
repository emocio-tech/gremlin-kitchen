# Implementation Plan: Serveur MCP garde-manger et allergènes

**Branch**: `013-mcp-pantry-allergens` | **Date**: 2026-11-26 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/013-mcp-pantry-allergens/spec.md`

## Summary

Ajouter un serveur MCP (transport stdio) qu'un agent IA lance sur le poste local. Il expose 7 outils : CRUD du garde-manger (lister, ajouter, modifier, supprimer) et gestion des allergènes (lister, ajouter, retirer). Le serveur est un **module Maven séparé `mcp-server/`** qui appelle l'**API REST existante** du back (`/api/pantry/...`, `/api/profile`) : aucune logique métier dupliquée, aucun accès direct à la base, contrat `contract/openapi.yaml` inchangé (1.1.0). Les erreurs HTTP du back (`ApiError`) sont traduites en messages français lisibles par l'agent. Voir [research.md](research.md) pour les choix et alternatives.

## Technical Context

**Language/Version**: Java 25

**Primary Dependencies**: Spring Boot 4.1.3, Spring AI 2.0.3 (starter serveur MCP, version déjà gérée par le BOM du back : nom exact de l'artefact à confirmer à l'implémentation), client HTTP Spring (`RestClient`)

**Storage**: N/A (le serveur MCP est sans état ; les données restent dans la base H2 du back)

**Testing**: JUnit 5 + serveur HTTP simulé (MockRestServiceServer) pour les tests unitaires des outils ; test d'intégration du protocole MCP contre un back simulé. Aucun appel au vrai LLM (principe II)

**Target Platform**: poste de développement local (Windows/macOS/Linux), même machine que le back

**Project Type**: module serveur MCP indépendant (3e partie du dépôt, à côté de `backend/` et `frontend/`)

**Performance Goals**: un outil répond en moins de 1 s quand le back est démarré (appel HTTP local)

**Constraints**: local uniquement ; transport stdio (rien sur stdout hors protocole, journaux sur stderr) ; URL du back configurable (défaut `http://localhost:8080`) ; pas d'authentification ; pas d'outil en masse ni de recettes

**Scale/Scope**: 7 outils, 1 utilisateur

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principe | Verdict | Justification |
|----------|---------|---------------|
| I. Tranches verticales | OK | Livre un parcours démontrable de bout en bout (agent → MCP → back → interface). Hors jalons 24/48/72h, après spec 007 |
| II. LLM derrière une interface | OK | Le serveur n'appelle aucun LLM ; il est appelé par un agent externe. Tests sans LLM |
| III. Allergènes côté back | OK | Le serveur MCP ne fait que modifier le profil ; le contrôle reste dans le back (spec 009) |
| IV. Tests et SDD | OK | Chaque FR couvert par un test (voir quickstart) |
| V. Code propre | OK | Identifiants en anglais, doc en français, Clean Code / Effective Java |
| Contraintes techniques | OK | Local, sans Docker, sans secret, lancement documenté |
| CLAUDE.md : MVC par couche du back | OK | Aucune classe ajoutée dans `backend/` ; le module séparé n'est pas un « package de feature » du back |
| CLAUDE.md : gel du contrat | OK | Aucun changement de `contract/openapi.yaml` |

**Re-check post-design** : inchangé, tous les gates restent OK.

## Project Structure

### Documentation (this feature)

```text
specs/013-mcp-pantry-allergens/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── mcp-tools.md
└── tasks.md             # Phase 2 (/speckit-tasks)
```

### Source Code (repository root)

```text
mcp-server/
├── pom.xml
├── mvnw, .mvn/                          # wrapper, comme backend/
├── src/main/java/com/gremlinkitchen/mcpserver/
│   ├── McpServerApplication.java
│   ├── tool/
│   │   ├── PantryTools.java             # 4 outils garde-manger
│   │   └── AllergenTools.java           # 3 outils allergènes
│   ├── client/
│   │   ├── GremlinKitchenApiClient.java # appels REST vers le back
│   │   └── ApiErrorTranslator.java      # ApiError / erreurs réseau -> message français
│   └── dto/                             # PantryIngredient, Profile, UnitValue (miroir du contrat)
├── src/main/resources/application.properties   # stdio, logs stderr, URL du back
└── src/test/java/com/gremlinkitchen/mcpserver/
    ├── tool/                            # tests des outils (back simulé)
    ├── client/                          # tests de traduction d'erreurs
    └── McpProtocolIT.java               # découverte des outils + 1 appel via le protocole
```

**Structure Decision**: module `mcp-server/` indépendant plutôt que des classes dans `backend/`. Il consomme l'API publique du back (FR-010, FR-018, hypothèse « réutilise les API existantes ») et n'enfreint pas la règle d'architecture MVC par couche du back. Le découpage interne (`tool/`, `client/`, `dto/`) reste minimal et propre au module.

## Complexity Tracking

| Violation | Why Needed | Simpler Alternative Rejected Because |
|-----------|------------|-------------------------------------|
| 3e projet dans le dépôt (`mcp-server/`) | Un agent MCP en stdio lance un processus dédié ; isole du back et du MVC par couche | Embarquer dans `backend/` mélange transport stdio et serveur web (logs sur stdout), et contournerait l'API publique |
