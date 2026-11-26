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

    @Column(nullable = false, precision = 10, scale = 3)
    private BigDecimal quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Unit unit;

    protected PantryIngredient() {
    }

    public PantryIngredient(String name, BigDecimal quantity, Unit unit) {
        this.name = name;
        this.quantity = quantity;
        this.unit = unit;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public Unit getUnit() {
        return unit;
    }

    public void update(String name, BigDecimal quantity, Unit unit) {
        this.name = name;
        this.quantity = quantity;
        this.unit = unit;
    }
}
