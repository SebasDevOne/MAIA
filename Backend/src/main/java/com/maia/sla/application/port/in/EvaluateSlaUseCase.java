package com.maia.sla.application.port.in;

/** HU-14: evalua los SLA de los tickets activos y marca los que estan en riesgo o incumplidos. */
public interface EvaluateSlaUseCase {

    EvaluationReport evaluate();

    /** evaluated: tickets revisados; newlyAtRisk: marcados en riesgo en este ciclo; breached: incumplidos hoy. */
    record EvaluationReport(int evaluated, int newlyAtRisk, int breached, int updated) {
    }
}
