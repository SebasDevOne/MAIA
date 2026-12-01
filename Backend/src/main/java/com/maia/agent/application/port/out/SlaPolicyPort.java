package com.maia.agent.application.port.out;

import com.maia.agent.domain.model.SlaPolicy;
import java.util.Optional;

public interface SlaPolicyPort {

    Optional<SlaPolicy> findByPriorityId(Long priorityId);
}
