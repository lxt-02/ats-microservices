package com.ats.reporting.infrastructure.persistence;

import com.ats.reporting.application.query.ReportFilter;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface RecruitmentCostMapper {

    int insert(RecruitmentCostRecord record);

    int update(RecruitmentCostRecord record);

    int delete(@Param("id") Long id);

    RecruitmentCostRecord findById(@Param("id") Long id);

    /** Costs in the dates of the filter and, when it names jobs, of these jobs only. Latest first. */
    List<RecruitmentCostRecord> find(@Param("f") ReportFilter filter);
}
