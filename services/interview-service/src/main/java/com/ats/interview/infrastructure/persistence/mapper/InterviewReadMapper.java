package com.ats.interview.infrastructure.persistence.mapper;

import com.ats.interview.application.port.out.InterviewReadQuery.InterviewRow;
import com.ats.interview.application.query.InterviewSearchQuery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface InterviewReadMapper {

    List<InterviewRow> search(@Param("q") InterviewSearchQuery query, @Param("orderBy") String orderBy,
                              @Param("limit") int limit, @Param("offset") int offset);

    long count(@Param("q") InterviewSearchQuery query);
}
