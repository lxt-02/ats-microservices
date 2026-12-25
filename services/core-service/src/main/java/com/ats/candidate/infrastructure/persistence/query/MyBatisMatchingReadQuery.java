package com.ats.candidate.infrastructure.persistence.query;

import com.ats.candidate.application.port.out.MatchingReadQuery;
import com.ats.candidate.application.query.CandidateVisibility;
import com.ats.candidate.infrastructure.persistence.mapper.CandidateReadMapper;
import com.ats.candidate.infrastructure.persistence.view.MatchingRowView;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Set;

@Repository
public class MyBatisMatchingReadQuery implements MatchingReadQuery {

    private final CandidateReadMapper mapper;

    public MyBatisMatchingReadQuery(CandidateReadMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public List<Row> findByApplicationIds(Collection<Long> applicationIds) {
        return mapper.findForMatching(applicationIds).stream().map(MyBatisMatchingReadQuery::toRow).toList();
    }

    @Override
    public List<Row> findPastCandidates(Long jobId, Set<Long> skillIds, Collection<Long> candidateIds,
                                        CandidateVisibility visibility) {
        return mapper.findPastCandidates(jobId, skillIds, candidateIds,
                        MyBatisCandidateReadQuery.visibilityFilter(visibility)).stream()
                .map(MyBatisMatchingReadQuery::toRow).toList();
    }

    private static Row toRow(MatchingRowView view) {
        return new Row(view.getApplicationId(), view.getCandidateId(), view.getCandidateName(), view.getStatus(),
                view.getAppliedAt(), view.getCvParseStatus(), view.getExperienceMonths());
    }
}
