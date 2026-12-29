package com.platform.system.rbac.service;

import com.platform.core.common.context.RequestContext;
import com.platform.core.common.error.BusinessException;
import com.platform.core.common.error.ErrorCode;
import com.platform.core.common.security.PermissionMatcher;
import com.platform.core.infrastructure.security.rbac.DataScopeDecision;
import com.platform.core.infrastructure.security.rbac.DataScopeGrants;
import com.platform.core.infrastructure.security.rbac.DataScopeGrants.Grant;
import com.platform.core.infrastructure.security.rbac.DataScopeResolver;
import com.platform.system.auth.entity.UserEntity;
import com.platform.system.rbac.dto.RoleHolderScope;
import com.platform.system.rbac.dto.UserDto;
import com.platform.system.rbac.entity.RoleEntity;
import com.platform.system.rbac.mapper.PermissionMapper;
import com.platform.system.rbac.mapper.RoleDeptMapper;
import com.platform.system.rbac.mapper.RoleMapper;
import com.platform.system.rbac.mapper.UserRoleDeptMapper;
import com.platform.system.rbac.mapper.UserRoleMapper;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What an administrator may hand out: never more than they hold themselves.
 *
 * <p>{@code role:update} and {@code user:update} would otherwise be worth every
 * permission in the tenant — add whatever you like to a role you hold, or give a
 * stronger role to a second account. Two rules close that:
 * <ol>
 *   <li>nobody edits a role they hold ({@link #assertNotOwnRole}) — except the tenant
 *       super admin, who has nothing to gain by it and may be the only one able to;</li>
 *   <li>each permission handed out must be the caller's own, over at least the rows
 *       the receiver ends up with ({@code error.grant.beyondOwn}).</li>
 * </ol>
 *
 * <p>Only what a change ADDS is checked, so an administrator can still save a role
 * or a user that already carries more than they do, and can always take things away.
 * The tenant super admin ({@code tenant:*}, scope ALL) passes every check.
 *
 * <p>Moving a user or a department is not a grant and is not checked: a "own
 * department" scope follows the department by design, and placing people is what
 * {@code user:update} is for.
 */
@Component
public class GrantCeiling {

    private final DataScopeResolver scopeResolver;
    private final DataScopeQueryService scopes;
    private final RoleMapper roleMapper;
    private final RoleDeptMapper roleDeptMapper;
    private final UserRoleMapper userRoleMapper;
    private final UserRoleDeptMapper userRoleDeptMapper;
    private final PermissionMapper permissionMapper;

    public GrantCeiling(DataScopeResolver scopeResolver,
                        DataScopeQueryService scopes,
                        RoleMapper roleMapper,
                        RoleDeptMapper roleDeptMapper,
                        UserRoleMapper userRoleMapper,
                        UserRoleDeptMapper userRoleDeptMapper,
                        PermissionMapper permissionMapper) {
        this.scopeResolver = scopeResolver;
        this.scopes = scopes;
        this.roleMapper = roleMapper;
        this.roleDeptMapper = roleDeptMapper;
        this.userRoleMapper = userRoleMapper;
        this.userRoleDeptMapper = userRoleDeptMapper;
        this.permissionMapper = permissionMapper;
    }

    /**
     * Serialise changes to these roles until the transaction ends. The checks compare
     * a change with what the role already grants; two changes checked side by side
     * (add a permission / widen the scope) could each pass and together exceed the
     * ceiling. Call before reading the role.
     */
    public void lockRoles(Collection<String> roleIds) {
        if (!roleIds.isEmpty()) roleMapper.lockForGrant(roleIds, RequestContext.tenantIdOrDefault());
    }

    public void assertNotOwnRole(String roleId) {
        if (scopeResolver.decisionFor(PermissionMatcher.TENANT_SUPER).unrestricted()) return;
        String me = RequestContext.userId();
        if (me != null && userRoleMapper.existsActiveLink(me, roleId, RequestContext.tenantIdOrDefault()) != null) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "error.role.ownRoleForbidden");
        }
    }

    /** These permissions are being added to the role, for everyone who holds it. */
    public void assertCanAddPermissions(RoleEntity role, Collection<String> codes) {
        assertWithin(codes, role, true);
    }

    /** The role is being switched on: its holders gain everything it carries. */
    public void assertCanEnable(RoleEntity role) {
        assertWithin(permissionsOf(role), role, true);
    }

    /** The role's default scope is changing to {@code role.getDataScope()}. */
    public void assertCanChangeScope(RoleEntity role) {
        assertWithin(permissionsOf(role), role, false);
    }

    /** These departments are being added to the role's CUSTOM default scope. */
    public void assertCanAddDepts(RoleEntity role, Collection<String> deptIds) {
        assertCovered(permissionsOf(role), List.of(reach(DataScopeQueryService.SCOPE_CUSTOM, null, deptIds)));
    }

    /** {@code user} is being given this role (or a different scope for it). */
    public void assertCanAssign(UserEntity user, UserDto.RoleAssignment a) {
        RoleEntity role = roleMapper.selectById(a.roleId());
        boolean inherits = a.dataScope() == null;
        assertCovered(permissionsOf(role), List.of(reach(
                inherits ? role.getDataScope() : a.dataScope(),
                user.getDeptId(),
                inherits ? defaultDepts(role) : a.deptIds())));
    }

    private void assertWithin(Collection<String> codes, RoleEntity role, boolean includeOverrides) {
        if (codes.isEmpty() || coversEverything(codes)) return;
        String tenantId = RequestContext.tenantIdOrDefault();
        List<Grant> reaches = new ArrayList<>();
        // Whoever holds it now or later: ALL and CUSTOM do not depend on the holder.
        reaches.add(reach(role.getDataScope(), null, defaultDepts(role)));
        for (RoleHolderScope h : userRoleMapper.findHolderScopes(role.getId(), tenantId)) {
            if (h.getDataScope() == null) {
                reaches.add(reach(role.getDataScope(), h.getDeptId(), List.of()));
            } else if (includeOverrides) {
                reaches.add(reach(h.getDataScope(), h.getDeptId(), List.of()));
            }
        }
        if (includeOverrides) {
            reaches.add(reach(DataScopeQueryService.SCOPE_CUSTOM, null,
                    userRoleDeptMapper.findDeptIdsByRoleId(role.getId(), tenantId)));
        }
        assertCovered(codes, reaches);
    }

    private void assertCovered(Collection<String> codes, List<Grant> reaches) {
        DataScopeGrants mine = scopeResolver.currentGrants();
        for (String code : codes) {
            DataScopeDecision own = mine.decisionFor(code);
            if (mine.holds(code) && reaches.stream().allMatch(r -> covers(own, r))) continue;
            throw new BusinessException(ErrorCode.FORBIDDEN, "error.grant.beyondOwn");
        }
    }

    /** Spares the common caller, the tenant super admin, the per-holder queries. */
    private boolean coversEverything(Collection<String> codes) {
        DataScopeGrants mine = scopeResolver.currentGrants();
        return codes.stream().allMatch(c -> mine.decisionFor(c).unrestricted());
    }

    /** "Own rows only" is always coverable: it opens nothing the receiver did not create. */
    private static boolean covers(DataScopeDecision own, Grant reach) {
        return own.unrestricted() || (!reach.all() && own.visibleDeptIds().containsAll(reach.deptIds()));
    }

    private Grant reach(int mode, String holderDeptId, Collection<String> customDeptIds) {
        Grant g = scopes.grant(Set.of(), mode, holderDeptId, customDeptIds, RequestContext.tenantIdOrDefault());
        if (mode != DataScopeQueryService.SCOPE_CUSTOM) return g;
        // A disabled department grants nothing today but would once re-enabled, so it
        // counts by its own id, which only an unrestricted caller covers.
        Set<String> deptIds = new HashSet<>(g.deptIds());
        deptIds.addAll(customDeptIds);
        return new Grant(Set.of(), g.all(), deptIds, g.self());
    }

    private List<String> permissionsOf(RoleEntity role) {
        return permissionMapper.findPermissionCodesByRoleId(role.getId(), RequestContext.tenantIdOrDefault());
    }

    private List<String> defaultDepts(RoleEntity role) {
        return role.getDataScope() == DataScopeQueryService.SCOPE_CUSTOM
                ? roleDeptMapper.findActiveDeptIdsByRoleId(role.getId(), RequestContext.tenantIdOrDefault())
                : List.of();
    }
}
