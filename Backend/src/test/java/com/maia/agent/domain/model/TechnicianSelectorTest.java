package com.maia.agent.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TechnicianSelectorTest {

    @Test
    void lowestLoadWins() {
        List<TechnicianCandidate> candidates = List.of(
                tech(1, 3, 2, 5), tech(2, 1, 1, 5), tech(3, 2, 5, 5));

        assertThat(TechnicianSelector.choose(candidates, Set.of())).map(TechnicianCandidate::technicianId).contains(2L);
    }

    @Test
    void tieOnLoadIsBrokenByHigherSkill() {
        List<TechnicianCandidate> candidates = List.of(tech(1, 2, 3, 5), tech(2, 2, 5, 5), tech(3, 2, 4, 5));

        assertThat(TechnicianSelector.choose(candidates, Set.of())).map(TechnicianCandidate::technicianId).contains(2L);
    }

    @Test
    void tieOnLoadAndSkillIsBrokenByLowerId() {
        List<TechnicianCandidate> candidates = List.of(tech(9, 1, 4, 5), tech(4, 1, 4, 5), tech(7, 1, 4, 5));

        assertThat(TechnicianSelector.choose(candidates, Set.of())).map(TechnicianCandidate::technicianId).contains(4L);
    }

    @Test
    void techniciansAtCapacityAreNotEligible() {
        List<TechnicianCandidate> candidates = List.of(tech(1, 5, 5, 5), tech(2, 3, 1, 3));

        assertThat(TechnicianSelector.choose(candidates, Set.of())).isEmpty();
    }

    @Test
    void excludedTechnicianIsSkipped() {
        List<TechnicianCandidate> candidates = List.of(tech(1, 0, 5, 5), tech(2, 2, 1, 5));

        assertThat(TechnicianSelector.choose(candidates, Set.of(1L))).map(TechnicianCandidate::technicianId).contains(2L);
    }

    @Test
    void noCandidatesMeansNoChoice() {
        assertThat(TechnicianSelector.choose(List.of(), Set.of())).isEmpty();
    }

    @Test
    void rankKeepsFullPreferenceOrder() {
        List<TechnicianCandidate> ranked = TechnicianSelector.rank(
                List.of(tech(3, 1, 1, 5), tech(1, 0, 2, 5), tech(2, 1, 4, 5)), Set.of());

        assertThat(ranked).extracting(TechnicianCandidate::technicianId).containsExactly(1L, 2L, 3L);
    }

    private static TechnicianCandidate tech(long id, int load, int skill, int capacity) {
        return new TechnicianCandidate(id, 2, skill, load, capacity);
    }
}
