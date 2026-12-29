package com.ats.integration.identity;

import com.ats.organization.application.contract.DepartmentDirectory;
import com.ats.shared.exception.ExternalServiceException;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Department names are part of most lists and reports. While identity-service is unavailable the last known names are
 * used, so that recruiters can go on working; a department never seen before is still an error.
 */
class HttpDepartmentDirectory implements DepartmentDirectory {

    private final IdentityApi identity;
    private final Map<Long, String> lastKnown = new ConcurrentHashMap<>();

    HttpDepartmentDirectory(IdentityApi identity) {
        this.identity = identity;
    }

    @Override
    public boolean exists(Long departmentId) {
        return departmentId != null && findNames(List.of(departmentId)).containsKey(departmentId);
    }

    @Override
    public Map<Long, String> findNames(Collection<Long> departmentIds) {
        if (departmentIds == null) {
            return Map.of();
        }
        List<Long> ids = departmentIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        try {
            Map<Long, String> names = identity.findDepartmentNames(ids);
            lastKnown.keySet().removeAll(ids);
            lastKnown.putAll(names);
            return names;
        } catch (ExternalServiceException ex) {
            if (!lastKnown.keySet().containsAll(ids)) {
                throw ex;
            }
            return ids.stream().collect(Collectors.toMap(id -> id, lastKnown::get));
        }
    }
}
