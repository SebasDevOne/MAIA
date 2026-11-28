package com.maia.administration.domain.model;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Tipo de cliente con su factor de prioridad (HU-23, HU-24). El tope de 1.50 es el mismo del esquema: con ese
 * tope, urgencia x impacto x factor (maximo 37.50) siempre cae dentro de un rango de prioridad.
 */
public record CustomerType(Long id, String name, BigDecimal priorityFactor, boolean active) {

    public static final BigDecimal MAX_FACTOR = new BigDecimal("1.50");
    private static final Pattern NAME = Pattern.compile("^[A-Za-z][A-Za-z0-9_-]{1,29}$");

    public CustomerType {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("El nombre del tipo de cliente es obligatorio");
        }
        name = name.trim().toUpperCase(Locale.ROOT);
        if (!NAME.matcher(name).matches()) {
            throw new IllegalArgumentException(
                    "El nombre debe tener de 2 a 30 caracteres: letras, números, guion o guion bajo");
        }
        if (priorityFactor == null) {
            throw new IllegalArgumentException("El factor de prioridad es obligatorio");
        }
        if (priorityFactor.signum() <= 0 || priorityFactor.compareTo(MAX_FACTOR) > 0) {
            throw new IllegalArgumentException("El factor de prioridad debe ser mayor a 0 y máximo 1.50");
        }
        if (priorityFactor.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("El factor de prioridad admite máximo 2 decimales");
        }
        priorityFactor = priorityFactor.setScale(2, java.math.RoundingMode.UNNECESSARY);
    }
}
