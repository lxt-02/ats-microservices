package com.ats.candidate.domain.enums;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Pipeline states and the allowed forward moves (BRULE-12): no state can be skipped, backward moves only
 * through Reopen. Terminal states: HIRED, OFFER_DECLINED, TRANSFERRED, REJECTED.
 * <pre>
 * NEW -> CV_SCREENING -> CV_PASSED -> TECHNICAL_INTERVIEW -> TECH_PASSED -> HM_INTERVIEW -> OFFERED -> HIRED
 *                                                                                                  -> OFFER_DECLINED
 * CV_SCREENING / TECHNICAL_INTERVIEW / HM_INTERVIEW -> REJECTED;  OFFERED -> REJECTED when the company withdraws
 * the offer (UC-02.20);  NEW / CV_SCREENING -> TRANSFERRED (BRULE-04)
 * </pre>
 */
public enum ApplicationStatus {
    NEW,
    CV_SCREENING,
    CV_PASSED,
    TECHNICAL_INTERVIEW,
    TECH_PASSED,
    HM_INTERVIEW,
    OFFERED,
    HIRED,
    OFFER_DECLINED,
    TRANSFERRED,
    REJECTED;

    private static final Map<ApplicationStatus, Set<ApplicationStatus>> NEXT = Map.of(
            NEW, EnumSet.of(CV_SCREENING, TRANSFERRED),
            CV_SCREENING, EnumSet.of(CV_PASSED, REJECTED, TRANSFERRED),
            CV_PASSED, EnumSet.of(TECHNICAL_INTERVIEW),
            TECHNICAL_INTERVIEW, EnumSet.of(TECH_PASSED, REJECTED),
            TECH_PASSED, EnumSet.of(HM_INTERVIEW),
            HM_INTERVIEW, EnumSet.of(OFFERED, REJECTED),
            OFFERED, EnumSet.of(HIRED, OFFER_DECLINED, REJECTED));

    public Set<ApplicationStatus> next() {
        Set<ApplicationStatus> next = NEXT.get(this);
        return next == null ? Set.of() : Set.copyOf(next);
    }

    /**
     * Moves the recruiter makes on the Kanban board. The others follow from another action: scheduling an interview,
     * importing its result, the hiring manager's decision, withdrawing the offer,
     * a transfer.
     */
    public Set<ApplicationStatus> manualMoves() {
        if (this == HM_INTERVIEW) {
            return Set.of();
        }
        EnumSet<ApplicationStatus> moves = EnumSet.noneOf(ApplicationStatus.class);
        moves.addAll(next());
        moves.removeAll(EnumSet.of(TECHNICAL_INTERVIEW, TECH_PASSED, HM_INTERVIEW, OFFERED, TRANSFERRED));
        if (this == OFFERED) {
            moves.remove(REJECTED);
        }
        return moves;
    }

    public boolean canMoveTo(ApplicationStatus target) {
        return next().contains(target);
    }

    public boolean isTerminal() {
        return next().isEmpty();
    }

    /** Round 1 (CV screening): the only stages a candidate can be transferred from (BRULE-04). */
    public boolean isScreeningRound() {
        return this == NEW || this == CV_SCREENING;
    }
}
