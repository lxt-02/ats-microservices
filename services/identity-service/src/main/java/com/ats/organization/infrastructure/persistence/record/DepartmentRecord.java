package com.ats.organization.infrastructure.persistence.record;

import com.ats.shared.persistence.SoftDeletableRecord;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Row of table {@code departments}. */
@Getter
@Setter
@NoArgsConstructor
public class DepartmentRecord extends SoftDeletableRecord {

    private Long parentId;
    private String departmentName;
    private String description;
}
