package com.maia.administration.application.port.in;

import com.maia.administration.domain.model.SlaRule;
import java.util.List;

public interface ManageSlaRulesUseCase {

    List<SlaRule> findAll();

    SlaRule findById(Long id);

    SlaRule create(Long priorityId, int responseMinutes, int resolutionMinutes, int alertThresholdPct,
                   int escalationThresholdPct, int maxAutoReassignments);

    SlaRule update(Long id, int responseMinutes, int resolutionMinutes, int alertThresholdPct,
                   int escalationThresholdPct, int maxAutoReassignments);
}
