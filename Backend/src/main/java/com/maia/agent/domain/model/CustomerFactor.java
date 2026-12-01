package com.maia.agent.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * HU-24: factor de prioridad segun el tipo de cliente del solicitante.
 * Cliente sin tipo (customer_type_id nulo) = factor neutro 1.00.
 */
public record CustomerFactor(BigDecimal value, String customerTypeName) {

    public static final BigDecimal NEUTRAL_VALUE = new BigDecimal("1.00");

    public CustomerFactor {
        Objects.requireNonNull(value, "value");
        if (value.signum() <= 0) {
            throw new IllegalArgumentException("El factor de cliente debe ser positivo");
        }
        value = value.setScale(2, RoundingMode.HALF_UP);
    }

    /** Construye el factor desde lo que trae la base: ambos nulos cuando el cliente no tiene tipo. */
    public static CustomerFactor of(String customerTypeName, BigDecimal priorityFactor) {
        return priorityFactor == null
                ? new CustomerFactor(NEUTRAL_VALUE, null)
                : new CustomerFactor(priorityFactor, customerTypeName);
    }

    public static CustomerFactor neutral() {
        return new CustomerFactor(NEUTRAL_VALUE, null);
    }

    public boolean comesFromCustomerType() {
        return customerTypeName != null;
    }

    /** Texto que debe quedar en la justificacion de la decision. */
    public String describe() {
        return comesFromCustomerType()
                ? "Factor de tipo de cliente aplicado: " + value.toPlainString() + " (" + customerTypeName + ")"
                : "Factor de tipo de cliente aplicado: " + value.toPlainString() + " (cliente sin tipo, factor neutro)";
    }
}
