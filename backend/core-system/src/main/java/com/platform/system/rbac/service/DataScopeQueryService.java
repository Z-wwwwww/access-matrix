package com.platform.system.rbac.service;

import com.platform.core.common.context.RequestContext;
import com.platform.core.infrastructure.security.rbac.DataScopeGrants;
import com.platform.core.infrastructure.security.rbac.UserDataScopeLookup;
import com.platform.system.auth.entity.UserEntity;
import com.platform.system.auth.mapper.UserMapper;
import com.platform.system.rbac.entity.DeptEntity;
import com.platform.system.rbac.entity.RoleEntity;
import com.platform.system.rbac.entity.UserRoleDeptEntity;
import com.platform.system.rbac.entity.UserRoleEntity;
import com.platform.system.rbac.mapper.DeptMapper;
import com.platform.system.rbac.mapper.PermissionMapper;
import com.platform.system.rbac.mapper.RoleDeptMapper;
import com.platform.system.rbac.mapper.RoleMapper;
import com.platform.system.rbac.mapper.UserRoleDeptMapper;
import com.platform.system.rbac.mapper.UserRoleMapper;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Loads a user's data-scope grants: one per enabled role, pairing the role's
 * permission codes with the rows it covers under the five scope modes
 * (ALL / DEPT_AND_SUB / DEPT / SELF / CUSTOM).
 *
 * <p>The scope of a role comes from the user's <b>assignment</b> when that sets
 * one ({@code core_rbac_user_role.data_scope}, with CUSTOM departments in
 * {@code core_rbac_user_role_dept}), otherwise from the role's default
 * ({@code core_rbac_role.data_scope} / {@code core_rbac_role_dept}).
 *
 * <p>Roles are deliberately NOT merged here — {@link DataScopeGrants} unions
 * only those that carry the permission in question.
 *
 * <p>Caffeine-cached per userId in the {@code userDataScope} cache (5 min,
 * see {@code application.yml}). Cache is invalidated by
 * {@code PermissionCacheService.evictUser/evictRole}, which role, permission
 * and assignment changes all go through.
 */
@Service
public class DataScopeQueryService implements UserDataScopeLookup {

    public static final int SCOPE_ALL          = 1;
    public static final int SCOPE_DEPT_AND_SUB = 2;
    public static final int SCOPE_DEPT         = 3;
    public static final int SCOPE_SELF         = 4;
    public static final int SCOPE_CUSTOM       = 5;

    private final UserMapper userMapper;
    private final RoleMapper roleMapper;
    private final RoleDeptMapper roleDeptMapper;
    private final UserRoleMapper userRoleMapper;
    private final UserRoleDeptMapper userRoleDeptMapper;
    private final DeptMapper deptMapper;
    private final PermissionMapper permissionMapper;

    public DataScopeQueryService(UserMapper userMapper,
                                 RoleMapper roleMapper,
                                 RoleDeptMapper roleDeptMapper,
                                 UserRoleMapper userRoleMapper,
                                 UserRoleDeptMapper userRoleDeptMapper,
                                 DeptMapper deptMapper,
                                 PermissionMapper permissionMapper) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.roleDeptMapper = roleDeptMapper;
        this.userRoleMapper = userRoleMapper;
        this.userRoleDeptMapper = userRoleDeptMapper;
        this.deptMapper = deptMapper;
        this.permissionMapper = permissionMapper;
    }

    @Override
    @Cacheable(value = "userDataScope", key = "#userId", unless = "#result == null")
    public DataScopeGrants loadGrants(String userId) {
        if (userId == null || userId.isBlank()) return DataScopeGrants.empty(null);

        // Tenant from RequestContext (post-auth JWT tid). Mapper queries are tenant-scoped explicitly.
        String tenantId = RequestContext.tenantIdOrDefault();
        List<RoleEntity> roles = roleMapper.findRolesByUserId(userId, tenantId);
        if (roles.isEmpty()) return DataScopeGrants.empty(userId);

        Map<String, Integer> overrides = new HashMap<>();
        for (UserRoleEntity link : userRoleMapper.findActiveByUserId(userId, tenantId)) {
            if (link.getDataScope() != null) overrides.put(link.getRoleId(), link.getDataScope());
        }
        Map<String, List<String>> overrideDepts = new HashMap<>();
        if (overrides.containsValue(SCOPE_CUSTOM)) {
            for (UserRoleDeptEntity d : userRoleDeptMapper.findActiveByUserId(userId, tenantId)) {
                overrideDepts.computeIfAbsent(d.getRoleId(), k -> new ArrayList<>()).add(d.getDeptId());
            }
        }

        UserEntity user = userMapper.selectById(userId);
        String userDeptId = user == null ? null : user.getDeptId();

        List<DataScopeGrants.Grant> grants = new ArrayList<>();
        for (RoleEntity role : roles) {
            Integer override = overrides.get(role.getId());
            Integer mode = override != null ? override : role.getDataScope();
            if (mode == null) continue;
            List<String> customDepts = mode != SCOPE_CUSTOM ? List.of()
                    : override != null ? overrideDepts.getOrDefault(role.getId(), List.of())
                    : roleDeptMapper.findDeptIdsByRoleId(role.getId(), tenantId);
            grants.add(grant(
                    new HashSet<>(permissionMapper.findPermissionCodesByRoleId(role.getId(), tenantId)),
                    mode, userDeptId, customDepts, tenantId));
        }
        return new DataScopeGrants(userId, grants);
    }

    /** What {@code permissions} under scope {@code mode} open up for someone in {@code holderDeptId}. */
    public DataScopeGrants.Grant grant(Set<String> permissions, int mode, String holderDeptId,
                                       Collection<String> customDeptIds, String tenantId) {
        Set<String> deptIds = switch (mode) {
            case SCOPE_DEPT_AND_SUB -> ownSubtree(holderDeptId, tenantId);
            case SCOPE_DEPT -> holderDeptId == null ? Set.of() : Set.of(holderDeptId);
            case SCOPE_CUSTOM -> subtrees(customDeptIds, tenantId);
            default -> Set.of();   // ALL / SELF carry no depts; unknown code contributes nothing
        };
        return new DataScopeGrants.Grant(permissions, mode == SCOPE_ALL, deptIds, mode == SCOPE_SELF);
    }

    /** The user's own department and everything below it. */
    private Set<String> ownSubtree(String userDeptId, String tenantId) {
        if (userDeptId == null) return Set.of();
        DeptEntity dept = deptMapper.selectById(userDeptId);
        if (dept == null || dept.getPath() == null) return Set.of(userDeptId);
        return new HashSet<>(deptMapper.findSubtreeIds(dept.getPath(), tenantId));
    }

    /**
     * Each explicit dept also includes its subtree. A dept whose row is gone
     * (mark=0 — possible via manual SQL; the delete flow cascades the bindings)
     * contributes NOTHING: adding the raw id would keep rows stamped with a
     * deleted dept visible, the opposite of the fail-closed rule a disabled dept
     * gets (findSubtreeIds filters status=1, excluding it).
     */
    private Set<String> subtrees(Collection<String> deptIds, String tenantId) {
        Set<String> out = new HashSet<>();
        for (String id : deptIds) {
            DeptEntity dept = deptMapper.selectById(id);
            if (dept == null) continue;
            if (dept.getPath() != null) {
                out.addAll(deptMapper.findSubtreeIds(dept.getPath(), tenantId));
            } else {
                out.add(id);
            }
        }
        return out;
    }
}
