package com.gremlinkitchen.backend.model;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Check;

import com.gremlinkitchen.backend.service.IngredientNameNormalizer;

@Entity
@Table(name = "pantry_ingredient")
@Check(constraints = "quantity > 0")
public class PantryIngredient {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The contract caps names at 100 code points, i.e. up to 200 UTF-16 units; 400 leaves a margin. */
    @Column(nullable = false, unique = true, length = 400)
    private String name;

    /**
     * {@link IngredientNameNormalizer#key(String)} applied to {@link #name}, persisted with a
     * unique constraint so that the database (not just the in-memory pre-check) rejects
     * concurrent writes of names that only differ by case, accents or the "œ" ligature.
     */
    @Column(nullable = false, unique = true, length = 400)
    private String normalizedName;

    @Column(nullable = false, precision = 10, scale = 3)
    private BigDecimal quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Unit unit;

    protected PantryIngredient() {
    }

    public PantryIngredient(String name, BigDecimal quantity, Unit unit) {
        this.name = name;
        this.normalizedName = name == null ? null : IngredientNameNormalizer.key(name);
        this.quantity = quantity;
        this.unit = unit;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getNormalizedName() {
        return normalizedName;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public Unit getUnit() {
        return unit;
    }

    public void update(String name, BigDecimal quantity, Unit unit) {
        this.name = name;
        this.normalizedName = name == null ? null : IngredientNameNormalizer.key(name);
        this.quantity = quantity;
        this.unit = unit;
    }
}
