package com.ats.interview.infrastructure.persistence.repository;

import com.ats.interview.application.port.out.InterviewDataStore;
import com.ats.interview.infrastructure.persistence.mapper.InterviewMyBatisMapper;
import com.ats.interview.infrastructure.persistence.record.InterviewRecord;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Map;
import java.util.stream.Collectors;

@Repository
public class MyBatisInterviewDataStore implements InterviewDataStore {

    private final InterviewMyBatisMapper mapper;

    public MyBatisInterviewDataStore(InterviewMyBatisMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void anonymise(Long candidateId, Instant now) {
        mapper.eraseTexts(candidateId, now);
    }

    @Override
    public Map<Long, String> findFiles(Long candidateId) {
        return mapper.findWithFile(candidateId).stream()
                .collect(Collectors.toMap(InterviewRecord::getId, InterviewRecord::getNotesFileKey));
    }

    @Override
    public void forgetFile(Long interviewId) {
        mapper.forgetFile(interviewId);
    }
}
