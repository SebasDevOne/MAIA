package com.maia.administration.domain.model;

import java.util.Locale;
import java.util.regex.Pattern;

/** Tecnico de soporte: una user_account con rol TECHNICIAN mas los datos de la tabla technician. */
public record Technician(
        Long userId,
        String fullName,
        String email,
        String phone,
        int supportLevel,
        int maxCapacity,
        boolean available,
        boolean active
) {

    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE = Pattern.compile("^\\+?[0-9 ()-]{7,20}$");
    private static final Pattern FULL_NAME = Pattern.compile("^\\p{L}[\\p{L} .'-]*$");

    public Technician {
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("El nombre del técnico es obligatorio");
        }
        fullName = fullName.trim();
        if (fullName.length() > 120 || !FULL_NAME.matcher(fullName).matches()) {
            throw new IllegalArgumentException(
                    "El nombre debe tener máximo 120 caracteres y solo letras, espacios, punto, apóstrofo o guion");
        }
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("El correo es obligatorio");
        }
        email = email.trim().toLowerCase(Locale.ROOT);
        if (email.length() > 150 || !EMAIL.matcher(email).matches()) {
            throw new IllegalArgumentException("El correo no tiene un formato válido");
        }
        if (phone != null) {
            phone = phone.trim();
            if (phone.isEmpty()) {
                phone = null;
            } else if (!PHONE.matcher(phone).matches()) {
                throw new IllegalArgumentException("El teléfono no tiene un formato válido");
            }
        }
        if (supportLevel < 1 || supportLevel > 3) {
            throw new IllegalArgumentException("El nivel de soporte debe estar entre 1 y 3");
        }
        if (maxCapacity < 1 || maxCapacity > 100) {
            throw new IllegalArgumentException("La capacidad máxima debe estar entre 1 y 100 tickets");
        }
    }
}
