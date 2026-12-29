package com.ats.integration.identity;

import com.ats.organization.application.contract.DepartmentDirectory;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

class HttpDepartmentDirectory implements DepartmentDirectory {

    private final IdentityApi identity;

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
        return ids.isEmpty() ? Map.of() : identity.findDepartmentNames(ids);
    }
}
