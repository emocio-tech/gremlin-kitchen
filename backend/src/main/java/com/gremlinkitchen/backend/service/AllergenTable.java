package com.gremlinkitchen.backend.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.core.io.ClassPathResource;

import com.gremlinkitchen.backend.model.AllergenGroup;

/**
 * Table de correspondances des allergènes, lue une fois depuis une ressource texte du classpath
 * (format : {@code specs/009-allergen-rejection/contracts/allergen-table-format.md}). Un fichier mal
 * formé fait échouer le démarrage avec une {@link IllegalStateException} : valeur vide, groupe en double,
 * directive hors groupe ou inconnue, groupe sans alias ni terme, alias partagé par deux groupes, exclusion
 * sans terme du groupe, table vide ou ressource absente.
 */
final class AllergenTable {

    private final List<AllergenGroup> groups;

    private AllergenTable(List<AllergenGroup> groups) {
        this.groups = List.copyOf(groups);
    }

    static AllergenTable fromClasspath(String resourceName) {
        ClassPathResource resource = new ClassPathResource(resourceName);
        if (!resource.exists()) {
            throw new IllegalStateException("Table des allergènes introuvable dans le classpath : " + resourceName);
        }
        try (InputStream in = resource.getInputStream();
                Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return parse(reader);
        } catch (IOException e) {
            throw new UncheckedIOException("Lecture impossible de " + resourceName, e);
        }
    }

    static AllergenTable parse(Reader source) {
        List<AllergenGroup> groups = new ArrayList<>();
        Set<String> names = new HashSet<>();
        Map<List<String>, String> aliasOwners = new HashMap<>();
        GroupBuilder current = null;
        try (BufferedReader reader = new BufferedReader(source)) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                String trimmed = line.strip();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                    closeGroup(current, groups, aliasOwners);
                    current = openGroup(trimmed, names, lineNumber);
                } else {
                    readDirective(current, trimmed, lineNumber);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Lecture impossible de la table des allergènes", e);
        }
        closeGroup(current, groups, aliasOwners);
        if (groups.isEmpty()) {
            throw new IllegalStateException("La table des allergènes ne contient aucun groupe.");
        }
        return new AllergenTable(groups);
    }

    /** Groupes de la table, dans l'ordre du fichier ; liste immuable. */
    List<AllergenGroup> groups() {
        return groups;
    }

    private static GroupBuilder openGroup(String header, Set<String> names, int lineNumber) {
        String name = IngredientNameNormalizer.key(header.substring(1, header.length() - 1));
        if (name.isEmpty()) {
            throw new IllegalStateException("Ligne " + lineNumber + " : nom de groupe vide.");
        }
        if (!names.add(name)) {
            throw new IllegalStateException("Ligne " + lineNumber + " : groupe en double « " + name + " ».");
        }
        return new GroupBuilder(name);
    }

    private static void readDirective(GroupBuilder group, String line, int lineNumber) {
        if (group == null) {
            throw new IllegalStateException("Ligne " + lineNumber + " : directive hors d'un groupe : " + line);
        }
        int colon = line.indexOf(':');
        String directive = colon < 0 ? line : line.substring(0, colon).strip();
        List<List<String>> target = switch (directive) {
            case "alias" -> group.aliases;
            case "term" -> group.terms;
            case "exclude" -> group.exclusions;
            default -> throw new IllegalStateException(
                    "Ligne " + lineNumber + " : directive inconnue « " + directive + " ».");
        };
        if (colon < 0) {
            throw new IllegalStateException("Ligne " + lineNumber + " : directive « " + directive + " » sans valeur.");
        }
        for (String value : Arrays.asList(line.substring(colon + 1).split("\\|", -1))) {
            List<String> tokens = IngredientNameNormalizer.tokens(value);
            if (tokens.isEmpty()) {
                throw new IllegalStateException(
                        "Ligne " + lineNumber + " : valeur vide pour la directive « " + directive + " ».");
            }
            target.add(tokens);
        }
    }

    private static void closeGroup(GroupBuilder builder, List<AllergenGroup> groups,
            Map<List<String>, String> aliasOwners) {
        if (builder == null) {
            return;
        }
        if (builder.terms.isEmpty()) {
            throw new IllegalStateException("Le groupe « " + builder.name + " » ne déclare aucun terme.");
        }
        if (builder.aliases.isEmpty()) {
            throw new IllegalStateException("Le groupe « " + builder.name + " » ne déclare aucun alias.");
        }
        for (List<String> alias : builder.aliases) {
            String owner = aliasOwners.putIfAbsent(alias, builder.name);
            if (owner != null && !owner.equals(builder.name)) {
                throw new IllegalStateException("L'alias « " + String.join(" ", alias)
                        + " » est déclaré par deux groupes : « " + owner + " » et « " + builder.name + " ».");
            }
        }
        for (List<String> exclusion : builder.exclusions) {
            boolean containsATerm = builder.terms.stream()
                    .anyMatch(term -> Collections.indexOfSubList(exclusion, term) >= 0);
            if (!containsATerm) {
                throw new IllegalStateException("Le groupe « " + builder.name + " » : l'exclusion « "
                        + String.join(" ", exclusion) + " » ne contient aucun terme du groupe.");
            }
        }
        groups.add(new AllergenGroup(builder.name, builder.aliases, builder.terms, builder.exclusions));
    }

    private static final class GroupBuilder {
        private final String name;
        private final List<List<String>> aliases = new ArrayList<>();
        private final List<List<String>> terms = new ArrayList<>();
        private final List<List<String>> exclusions = new ArrayList<>();

        private GroupBuilder(String name) {
            this.name = name;
        }
    }
}
