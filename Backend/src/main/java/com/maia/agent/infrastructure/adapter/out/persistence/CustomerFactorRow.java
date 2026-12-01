package com.maia.agent.infrastructure.adapter.out.persistence;

import java.math.BigDecimal;

/** Resultado de la consulta del factor; ambos valores son nulos si el cliente no tiene tipo. */
record CustomerFactorRow(String typeName, BigDecimal factor) {
}
