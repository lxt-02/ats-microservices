package com.ats.candidate.api.controller;

import com.ats.candidate.application.usecase.DownloadCvUseCase;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Opens a CV with a signed link (NFR-SEC-08); 404 after 15 minutes. */
@RestController
public class CvLinkController {

    static final String PATH = "/api/v1/public/cv-files/";

    private final DownloadCvUseCase useCase;

    public CvLinkController(DownloadCvUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping(PATH + "{token}")
    public ResponseEntity<byte[]> open(@PathVariable String token) {
        return CvFileResponses.inline(useCase.openLink(token));
    }
}
