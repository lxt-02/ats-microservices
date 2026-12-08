package com.ats.interview.infrastructure.persistence.query;

import com.ats.interview.application.port.out.InterviewReadQuery;
import com.ats.interview.application.query.InterviewSearchQuery;
import com.ats.interview.infrastructure.persistence.mapper.InterviewReadMapper;
import com.ats.shared.web.PageResponse;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class MyBatisInterviewReadQuery implements InterviewReadQuery {

    /** Sort keys allowed by the request → SQL (never user text). */
    private static final Map<String, String> ORDER = Map.of(
            "scheduledAt", "i.scheduled_at",
            "interviewDate", "COALESCE(i.interview_date, CAST(i.scheduled_at AS DATE))",
            "result", "i.result",
            "score", "i.score");

    private final InterviewReadMapper mapper;

    public MyBatisInterviewReadQuery(InterviewReadMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public PageResponse<InterviewRow> search(InterviewSearchQuery query) {
        String column = query.sortKey() == null ? ORDER.get("scheduledAt")
                : ORDER.getOrDefault(query.sortKey(), ORDER.get("scheduledAt"));
        String orderBy = column + (query.ascending() ? " ASC" : " DESC") + " NULLS LAST";
        long total = mapper.count(query);
        return PageResponse.of(mapper.search(query, orderBy, query.size(), (query.page() - 1) * query.size()),
                query.page(), query.size(), total);
    }
}
