package com.ats.candidate.api.controller;

import com.ats.candidate.api.request.ApplicationAccessRequest;
import com.ats.candidate.api.request.InternalMoveRequest;
import com.ats.candidate.api.request.InternalNoteRequest;
import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.candidate.application.contract.CvFile;
import com.ats.shared.exception.ResourceNotFoundException;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Service-to-service API behind {@link ApplicationDirectory}; guarded by the internal token, not by user JWTs. */
@RestController
@RequestMapping("/internal/applications/{id}")
public class InternalApplicationController {

    private final ApplicationDirectory applications;

    public InternalApplicationController(ApplicationDirectory applications) {
        this.applications = applications;
    }

    @GetMapping
    public ApplicationInfo findById(@PathVariable Long id) {
        return applications.findById(id).orElseThrow(() -> new ResourceNotFoundException("Application not found"));
    }

    /** The application, if this user may see or manage it; 403 otherwise. */
    @PostMapping("/access")
    public ApplicationInfo access(@PathVariable Long id, @Valid @RequestBody ApplicationAccessRequest request) {
        return request.manage() ? applications.ensureCanManage(id, request.user())
                : applications.ensureCanView(id, request.user());
    }

    @PostMapping("/moves")
    public ApplicationInfo move(@PathVariable Long id, @Valid @RequestBody InternalMoveRequest request) {
        return applications.moveTo(id, request.toStatus(), request.note(), request.actor());
    }

    @PostMapping("/notes")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void addNote(@PathVariable Long id, @Valid @RequestBody InternalNoteRequest request) {
        applications.addNote(id, request.authorId(), request.content());
    }

    /** 204 without a CV. */
    @GetMapping("/cv")
    public ResponseEntity<CvFile> cv(@PathVariable Long id) {
        return applications.loadCv(id).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }
}
