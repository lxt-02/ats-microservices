package com.ats.candidate.application.usecase;

import com.ats.candidate.application.port.out.CvFileStorage;
import com.ats.candidate.application.response.CvDownload;
import com.ats.candidate.application.service.CandidateAccessPolicy;
import com.ats.candidate.application.service.CandidateLoader;
import com.ats.candidate.application.service.CvLinks;
import com.ats.candidate.domain.aggregate.Cv;
import com.ats.shared.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The original CV document. */
@Service
public class DownloadCvUseCase {

    private final CandidateLoader candidateLoader;
    private final CandidateAccessPolicy accessPolicy;
    private final CvFileStorage storage;
    private final CvLinks links;

    public DownloadCvUseCase(CandidateLoader candidateLoader, CandidateAccessPolicy accessPolicy,
                             CvFileStorage storage, CvLinks links) {
        this.candidateLoader = candidateLoader;
        this.accessPolicy = accessPolicy;
        this.storage = storage;
        this.links = links;
    }

    @Transactional(readOnly = true)
    public CvDownload execute(Long candidateId, Long cvId, CurrentUser user) {
        accessPolicy.ensureCanViewCv(candidateId, cvId, user);
        return load(candidateId, cvId);
    }

    @Transactional(readOnly = true)
    public CvLinks.Link createLink(Long candidateId, Long cvId, CurrentUser user) {
        accessPolicy.ensureCanViewCv(candidateId, cvId, user);
        return links.create(candidateId, cvId);
    }

    /** For whoever has a link from {@link #createLink}. */
    @Transactional(readOnly = true)
    public CvDownload openLink(String token) {
        CvLinks.Target target = links.read(token);
        return load(target.candidateId(), target.cvId());
    }

    private CvDownload load(Long candidateId, Long cvId) {
        Cv cv = candidateLoader.loadCv(candidateId, cvId);
        return new CvDownload(cv.getFileName(), cv.getFileType().name(), storage.load(cv.getStorageKey()));
    }
}
