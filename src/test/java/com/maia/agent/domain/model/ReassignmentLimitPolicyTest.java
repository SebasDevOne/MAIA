package com.maia.agent.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ReassignmentLimitPolicyTest {

    @ParameterizedTest(name = "{0} reasignaciones con maximo {1} -> limite {2}")
    @CsvSource({
            "0, 2, false",
            "1, 2, false",
            "2, 2, true",    // al llegar al maximo el agente ya no actua
            "3, 2, true",
            "0, 0, true"     // politica sin reasignaciones automaticas
    })
    void limitIsReachedWhenCountMeetsTheMaximum(int count, int max, boolean reached) {
        assertThat(ReassignmentLimitPolicy.isReached(count, max)).isEqualTo(reached);
    }
}
