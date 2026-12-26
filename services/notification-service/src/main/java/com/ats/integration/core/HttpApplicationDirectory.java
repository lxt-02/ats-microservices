package com.ats.integration.core;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.candidate.application.contract.CvFile;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.web.InternalApiClient;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** {@link ApplicationDirectory} of core-service over its internal API. */
@Component
class HttpApplicationDirectory implements ApplicationDirectory {

    private static final String PATH = "/internal/applications/{id}";

    private final InternalApiClient coreApi;

    HttpApplicationDirectory(InternalApiClient coreApi) {
        this.coreApi = coreApi;
    }

    @Override
    public Optional<ApplicationInfo> findById(Long applicationId) {
        return coreApi.find(ApplicationInfo.class, PATH, applicationId);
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
        return coreApi.post(new Access(user.userId(), user.roles(), manage), ApplicationInfo.class,
                PATH + "/access", applicationId);
    }

    @Override
    public ApplicationInfo moveTo(Long applicationId, String targetStatus, String note, String actor) {
        Map<String, String> move = new HashMap<>();
        move.put("toStatus", targetStatus);
        move.put("note", note);
        move.put("actor", actor);
        return coreApi.post(move, ApplicationInfo.class, PATH + "/moves", applicationId);
    }

    @Override
    public void addNote(Long applicationId, Long authorId, String content) {
        coreApi.post(Map.of("authorId", authorId, "content", content), Void.class, PATH + "/notes", applicationId);
    }

    @Override
    public Optional<CvFile> loadCv(Long applicationId) {
        return coreApi.find(CvFile.class, PATH + "/cv", applicationId);
    }

    private record Access(Long userId, Set<String> roles, boolean manage) {
    }
}
