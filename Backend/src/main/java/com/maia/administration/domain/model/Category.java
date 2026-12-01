package com.maia.administration.domain.model;

public record Category(
        Long id,
        String name,
        String description,
        int minSupportLevel,
        boolean active
) {

    public Category {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(
                    "El nombre es obligatorio"
            );
        }

        name = name.trim();

        if (name.length() > 80) {
            throw new IllegalArgumentException(
                    "El nombre no puede superar 80 caracteres"
            );
        }

        if (description != null && description.length() > 250) {
            throw new IllegalArgumentException(
                    "La descripción no puede superar 250 caracteres"
            );
        }

        if (minSupportLevel < 1 || minSupportLevel > 3) {
            throw new IllegalArgumentException(
                    "El nivel de soporte debe estar entre 1 y 3"
            );
        }
    }

    public static Category create(
            String name,
            String description,
            int minSupportLevel
    ) {
        return new Category(
                null,
                name,
                description,
                minSupportLevel,
                true
        );
    }
}