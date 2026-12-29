package com.ats.integration.identity;

import com.ats.shared.exception.ExternalServiceException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HttpDepartmentDirectoryTest {

    @Test
    void knownNamesAreShownWhileIdentityServiceIsUnavailable() {
        IdentityApi identity = mock(IdentityApi.class);
        HttpDepartmentDirectory departments = new HttpDepartmentDirectory(identity);
        when(identity.findDepartmentNames(any())).thenReturn(Map.of(1L, "Engineering"));
        departments.findNames(List.of(1L, 2L));

        when(identity.findDepartmentNames(any())).thenThrow(new ExternalServiceException("down", null));

        assertEquals(Map.of(1L, "Engineering"), departments.findNames(List.of(1L)));
        assertThrows(ExternalServiceException.class, () -> departments.findNames(List.of(1L, 2L)));
    }
}
