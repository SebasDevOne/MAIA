package com.maia.agent.application.port.out;

import java.math.BigDecimal;

/** Decide si una decision con esta confianza necesita revision humana (HU-11). */
public interface RevisionPolicyPort {

    boolean needsReview(BigDecimal confidence);
}
