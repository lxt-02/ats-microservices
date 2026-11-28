package com.ats.reporting.infrastructure.persistence;

import com.ats.reporting.application.query.ReportFilter;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ReportingMapper {

    List<ApplicationRow> findApplications(@Param("f") ReportFilter filter);

    List<TransitionRow> findTransitions(@Param("f") ReportFilter filter);
}
