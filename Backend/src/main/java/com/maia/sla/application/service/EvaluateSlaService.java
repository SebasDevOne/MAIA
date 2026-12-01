package com.maia.sla.application.service;

import com.maia.sla.application.port.in.EvaluateSlaUseCase;
import com.maia.sla.application.port.out.SlaTrackingPort;
import com.maia.sla.domain.model.SlaEvaluator;
import com.maia.sla.domain.model.SlaSnapshot;
import com.maia.sla.domain.model.SlaVerdict;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * HU-14. Cada ticket se guarda por separado: si uno falla se registra y se sigue con los demas.
 * Solo escribe cuando algo cambio, para no generar escrituras inutiles en cada ciclo.
 */
public class EvaluateSlaService implements EvaluateSlaUseCase {

    private static final Logger log = LoggerFactory.getLogger(EvaluateSlaService.class);

    private final SlaTrackingPort tracking;
    private final Clock clock;
    private final int defaultAlertThresholdPct;

    public EvaluateSlaService(SlaTrackingPort tracking, Clock clock, int defaultAlertThresholdPct) {
        if (defaultAlertThresholdPct < 1 || defaultAlertThresholdPct > 100) {
            throw new IllegalArgumentException("El umbral de alerta por defecto debe estar entre 1 y 100");
        }
        this.tracking = tracking;
        this.clock = clock;
        this.defaultAlertThresholdPct = defaultAlertThresholdPct;
    }

    @Override
    public EvaluationReport evaluate() {
        Instant now = clock.instant();
        List<SlaSnapshot> snapshots = tracking.findActive();
        int newlyAtRisk = 0;
        int breached = 0;
        int updated = 0;
        for (SlaSnapshot sla : snapshots) {
            // Un ticket sin prioridad (SLA provisional) usa el umbral por defecto
            int threshold = sla.alertThresholdPct() != null ? sla.alertThresholdPct() : defaultAlertThresholdPct;
            SlaVerdict verdict = SlaEvaluator.evaluate(sla, threshold, now);
            if (verdict.breached()) {
                breached++;
            }
            boolean becameAtRisk = verdict.atRisk() && !sla.atRisk();
            boolean changed = becameAtRisk
                    || verdict.breached() != sla.breached()
                    || (verdict.firstResponseAt() != null && !sla.firstResponseRecorded());
            if (!changed) {
                continue;
            }
            try {
                tracking.apply(sla.ticketId(), verdict);
                updated++;
                if (becameAtRisk) {
                    newlyAtRisk++;
                }
            } catch (RuntimeException ex) {
                log.error("No se pudo guardar el SLA del ticket {}; se reintenta en el siguiente ciclo",
                        sla.ticketId(), ex);
            }
        }
        EvaluationReport report = new EvaluationReport(snapshots.size(), newlyAtRisk, breached, updated);
        if (updated > 0) {
            log.info("Evaluacion de SLA: {}", report);
        }
        return report;
    }
}
