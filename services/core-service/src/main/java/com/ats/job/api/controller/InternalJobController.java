package com.ats.job.api.controller;

import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.shared.exception.ResourceNotFoundException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Service-to-service API behind {@link JobDirectory}; guarded by the internal token, not by user JWTs. */
@RestController
@RequestMapping("/internal/jobs")
public class InternalJobController {

    private final JobDirectory jobs;

    public InternalJobController(JobDirectory jobs) {
        this.jobs = jobs;
    }

    @GetMapping("/{id}")
    public JobInfo findById(@PathVariable Long id) {
        return jobs.findById(id).orElseThrow(() -> new ResourceNotFoundException("Job not found"));
    }
}
