package com.ats.integration.identity;

import com.ats.shared.security.access.AccessGrants;
import com.ats.user.application.response.UserResponse;
import feign.CollectionFormat;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** The internal API of identity-service. */
@FeignClient(name = "identity-service", url = "${ats.identity.url}", path = "/internal")
public interface IdentityApi {

    @GetMapping("/users/{id}")
    UserResponse findUser(@PathVariable("id") Long id);

    @GetMapping("/users")
    List<UserResponse> findActiveUsers(@RequestParam("role") String role);

    @GetMapping("/users/{id}/grants")
    AccessGrants findGrants(@PathVariable("id") Long userId);

    @GetMapping("/departments/names")
    @org.springframework.cloud.openfeign.CollectionFormat(CollectionFormat.CSV)
    Map<Long, String> findDepartmentNames(@RequestParam("ids") Collection<Long> ids);
}
