package com.platform.system.rbac.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.platform.system.rbac.entity.UserRoleDeptEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface UserRoleDeptMapper extends BaseMapper<UserRoleDeptEntity> {

    /**
     * Departments of every CUSTOM per-assignment scope the user has, tenant-scoped.
     * Only departments that still exist — like {@code RoleDeptMapper.findActiveDeptIdsByRoleId},
     * a deleted one must neither widen a scope nor come back as a ghost selection.
     */
    @Select("""
            SELECT urd.*
              FROM core_rbac_user_role_dept urd
              JOIN core_rbac_dept d
                ON d.id = urd.dept_id AND d.mark = 1 AND d.tenant_id = #{tenantId}
             WHERE urd.user_id = #{userId}
               AND urd.mark = 1
               AND urd.tenant_id = #{tenantId}
            """)
    List<UserRoleDeptEntity> findActiveByUserId(@Param("userId") String userId,
                                                @Param("tenantId") String tenantId);

    /** Departments any holder of this role is individually scoped to, tenant-scoped. */
    @Select("""
            SELECT DISTINCT dept_id
              FROM core_rbac_user_role_dept
             WHERE role_id = #{roleId}
               AND mark = 1
               AND tenant_id = #{tenantId}
            """)
    List<String> findDeptIdsByRoleId(@Param("roleId") String roleId,
                                     @Param("tenantId") String tenantId);

    /** Distinct users whose role assignment names this department as its custom scope, tenant-scoped. */
    @Select("""
            SELECT COUNT(DISTINCT user_id)
              FROM core_rbac_user_role_dept
             WHERE dept_id = #{deptId}
               AND mark = 1
               AND tenant_id = #{tenantId}
            """)
    Long countUsersByDeptId(@Param("deptId") String deptId,
                            @Param("tenantId") String tenantId);
}
