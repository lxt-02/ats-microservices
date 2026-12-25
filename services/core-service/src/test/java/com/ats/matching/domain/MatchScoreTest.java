package com.ats.matching.domain;

import com.ats.matching.domain.valueobject.MatchScore;
import com.ats.matching.domain.valueobject.MatchScore.Part;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MatchScoreTest {

    /** The example of SRS 3.9.2. */
    @Test
    void example() {
        MatchScore score = MatchScore.calculate(Set.of(1L, 2L, 3L, 4L), Set.of(5L, 6L), 2, Set.of(1L, 2L, 3L, 5L, 9L),
                18);
        assertEquals(70, score.score());
        assertEquals(List.of(new BigDecimal("45.0"), new BigDecimal("10.0"), new BigDecimal("15.0")),
                score.parts().stream().map(Part::points).toList());
        assertEquals(List.of(1L, 2L, 3L, 5L), score.matchedSkillIds());
        assertEquals(List.of(4L, 6L), score.missingSkillIds());
        assertEquals(3, score.requiredMatched());
        assertFalse(score.incomplete());
    }

    @Test
    void theWeightOfAnUnusedPartIsShared() {
        // 75 + 25 without preferred skills
        assertEquals(88, MatchScore.calculate(Set.of(1L), Set.of(), 2, Set.of(1L), 12).score());
        // 75 + 25 without a minimum of experience, which 0 years means too
        assertEquals(75, MatchScore.calculate(Set.of(1L), Set.of(2L), 0, Set.of(1L), null).score());
        assertEquals(50, MatchScore.calculate(Set.of(1L, 2L), Set.of(), 0, Set.of(1L), null).score());
        assertEquals(50, MatchScore.calculate(Set.of(), Set.of(1L), 3, Set.of(1L), 0).score());
        assertNull(MatchScore.calculate(Set.of(), Set.of(), 0, Set.of(1L), 12).score());
    }

    @Test
    void halfAPointIsRoundedUp() {
        // 100 x 1/8 = 12.5
        assertEquals(13, MatchScore.calculate(Set.of(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L), Set.of(), 0, Set.of(1L), null)
                .score());
        // 100 x 1/3 = 33.3
        assertEquals(33, MatchScore.calculate(Set.of(1L, 2L, 3L), Set.of(), 0, Set.of(1L), null).score());
    }

    @Test
    void moreExperienceThanAskedForDoesNotCount() {
        assertEquals(100, MatchScore.calculate(Set.of(1L), Set.of(2L), 2, Set.of(1L, 2L), 240).score());
    }

    @Test
    void unreadableExperienceCountsAsNothingAndIsMarked() {
        MatchScore score = MatchScore.calculate(Set.of(1L), Set.of(2L), 2, Set.of(1L, 2L), null);
        assertEquals(80, score.score());
        assertTrue(score.incomplete());
        assertFalse(MatchScore.calculate(Set.of(1L), Set.of(), 0, Set.of(1L), null).incomplete());
    }
}
