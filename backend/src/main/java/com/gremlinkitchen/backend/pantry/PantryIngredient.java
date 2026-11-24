package com.gremlinkitchen.backend.pantry;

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
class PantryIngredient {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(nullable = false, precision = 10, scale = 3)
    private BigDecimal quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Unit unit;

    protected PantryIngredient() {
    }

    PantryIngredient(String name, BigDecimal quantity, Unit unit) {
        this.name = name;
        this.quantity = quantity;
        this.unit = unit;
    }

    String getName() {
        return name;
    }

    BigDecimal getQuantity() {
        return quantity;
    }

    Unit getUnit() {
        return unit;
    }
}
