package com.ats.interview.infrastructure.persistence.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface InterviewFileMapper {

    boolean isFileUsed(@Param("key") String key);
}
