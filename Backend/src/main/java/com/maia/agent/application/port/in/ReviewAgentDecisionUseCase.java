package com.maia.agent.application.port.in;

/**
 * HU-11: un administrador confirma o corrige una decision del agente marcada como PENDING.
 */
public interface ReviewAgentDecisionUseCase {

    void confirm(Long decisionId, Long reviewerId);

    void correct(Long decisionId, Long reviewerId, Long categoryId, Long priorityId);
}
