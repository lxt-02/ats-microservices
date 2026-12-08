package com.ats.integration.identity;

import com.ats.organization.application.contract.DepartmentDirectory;
import com.ats.shared.exception.ExternalServiceException;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

class HttpDepartmentDirectory implements DepartmentDirectory {

    private static final ParameterizedTypeReference<Map<Long, String>> NAMES = new ParameterizedTypeReference<>() {
    };

    private final RestClient client;

    HttpDepartmentDirectory(RestClient client) {
        this.client = client;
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
            return client.get()
                    .uri(uri -> uri.path("/internal/departments/names").queryParam("ids", ids).build())
                    .retrieve()
                    .body(NAMES);
        } catch (RestClientException ex) {
            throw new ExternalServiceException("Identity service is unavailable", ex);
        }
    }
}
