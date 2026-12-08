package com.ats.interview.infrastructure.persistence.mapper;

import com.ats.interview.infrastructure.persistence.record.InterviewTemplateRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface InterviewTemplateMyBatisMapper {

    int insert(InterviewTemplateRecord record);

    int update(InterviewTemplateRecord record);

    InterviewTemplateRecord findActiveById(@Param("id") Long id);

    List<InterviewTemplateRecord> findAll(@Param("active") Boolean active);
}
