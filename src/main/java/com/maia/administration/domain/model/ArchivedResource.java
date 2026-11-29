package com.maia.administration.domain.model;

/** Catalogos con borrado logico que se pueden reactivar. */
public enum ArchivedResource {
    CATEGORIES("categories"),
    CUSTOMER_TYPES("customer-types"),
    CUSTOMERS("customers"),
    TECHNICIANS("technicians"),
    ARTICLES("articles");

    private final String path;

    ArchivedResource(String path) {
        this.path = path;
    }

    public static ArchivedResource fromPath(String path) {
        for (ArchivedResource resource : values()) {
            if (resource.path.equals(path)) {
                return resource;
            }
        }
        return null;
    }
}
