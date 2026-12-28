package com.ats.candidate.infrastructure.persistence.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CvFileMapper {

    boolean isFileUsed(@Param("key") String key);
}
