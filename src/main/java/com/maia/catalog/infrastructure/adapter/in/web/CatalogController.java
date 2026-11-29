package com.maia.catalog.infrastructure.adapter.in.web;

import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Catalogos que cualquier usuario autenticado necesita para pintar filtros y etiquetas. Solo lectura. */
@RestController
@RequestMapping("/api/catalog")
class CatalogController {

    private final JdbcClient jdbc;

    CatalogController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/categories")
    List<CategoryOption> categories() {
        return jdbc.sql("""
                        SELECT category_id, category_name, category_description FROM category
                        WHERE category_active ORDER BY category_name
                        """)
                .query((rs, row) -> new CategoryOption(rs.getLong("category_id"), rs.getString("category_name"),
                        rs.getString("category_description")))
                .list();
    }

    @GetMapping("/priorities")
    List<PriorityOption> priorities() {
        return jdbc.sql("SELECT priority_id, priority_name, priority_level FROM priority ORDER BY priority_level")
                .query((rs, row) -> new PriorityOption(rs.getLong("priority_id"), rs.getString("priority_name"),
                        rs.getInt("priority_level")))
                .list();
    }

    record CategoryOption(long id, String name, String description) {
    }

    record PriorityOption(long id, String name, int level) {
    }
}
