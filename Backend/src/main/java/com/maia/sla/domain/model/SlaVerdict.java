package com.maia.sla.domain.model;

import java.math.BigDecimal;
import java.time.Instant;

/** Resultado de evaluar un SLA: lo que debe quedar guardado en ticket_sla. */
public record SlaVerdict(boolean atRisk, boolean breached, Instant firstResponseAt, BigDecimal consumedPct) {
}
