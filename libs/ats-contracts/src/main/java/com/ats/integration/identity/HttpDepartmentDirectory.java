package com.ats.integration.identity;

import com.ats.organization.application.contract.DepartmentDirectory;
import com.ats.shared.web.InternalApiClient;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

class HttpDepartmentDirectory implements DepartmentDirectory {

    private final InternalApiClient identity;

    HttpDepartmentDirectory(InternalApiClient identity) {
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
        String ids = departmentIds.stream().filter(Objects::nonNull).distinct().map(String::valueOf)
                .collect(Collectors.joining(","));
        return ids.isEmpty() ? Map.of() : identity.get(Names.class, "/internal/departments/names?ids={ids}", ids);
    }

    static class Names extends HashMap<Long, String> {
    }
}
