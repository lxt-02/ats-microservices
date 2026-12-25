package com.ats.privacy.infrastructure.persistence.repository;

import com.ats.privacy.domain.aggregate.PrivacyRequest;
import com.ats.privacy.domain.enums.ErasureService;
import com.ats.privacy.domain.enums.RequestStatus;
import com.ats.privacy.domain.enums.RequestType;
import com.ats.privacy.domain.repository.PrivacyRequestRepository;
import com.ats.privacy.infrastructure.persistence.mapper.PrivacyMyBatisMapper;
import com.ats.privacy.infrastructure.persistence.record.PrivacyRequestRecord;
import com.ats.privacy.infrastructure.persistence.record.PrivacyStepRecord;
import com.ats.privacy.infrastructure.persistence.record.PrivacySubjectRecord;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
public class MyBatisPrivacyRequestRepository implements PrivacyRequestRepository {

    private final PrivacyMyBatisMapper mapper;

    public MyBatisPrivacyRequestRepository(PrivacyMyBatisMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public PrivacyRequest save(PrivacyRequest request) {
        PrivacyRequestRecord record = toRecord(request);
        if (record.getId() == null) {
            mapper.insertRequest(record);
            if (!request.getCandidateIds().isEmpty()) {
                mapper.insertSubjects(record.getId(), request.getCandidateIds());
            }
            request.getSteps().keySet().forEach(service -> mapper.insertStep(record.getId(), service.name()));
        } else {
            mapper.updateRequest(record);
            request.getSteps().forEach((service, confirmedAt) -> {
                if (confirmedAt != null) {
                    mapper.confirmStep(record.getId(), service.name(), confirmedAt);
                }
            });
        }
        return toRequest(record, request.getCandidateIds(), request.getSteps());
    }

    @Override
    public Optional<PrivacyRequest> findById(Long id) {
        return Optional.ofNullable(mapper.findRequest(id)).map(record -> toRequests(List.of(record)).getFirst());
    }

    @Override
    public Optional<PrivacyRequest> lockById(Long id) {
        return Optional.ofNullable(mapper.lockRequest(id)).map(record -> toRequests(List.of(record)).getFirst());
    }

    @Override
    public List<PrivacyRequest> find(boolean all, int offset, int limit) {
        return toRequests(mapper.findRequests(all, offset, limit));
    }

    @Override
    public long count(boolean all) {
        return mapper.countRequests(all);
    }

    @Override
    public List<Long> findIdsInProgress(Instant createdBefore, long afterId, int limit) {
        return mapper.findIdsInProgress(createdBefore, afterId, limit);
    }

    private List<PrivacyRequest> toRequests(List<PrivacyRequestRecord> records) {
        if (records.isEmpty()) {
            return List.of();
        }
        List<Long> ids = records.stream().map(PrivacyRequestRecord::getId).toList();
        Map<Long, List<Long>> candidates = mapper.findSubjects(ids).stream()
                .collect(Collectors.groupingBy(PrivacySubjectRecord::getRequestId,
                        Collectors.mapping(PrivacySubjectRecord::getCandidateId, Collectors.toList())));
        Map<Long, List<PrivacyStepRecord>> steps = mapper.findSteps(ids).stream()
                .collect(Collectors.groupingBy(PrivacyStepRecord::getRequestId));
        return records.stream().map(record -> {
            Map<ErasureService, Instant> confirmed = new EnumMap<>(ErasureService.class);
            steps.getOrDefault(record.getId(), List.of()).forEach(step ->
                    confirmed.put(ErasureService.valueOf(step.getServiceName()), step.getConfirmedAt()));
            return toRequest(record, candidates.getOrDefault(record.getId(), List.of()), confirmed);
        }).toList();
    }

    private static PrivacyRequestRecord toRecord(PrivacyRequest request) {
        PrivacyRequestRecord record = new PrivacyRequestRecord();
        record.setId(request.getId());
        record.setRequestType(request.getType().name());
        record.setStatus(request.getStatus().name());
        record.setEmail(request.getEmail());
        record.setCreatedAt(request.getCreatedAt());
        record.setDueAt(request.getDueAt());
        record.setFinishedAt(request.getFinishedAt());
        record.setFinishedBy(request.getFinishedBy());
        record.setRefusalReason(request.getRefusalReason());
        record.setAlertedAt(request.getAlertedAt());
        return record;
    }

    private static PrivacyRequest toRequest(PrivacyRequestRecord record, List<Long> candidateIds,
                                            Map<ErasureService, Instant> steps) {
        return PrivacyRequest.restore(record.getId(), RequestType.valueOf(record.getRequestType()),
                RequestStatus.valueOf(record.getStatus()), record.getEmail(), candidateIds, steps,
                record.getCreatedAt(), record.getDueAt(), record.getFinishedAt(), record.getFinishedBy(),
                record.getRefusalReason(), record.getAlertedAt());
    }
}
