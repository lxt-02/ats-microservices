package com.ats.user.infrastructure.persistence.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Set;

@Mapper
public interface RolePermissionMyBatisMapper {

    Set<String> findPermissions(@Param("role") String role);
}
