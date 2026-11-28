package com.maia.administration.application.port.out;

import com.maia.administration.domain.model.SlaRule;
import java.util.List;
import java.util.Optional;

public interface SlaRuleRepositoryPort {

    List<SlaRule> findAll();

    Optional<SlaRule> findById(Long id);

    boolean priorityExists(Long priorityId);

    boolean existsByPriorityId(Long priorityId);

    SlaRule insert(SlaRule rule);

    boolean update(SlaRule rule);
}
