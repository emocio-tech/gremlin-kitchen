package com.gremlinkitchen.backend.model;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

/**
 * Profil de l'utilisatrice : entité à ligne unique (id fixe {@link #SINGLE_ID}) portant la liste
 * ordonnée de ses allergènes, déjà sous forme normalisée.
 */
@Entity
@Table(name = "profile")
public class Profile {

    public static final long SINGLE_ID = 1L;

    @Id
    private Long id = SINGLE_ID;

    /** La forme normalisée tient en 50 points de code au plus ; 200 unités UTF-16 laissent une marge. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "profile_allergen", joinColumns = @JoinColumn(name = "profile_id"))
    @OrderColumn(name = "position")
    @Column(name = "allergen", nullable = false, length = 200)
    private List<String> allergens = new ArrayList<>();

    protected Profile() {
    }

    public static Profile empty() {
        return new Profile();
    }

    public List<String> getAllergens() {
        return List.copyOf(allergens);
    }

    public void replaceAllergens(List<String> normalizedAllergens) {
        allergens.clear();
        allergens.addAll(normalizedAllergens);
    }
}
