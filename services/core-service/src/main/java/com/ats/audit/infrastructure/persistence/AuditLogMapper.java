package com.ats.audit.infrastructure.persistence;

import com.ats.audit.application.query.AuditLogQuery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface AuditLogMapper {

    int insert(AuditLogRecord record);

    List<AuditLogRecord> find(@Param("query") AuditLogQuery query, @Param("limit") int limit,
                              @Param("offset") int offset);

    long count(@Param("query") AuditLogQuery query);
}
