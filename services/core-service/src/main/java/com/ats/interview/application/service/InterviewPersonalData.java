package com.ats.interview.application.service;

import com.ats.interview.application.port.out.InterviewDataStore;
import com.ats.interview.application.port.out.InterviewFileStorage;
import com.ats.interview.domain.aggregate.Interview;
import com.ats.interview.domain.repository.InterviewRepository;
import com.ats.privacy.application.contract.PersonalData;
import com.ats.privacy.application.contract.PersonalDataHolder;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/** Last, because closing the applications has just cancelled the interviews that were still planned. */
@Service
@Order(3)
public class InterviewPersonalData implements PersonalDataHolder {

    private final InterviewRepository interviewRepository;
    private final InterviewDataStore store;
    private final InterviewFileStorage fileStorage;

    public InterviewPersonalData(InterviewRepository interviewRepository, InterviewDataStore store,
                                 InterviewFileStorage fileStorage) {
        this.interviewRepository = interviewRepository;
        this.store = store;
        this.fileStorage = fileStorage;
    }

    /** Scores and comments are internal. */
    @Override
    public PersonalData export(Subject subject) {
        return new PersonalData("interviews", subject.applicationIds().stream()
                .flatMap(id -> interviewRepository.findByApplicationId(id).stream())
                .map(InterviewPersonalData::describe).toList(), Map.of());
    }

    private static Map<String, Object> describe(Interview interview) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("round", interview.getRound());
        data.put("scheduledAt", interview.getScheduledAt());
        data.put("durationMinutes", interview.getDurationMinutes());
        data.put("location", interview.getLocation());
        data.put("status", interview.getStatus());
        return data;
    }

    @Override
    public void erase(Subject subject, Instant now) {
        store.anonymise(subject.candidateId(), now);
    }

    @Override
    public boolean deleteFiles(Subject subject) {
        boolean done = true;
        for (Map.Entry<Long, String> file : store.findFiles(subject.candidateId()).entrySet()) {
            if (fileStorage.delete(file.getValue())) {
                store.forgetFile(file.getKey());
            } else {
                done = false;
            }
        }
        return done;
    }
}
