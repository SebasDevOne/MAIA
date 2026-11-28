package com.maia.agent.infrastructure.adapter.out.persistence;

import java.math.BigDecimal;

/** Columnas que devuelve la busqueda de texto completo. */
interface ArticleMatchRow {

    Long getId();

    String getTitle();

    String getSnippet();

    BigDecimal getScore();
}
