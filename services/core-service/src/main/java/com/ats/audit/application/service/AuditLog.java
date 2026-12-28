package com.ats.audit.application.service;

import com.ats.audit.application.query.AuditLogQuery;
import com.ats.audit.application.response.AuditLogResponse;
import com.ats.audit.infrastructure.persistence.AuditLogMapper;
import com.ats.audit.infrastructure.persistence.AuditLogRecord;
import com.ats.shared.audit.AuditEntry;
import com.ats.shared.audit.AuditTrail;
import com.ats.shared.web.PageResponse;
import com.ats.user.application.contract.UserAccountContract;
import com.ats.user.application.response.UserResponse;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Keeps the entries of this service, in the transaction of the change, and those of the other services. */
@Service
public class AuditLog implements AuditTrail {

    private final AuditLogMapper mapper;
    private final UserAccountContract users;
    private final ObjectMapper json;

    public AuditLog(AuditLogMapper mapper, UserAccountContract users, ObjectMapper json) {
        this.mapper = mapper;
        this.users = users;
        this.json = json;
    }

    @Override
    public void record(AuditEntry entry) {
        AuditLogRecord record = new AuditLogRecord();
        record.setEntityType(entry.entityType());
        record.setEntityId(entry.entityId());
        record.setAction(entry.action().name());
        record.setChanges(json.writeValueAsString(entry.changes()));
        record.setUserId(entry.userId());
        record.setIpAddress(entry.ipAddress());
        record.setOccurredAt(entry.occurredAt());
        mapper.insert(record);
    }

    public PageResponse<AuditLogResponse> find(AuditLogQuery query, int page, int size) {
        List<AuditLogRecord> records = mapper.find(query, size, (page - 1) * size);
        Map<Long, String> names = new HashMap<>();
        records.stream().map(AuditLogRecord::getUserId).filter(Objects::nonNull).distinct()
                .forEach(id -> users.findById(id).map(UserResponse::fullName)
                        .ifPresent(name -> names.put(id, name)));
        return PageResponse.of(records.stream().map(record -> new AuditLogResponse(record.getId(),
                record.getEntityType(), record.getEntityId(), record.getAction(),
                List.of(json.readValue(record.getChanges(), AuditEntry.Change[].class)), record.getUserId(),
                names.get(record.getUserId()), record.getIpAddress(), record.getOccurredAt())).toList(),
                page, size, mapper.count(query));
    }
}
