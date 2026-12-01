package com.maia.administration.domain.model;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/**
 * Cliente (HU-23). customerTypeName y priorityFactor son de solo lectura: vienen del tipo asignado y son el
 * factor que el agente usa al calcular la prioridad (sin tipo, el agente aplica 1.00).
 */
public record Customer(
        Long id,
        String name,
        String taxId,
        Long customerTypeId,
        String customerTypeName,
        BigDecimal priorityFactor,
        boolean active
) {

    private static final Pattern TAX_ID = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9.-]{2,19}$");

    public Customer {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("El nombre del cliente es obligatorio");
        }
        name = name.trim();
        if (name.length() > 150) {
            throw new IllegalArgumentException("El nombre no puede superar 150 caracteres");
        }
        if (taxId != null) {
            taxId = taxId.trim();
            if (taxId.isEmpty()) {
                taxId = null;
            } else if (!TAX_ID.matcher(taxId).matches()) {
                throw new IllegalArgumentException(
                        "El NIT/identificación debe tener de 3 a 20 caracteres: letras, números, punto o guion");
            }
        }
    }
}
