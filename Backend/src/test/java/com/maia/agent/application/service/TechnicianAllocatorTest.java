package com.maia.agent.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.maia.agent.application.port.out.TechnicianPort;
import com.maia.agent.domain.model.TechnicianCandidate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TechnicianAllocatorTest {

    private final TechnicianPort technicians = mock(TechnicianPort.class);
    private final TechnicianAllocator allocator = new TechnicianAllocator(technicians);

    @Test
    void ifBestCandidateFilledUpConcurrentlyTheNextOneIsTaken() {
        TechnicianCandidate best = new TechnicianCandidate(1L, 2, 5, 0, 1);
        TechnicianCandidate second = new TechnicianCandidate(2L, 2, 3, 0, 3);
        given(technicians.findEligible(7L, 2)).willReturn(List.of(best, second));
        // Despues del bloqueo, el primero ya tiene la carga al tope por otra transaccion
        given(technicians.lockAndReload(1L, 7L, 2)).willReturn(Optional.of(new TechnicianCandidate(1L, 2, 5, 1, 1)));
        given(technicians.lockAndReload(2L, 7L, 2)).willReturn(Optional.of(second));

        assertThat(allocator.allocate(7L, 2, Set.of()))
                .map(a -> a.technician().technicianId()).contains(2L);
    }

    @Test
    void technicianThatStoppedBeingEligibleIsSkipped() {
        given(technicians.findEligible(7L, 1)).willReturn(List.of(new TechnicianCandidate(1L, 1, 5, 0, 2)));
        given(technicians.lockAndReload(1L, 7L, 1)).willReturn(Optional.empty());

        assertThat(allocator.allocate(7L, 1, Set.of())).isEmpty();
    }
}
