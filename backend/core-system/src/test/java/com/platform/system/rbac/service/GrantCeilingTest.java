package com.platform.system.rbac.service;

import com.platform.core.common.context.RequestContext;
import com.platform.core.common.error.BusinessException;
import com.platform.core.common.error.ErrorCode;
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
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** An administrator can never hand out more than they hold — see {@link GrantCeiling}. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GrantCeilingTest {

    private static final int ALL = 1, DEPT = 3, SELF = 4, CUSTOM = 5;

    @Mock DataScopeResolver scopeResolver;
    @Mock DataScopeQueryService scopes;
    @Mock RoleMapper roleMapper;
    @Mock RoleDeptMapper roleDeptMapper;
    @Mock UserRoleMapper userRoleMapper;
    @Mock UserRoleDeptMapper userRoleDeptMapper;
    @Mock PermissionMapper permissionMapper;

    private GrantCeiling ceiling;

    @BeforeEach
    void setUp() {
        ceiling = new GrantCeiling(scopeResolver, scopes, roleMapper, roleDeptMapper,
                userRoleMapper, userRoleDeptMapper, permissionMapper);
        RequestContext.set("acme", "me", "me", Locale.JAPAN, "t");
        // A flat department tree: every scope resolves to exactly the departments it names.
        when(scopes.grant(any(), anyInt(), any(), any(), anyString())).thenAnswer(inv -> {
            int mode = inv.getArgument(1);
            String dept = inv.getArgument(2);
            Collection<String> custom = inv.getArgument(3);
            return new Grant(Set.of(), mode == ALL,
                    mode == CUSTOM ? Set.copyOf(custom) : mode == DEPT && dept != null ? Set.of(dept) : Set.of(),
                    mode == SELF);
        });
    }

    @AfterEach
    void tearDown() {
        RequestContext.clear();
    }

    private void iHold(Grant... grants) {
        DataScopeGrants mine = new DataScopeGrants("me", List.of(grants));
        when(scopeResolver.currentGrants()).thenReturn(mine);
        when(scopeResolver.decisionFor(anyString())).thenAnswer(inv -> mine.decisionFor(inv.getArgument(0)));
    }

    private static Grant everywhere(String... permissions) {
        return new Grant(Set.of(permissions), true, Set.of(), false);
    }

    private static Grant inDept(String dept, String... permissions) {
        return new Grant(Set.of(permissions), false, Set.of(dept), false);
    }

    private RoleEntity role(int scope, String... permissions) {
        RoleEntity r = new RoleEntity();
        r.setId("r1");
        r.setDataScope(scope);
        when(roleMapper.selectById("r1")).thenReturn(r);
        when(permissionMapper.findPermissionCodesByRoleId("r1", "acme")).thenReturn(List.of(permissions));
        return r;
    }

    private void heldWith(Integer override, String dept) {
        RoleHolderScope h = new RoleHolderScope();
        h.setDataScope(override);
        h.setDeptId(dept);
        when(userRoleMapper.findHolderScopes("r1", "acme")).thenReturn(List.of(h));
    }

    private static UserEntity userIn(String dept) {
        UserEntity u = new UserEntity();
        u.setId("u1");
        u.setDeptId(dept);
        return u;
    }

    private static UserDto.RoleAssignment assignment(Integer scope, String... depts) {
        return new UserDto.RoleAssignment("r1", scope, List.of(depts));
    }

    private static void refused(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(BusinessException.class, e ->
                org.assertj.core.api.Assertions.assertThat(e.errorCode()).isEqualTo(ErrorCode.FORBIDDEN));
    }

    private static void allowed(ThrowingCallable call) {
        assertThatNoException().isThrownBy(call);
    }

    @Test
    void aRoleTheCallerHolds_cannotBeEditedByThem() {
        iHold(everywhere("role:*", "task:*"));
        when(userRoleMapper.existsActiveLink("me", "mine", "acme")).thenReturn(1);
        when(userRoleMapper.existsActiveLink("me", "someone-elses", "acme")).thenReturn(null);

        refused(() -> ceiling.assertNotOwnRole("mine"));
        allowed(() -> ceiling.assertNotOwnRole("someone-elses"));

        // Otherwise a role held by a tenant's only super admin could never be edited again.
        iHold(everywhere("tenant:*"));
        allowed(() -> ceiling.assertNotOwnRole("mine"));
    }

    @Test
    void onlyPermissionsTheCallerHoldsCanBeAdded() {
        iHold(everywhere("role:update", "task:*"));
        RoleEntity r = role(SELF);

        allowed(() -> ceiling.assertCanAddPermissions(r, List.of("task:delete", "role:update")));
        refused(() -> ceiling.assertCanAddPermissions(r, List.of("task:delete", "user:delete")));
        // Holding every user:* action one by one is not holding the wildcard.
        refused(() -> ceiling.assertCanAddPermissions(r, List.of("role:*")));
    }

    @Test
    void theTenantSuperAdminPasses_withoutPerHolderQueries() {
        iHold(everywhere("tenant:*"));

        allowed(() -> ceiling.assertCanAddPermissions(role(ALL), List.of("user:delete")));
        allowed(() -> ceiling.assertCanChangeScope(role(ALL, "task:read")));
        verify(userRoleMapper, never()).findHolderScopes(any(), any());
    }

    @Test
    void aPermissionCannotBeAddedToARoleThatReachesFurtherThanTheCaller() {
        iHold(inDept("A", "task:delete"));

        allowed(() -> ceiling.assertCanAddPermissions(role(SELF), List.of("task:delete")));
        refused(() -> ceiling.assertCanAddPermissions(role(ALL), List.of("task:delete")));
    }

    @Test
    void anIndividuallyWidenedHolderCountsToo() {
        iHold(inDept("A", "task:delete"));
        RoleEntity r = role(SELF);
        heldWith(ALL, "A");

        // The role looks harmless, but one user holds it with "all data".
        refused(() -> ceiling.assertCanAddPermissions(r, List.of("task:delete")));
        // Changing the DEFAULT does not touch that user, so it is not held against it.
        allowed(() -> ceiling.assertCanChangeScope(role(DEPT, "task:delete")));
    }

    @Test
    void wideningTheDefaultIsMeasuredAgainstWhereTheHoldersSit() {
        iHold(inDept("A", "task:read"));

        heldWith(null, "A");
        allowed(() -> ceiling.assertCanChangeScope(role(DEPT, "task:read")));
        heldWith(null, "B");
        refused(() -> ceiling.assertCanChangeScope(role(DEPT, "task:read")));
    }

    @Test
    void scopeIsComparedPerPermission() {
        // Reads everywhere, deletes only in A: "all data" is fine for reading, not for deleting.
        iHold(everywhere("task:read"), inDept("A", "task:delete"));

        allowed(() -> ceiling.assertCanChangeScope(role(ALL, "task:read")));
        refused(() -> ceiling.assertCanChangeScope(role(ALL, "task:read", "task:delete")));
    }

    @Test
    void departmentsBeyondTheCallersOwnCannotBeAdded() {
        iHold(inDept("A", "task:read"));
        RoleEntity r = role(CUSTOM, "task:read");

        allowed(() -> ceiling.assertCanAddDepts(r, List.of("A")));
        refused(() -> ceiling.assertCanAddDepts(r, List.of("A", "B")));
    }

    @Test
    void assigningIsMeasuredForThatUser() {
        iHold(inDept("A", "task:read"));

        role(DEPT, "task:read");
        allowed(() -> ceiling.assertCanAssign(userIn("A"), assignment(null)));
        refused(() -> ceiling.assertCanAssign(userIn("B"), assignment(null)));
        allowed(() -> ceiling.assertCanAssign(userIn("B"), assignment(SELF)));
        refused(() -> ceiling.assertCanAssign(userIn("A"), assignment(ALL)));
        refused(() -> ceiling.assertCanAssign(userIn("A"), assignment(CUSTOM, "B")));

        role(SELF, "task:read", "user:delete");
        refused(() -> ceiling.assertCanAssign(userIn("A"), assignment(null)));
    }

    @Test
    void aCallerWithNoGrantsCanHandOutNothing() {
        iHold();

        refused(() -> ceiling.assertCanAddPermissions(role(SELF), List.of("task:read")));
    }
}
