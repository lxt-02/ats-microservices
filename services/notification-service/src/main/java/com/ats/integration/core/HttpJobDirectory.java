package com.ats.integration.core;

import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.job.application.contract.JobRequirements;
import com.ats.job.application.contract.JobSalary;
import com.ats.shared.web.InternalApiClient;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** {@link JobDirectory} of core-service over its internal API; only jobs by id are needed here. */
@Component
class HttpJobDirectory implements JobDirectory {

    private final InternalApiClient coreApi;

    HttpJobDirectory(InternalApiClient coreApi) {
        this.coreApi = coreApi;
    }

    @Override
    public Optional<JobInfo> findById(Long jobId) {
        return coreApi.find(JobInfo.class, "/internal/jobs/{id}", jobId);
    }

    @Override
    public Map<Long, JobInfo> findByIds(Collection<Long> jobIds) {
        throw notNeeded();
    }

    @Override
    public Optional<JobSalary> findSalary(Long jobId) {
        throw notNeeded();
    }

    @Override
    public Optional<JobRequirements> findRequirements(Long jobId) {
        throw notNeeded();
    }

    @Override
    public Set<Long> findJobIdsAssignedTo(Long userId) {
        throw notNeeded();
    }

    private static UnsupportedOperationException notNeeded() {
        return new UnsupportedOperationException("Not needed outside core-service");
    }
}
