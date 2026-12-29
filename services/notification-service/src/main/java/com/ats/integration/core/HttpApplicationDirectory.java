package com.ats.integration.core;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.candidate.application.contract.CvFile;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.feign.Found;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/** {@link ApplicationDirectory} of core-service over its internal API. */
@Component
class HttpApplicationDirectory implements ApplicationDirectory {

    private final CoreApi core;

    HttpApplicationDirectory(CoreApi core) {
        this.core = core;
    }

    @Override
    public Optional<ApplicationInfo> findById(Long applicationId) {
        return Found.in(() -> core.findApplication(applicationId));
    }

    @Override
    public Map<Long, ApplicationInfo> findByIds(Collection<Long> applicationIds) {
        throw new UnsupportedOperationException("Not needed outside core-service");
    }

    @Override
    public Optional<Long> findAssignedTeam(Long applicationId) {
        throw new UnsupportedOperationException("Not needed outside core-service");
    }

    @Override
    public ApplicationInfo ensureCanManage(Long applicationId, CurrentUser user) {
        return access(applicationId, user, true);
    }

    @Override
    public ApplicationInfo ensureCanView(Long applicationId, CurrentUser user) {
        return access(applicationId, user, false);
    }

    private ApplicationInfo access(Long applicationId, CurrentUser user, boolean manage) {
        return core.checkAccess(applicationId, new CoreApi.Access(user.userId(), user.roles(), manage));
    }

    @Override
    public ApplicationInfo moveTo(Long applicationId, String targetStatus, String note, String actor) {
        return core.moveApplication(applicationId, new CoreApi.Move(targetStatus, note, actor));
    }

    @Override
    public void addNote(Long applicationId, Long authorId, String content) {
        core.addNote(applicationId, new CoreApi.Note(authorId, content));
    }

    @Override
    public Optional<CvFile> loadCv(Long applicationId) {
        return Found.in(() -> core.findCv(applicationId));
    }
}
