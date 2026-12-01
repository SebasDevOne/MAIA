package com.maia.agent.infrastructure.adapter.out.policy;

import com.maia.agent.application.port.in.ReadAgentSettingsUseCase;
import com.maia.agent.application.port.out.RevisionPolicyPort;
import java.math.BigDecimal;

/**
 * HU-11: requiere revision toda decision con confianza menor a CONFIDENCE_THRESHOLD (agent_setting).
 * El umbral se lee en cada consulta, asi un cambio por el endpoint aplica de inmediato.
 */
public class ThresholdRevisionPolicyAdapter implements RevisionPolicyPort {

    private final ReadAgentSettingsUseCase settings;

    public ThresholdRevisionPolicyAdapter(ReadAgentSettingsUseCase settings) {
        this.settings = settings;
    }

    @Override
    public boolean needsReview(BigDecimal confidence) {
        return confidence == null || confidence.compareTo(settings.confidenceThreshold()) < 0;
    }
}
