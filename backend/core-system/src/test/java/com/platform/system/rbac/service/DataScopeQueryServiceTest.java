package com.platform.system.rbac.service;

import com.platform.core.common.context.RequestContext;
import com.platform.core.infrastructure.security.rbac.DataScopeDecision;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pins data-scope expansion across all 5 modes, the per-permission multi-role
 * UNION rule, and per-assignment overrides.
 *
 * <p>Scope codes (must match seed migration V4):
 * <ul>
 *   <li>1 = ALL — short-circuits to unrestricted</li>
 *   <li>2 = DEPT_AND_SUB — current dept + descendants</li>
 *   <li>3 = DEPT — current dept only</li>
 *   <li>4 = SELF — only rows created by self ({@code selfOnly} flag)</li>
 *   <li>5 = CUSTOM — explicit dept set from {@code role_dept}, each expanded to its subtree</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class DataScopeQueryServiceTest {

    @Mock UserMapper userMapper;
    @Mock RoleMapper roleMapper;
    @Mock RoleDeptMapper roleDeptMapper;
    @Mock UserRoleMapper userRoleMapper;
    @Mock UserRoleDeptMapper userRoleDeptMapper;
    @Mock DeptMapper deptMapper;
    @Mock PermissionMapper permissionMapper;

    @InjectMocks DataScopeQueryService service;

    @BeforeEach
    void seedTenant() {
        RequestContext.set("acme", "tester", "tester", Locale.JAPAN, "trace-1");
    }

    /** Unless a test says otherwise, every role carries exactly {@code task:read}. */
    @BeforeEach
    void everyRoleGrantsTaskRead() {
        lenient().when(permissionMapper.findPermissionCodesByRoleId(anyString(), eq("acme")))
                .thenReturn(List.of("task:read"));
    }

    @AfterEach
    void clearTenant() {
        RequestContext.clear();
    }

    private RoleEntity role(String id, int scope) {
        RoleEntity r = new RoleEntity();
        r.setId(id);
        r.setName("role-" + id);
        r.setDataScope(scope);
        r.setMark(1);
        return r;
    }

    private UserEntity userInDept(String id, String deptId) {
        UserEntity u = new UserEntity();
        u.setId(id);
        u.setDeptId(deptId);
        u.setMark(1);
        return u;
    }

    private DeptEntity dept(String id, String path) {
        DeptEntity d = new DeptEntity();
        d.setId(id);
        d.setPath(path);
        d.setMark(1);
        return d;
    }

    @Test
    void nullOrBlankUserId_returnsEmptyDecision() {
        assertThat(service.loadGrants(null).userId()).isNull();
        assertThat(service.loadGrants("").userId()).isNull();
        assertThat(service.loadGrants("   ").overall().hasNoAccess()).isTrue();
    }

    @Test
    void tenantSuperRole_isUnrestrictedForEveryBusinessPermission() {
        when(roleMapper.findRolesByUserId("u1", "acme")).thenReturn(List.of(
                role("super", DataScopeQueryService.SCOPE_ALL)));
        when(permissionMapper.findPermissionCodesByRoleId("super", "acme")).thenReturn(List.of("tenant:*"));

        assertThat(service.loadGrants("u1").decisionFor("task:delete").unrestricted()).isTrue();
    }

    @Test
    void noRoles_returnsEmptyDecision() {
        when(roleMapper.findRolesByUserId("u1", "acme")).thenReturn(List.of());

        DataScopeDecision d = service.loadGrants("u1").decisionFor("task:read");

        assertThat(d.unrestricted()).isFalse();
        assertThat(d.hasNoAccess()).isTrue();
    }

    @Test
    void scopeAll_shortCircuits_evenWithOtherRoles() {
        // ALL is the "most permissive" mode — once seen, we return unrestricted without
        // walking other roles. This is the multi-role UNION rule in action.
        when(roleMapper.findRolesByUserId("u1", "acme")).thenReturn(List.of(
                role("r1", DataScopeQueryService.SCOPE_DEPT),
                role("r2", DataScopeQueryService.SCOPE_ALL)));
        lenient().when(userMapper.selectById("u1")).thenReturn(userInDept("u1", "d1"));

        DataScopeDecision d = service.loadGrants("u1").decisionFor("task:read");

        assertThat(d.unrestricted()).isTrue();
    }

    @Test
    void scopeDept_visibleSetIsJustOwnDept() {
        when(roleMapper.findRolesByUserId("u1", "acme")).thenReturn(List.of(
                role("r1", DataScopeQueryService.SCOPE_DEPT)));
        when(userMapper.selectById("u1")).thenReturn(userInDept("u1", "d1"));

        DataScopeDecision d = service.loadGrants("u1").decisionFor("task:read");

        assertThat(d.unrestricted()).isFalse();
        assertThat(d.visibleDeptIds()).containsExactly("d1");
        assertThat(d.selfOnly()).isFalse();
        // Critical: DEPT mode must NOT call findSubtreeIds — it's the *bounded* scope.
        // (DEPT_AND_SUB is the one that walks the subtree.)
        verify(deptMapper, never()).findSubtreeIds(anyString(), anyString());
    }

    @Test
    void scopeDeptAndSub_expandsToSubtree() {
        when(roleMapper.findRolesByUserId("u1", "acme")).thenReturn(List.of(
                role("r1", DataScopeQueryService.SCOPE_DEPT_AND_SUB)));
        when(userMapper.selectById("u1")).thenReturn(userInDept("u1", "d1"));
        when(deptMapper.selectById("d1")).thenReturn(dept("d1", "/d1"));
        when(deptMapper.findSubtreeIds("/d1", "acme")).thenReturn(List.of("d1", "d1-1", "d1-2"));

        DataScopeDecision d = service.loadGrants("u1").decisionFor("task:read");

        assertThat(d.visibleDeptIds()).containsExactlyInAnyOrder("d1", "d1-1", "d1-2");
        // Tenant must be threaded through — multi-tenant defense.
        verify(deptMapper).findSubtreeIds("/d1", "acme");
    }

    @Test
    void scopeSelf_setsFlagButNotDeptIds() {
        when(roleMapper.findRolesByUserId("u1", "acme")).thenReturn(List.of(
                role("r1", DataScopeQueryService.SCOPE_SELF)));
        when(userMapper.selectById("u1")).thenReturn(userInDept("u1", "d1"));

        DataScopeDecision d = service.loadGrants("u1").decisionFor("task:read");

        assertThat(d.selfOnly()).isTrue();
        assertThat(d.visibleDeptIds()).isEmpty();
        // SELF must NOT touch role_dept or dept subtree lookups.
        verify(roleDeptMapper, never()).findDeptIdsByRoleId(any(), any());
        verify(deptMapper, never()).findSubtreeIds(any(), any());
    }

    @Test
    void scopeCustom_expandsEachAssignedDeptToItsSubtree() {
        // Repo convention: CUSTOM-mode role_dept rows define dept "heads"; each head
        // automatically includes its descendants. This makes CUSTOM intuitive for
        // setting "branch X + everyone under it" rather than enumerating every leaf.
        when(roleMapper.findRolesByUserId("u1", "acme")).thenReturn(List.of(
                role("r1", DataScopeQueryService.SCOPE_CUSTOM)));
        when(userMapper.selectById("u1")).thenReturn(userInDept("u1", "d99"));
        when(roleDeptMapper.findDeptIdsByRoleId("r1", "acme")).thenReturn(List.of("dA", "dB"));
        when(deptMapper.selectById("dA")).thenReturn(dept("dA", "/dA"));
        when(deptMapper.selectById("dB")).thenReturn(dept("dB", "/d99/dB"));
        when(deptMapper.findSubtreeIds("/dA", "acme")).thenReturn(List.of("dA", "dA-1"));
        when(deptMapper.findSubtreeIds("/d99/dB", "acme")).thenReturn(List.of("dB", "dB-1", "dB-2"));

        DataScopeDecision d = service.loadGrants("u1").decisionFor("task:read");

        assertThat(d.visibleDeptIds()).containsExactlyInAnyOrder("dA", "dA-1", "dB", "dB-1", "dB-2");
    }

    @Test
    void customScope_skipsDeletedDept_failClosed() {
        // A role_dept binding whose dept row is GONE (mark=0 — e.g. manual SQL;
        // the delete flow normally cascades the binding) must contribute
        // NOTHING. The old behaviour added the raw id, keeping rows stamped
        // with a deleted dept visible — the opposite of the fail-closed rule
        // a disabled dept gets.
        when(roleMapper.findRolesByUserId("u1", "acme")).thenReturn(List.of(
                role("r1", DataScopeQueryService.SCOPE_CUSTOM)));
        when(userMapper.selectById("u1")).thenReturn(userInDept("u1", "d99"));
        when(roleDeptMapper.findDeptIdsByRoleId("r1", "acme")).thenReturn(List.of("gone"));
        when(deptMapper.selectById("gone")).thenReturn(null);   // deleted

        DataScopeDecision d = service.loadGrants("u1").decisionFor("task:read");

        assertThat(d.visibleDeptIds()).isEmpty();
        assertThat(d.hasNoAccess()).isTrue();
    }

    @Test
    void multiRoleUnion_combinesDeptAndSelf() {
        // A user with both a DEPT role and a SELF role sees the UNION: their dept's rows
        // OR rows they created. The OR is intentional — UNION across modes, not intersection.
        when(roleMapper.findRolesByUserId("u1", "acme")).thenReturn(List.of(
                role("r1", DataScopeQueryService.SCOPE_DEPT),
                role("r2", DataScopeQueryService.SCOPE_SELF)));
        when(userMapper.selectById("u1")).thenReturn(userInDept("u1", "d1"));

        DataScopeDecision d = service.loadGrants("u1").decisionFor("task:read");

        assertThat(d.visibleDeptIds()).containsExactly("d1");
        assertThat(d.selfOnly()).isTrue();
    }

    @Test
    void scopeDeptAndSub_userWithoutDept_returnsNoAccess() {
        // Defensive: a DEPT_AND_SUB user with no dept_id assigned shouldn't crash —
        // they just have no visibility (no dept means no subtree to walk).
        when(roleMapper.findRolesByUserId("u1", "acme")).thenReturn(List.of(
                role("r1", DataScopeQueryService.SCOPE_DEPT_AND_SUB)));
        when(userMapper.selectById("u1")).thenReturn(userInDept("u1", null));

        DataScopeDecision d = service.loadGrants("u1").decisionFor("task:read");

        assertThat(d.hasNoAccess()).isTrue();
    }

    @Test
    void unknownScopeCode_doesNotCrash_andContributesNothing() {
        // Forward-compat: if a future migration adds a new scope code that runs against
        // old code, the unknown code should be silently ignored rather than killing
        // the request with NPE / unmatched switch.
        when(roleMapper.findRolesByUserId("u1", "acme")).thenReturn(List.of(role("r1", 99)));
        lenient().when(userMapper.selectById("u1")).thenReturn(userInDept("u1", "d1"));

        DataScopeDecision d = service.loadGrants("u1").decisionFor("task:read");

        assertThat(d.hasNoAccess()).isTrue();
    }

    // ─── scope follows the permission, not the user ─────────────────────────

    @Test
    void readAllPlusDeleteOwn_doesNotBecomeDeleteAll() {
        // The defect of the old up-front merge: role A (read, ALL) + role B
        // (delete, SELF) came out as ALL for everything, so the user could delete
        // every row they could merely read.
        when(roleMapper.findRolesByUserId("u1", "acme")).thenReturn(List.of(
                role("reader", DataScopeQueryService.SCOPE_ALL),
                role("editor", DataScopeQueryService.SCOPE_SELF)));
        when(permissionMapper.findPermissionCodesByRoleId("reader", "acme")).thenReturn(List.of("task:read"));
        when(permissionMapper.findPermissionCodesByRoleId("editor", "acme")).thenReturn(List.of("task:delete"));

        var grants = service.loadGrants("u1");

        assertThat(grants.decisionFor("task:read").unrestricted()).isTrue();
        DataScopeDecision delete = grants.decisionFor("task:delete");
        assertThat(delete.unrestricted()).isFalse();
        assertThat(delete.selfOnly()).isTrue();
        assertThat(delete.visibleDeptIds()).isEmpty();
    }

    @Test
    void permissionNoRoleCarries_seesNothing() {
        when(roleMapper.findRolesByUserId("u1", "acme")).thenReturn(List.of(
                role("reader", DataScopeQueryService.SCOPE_ALL)));

        assertThat(service.loadGrants("u1").decisionFor("task:delete").hasNoAccess()).isTrue();
    }

    @Test
    void resourceWildcardRole_countsForEachOfItsActions() {
        when(roleMapper.findRolesByUserId("u1", "acme")).thenReturn(List.of(
                role("r1", DataScopeQueryService.SCOPE_SELF)));
        when(permissionMapper.findPermissionCodesByRoleId("r1", "acme")).thenReturn(List.of("task:*"));

        assertThat(service.loadGrants("u1").decisionFor("task:delete").selfOnly()).isTrue();
    }

    // ─── per-assignment override ────────────────────────────────────────────

    private UserRoleEntity link(String roleId, Integer scope) {
        UserRoleEntity l = new UserRoleEntity();
        l.setUserId("u1");
        l.setRoleId(roleId);
        l.setDataScope(scope);
        return l;
    }

    private UserRoleDeptEntity linkDept(String roleId, String deptId) {
        UserRoleDeptEntity d = new UserRoleDeptEntity();
        d.setUserId("u1");
        d.setRoleId(roleId);
        d.setDeptId(deptId);
        return d;
    }

    @Test
    void assignmentWithoutScope_inheritsTheRoleDefault() {
        when(roleMapper.findRolesByUserId("u1", "acme")).thenReturn(List.of(
                role("r1", DataScopeQueryService.SCOPE_SELF)));
        when(userRoleMapper.findActiveByUserId("u1", "acme")).thenReturn(List.of(link("r1", null)));

        assertThat(service.loadGrants("u1").decisionFor("task:read").selfOnly()).isTrue();
        verify(userRoleDeptMapper, never()).findActiveByUserId(any(), any());
    }

    @Test
    void customAssignment_usesItsOwnDepts_notTheRoleDefault() {
        // One "store manager" role (default: own dept); this user manages A and B.
        when(roleMapper.findRolesByUserId("u1", "acme")).thenReturn(List.of(
                role("manager", DataScopeQueryService.SCOPE_DEPT)));
        when(userRoleMapper.findActiveByUserId("u1", "acme"))
                .thenReturn(List.of(link("manager", DataScopeQueryService.SCOPE_CUSTOM)));
        when(userRoleDeptMapper.findActiveByUserId("u1", "acme"))
                .thenReturn(List.of(linkDept("manager", "storeA"), linkDept("manager", "storeB")));
        when(userMapper.selectById("u1")).thenReturn(userInDept("u1", "hq"));
        when(deptMapper.selectById("storeA")).thenReturn(dept("storeA", "/hq/storeA"));
        when(deptMapper.selectById("storeB")).thenReturn(dept("storeB", "/hq/storeB"));
        when(deptMapper.findSubtreeIds("/hq/storeA", "acme")).thenReturn(List.of("storeA", "storeA-1"));
        when(deptMapper.findSubtreeIds("/hq/storeB", "acme")).thenReturn(List.of("storeB"));

        DataScopeDecision d = service.loadGrants("u1").decisionFor("task:read");

        assertThat(d.visibleDeptIds()).containsExactlyInAnyOrder("storeA", "storeA-1", "storeB");
        verify(roleDeptMapper, never()).findDeptIdsByRoleId(any(), any());
    }

    @Test
    void customAssignment_canNarrowARoleWhoseDefaultIsAll() {
        when(roleMapper.findRolesByUserId("u1", "acme")).thenReturn(List.of(
                role("r1", DataScopeQueryService.SCOPE_ALL)));
        when(userRoleMapper.findActiveByUserId("u1", "acme"))
                .thenReturn(List.of(link("r1", DataScopeQueryService.SCOPE_SELF)));

        DataScopeDecision d = service.loadGrants("u1").decisionFor("task:read");

        assertThat(d.unrestricted()).isFalse();
        assertThat(d.selfOnly()).isTrue();
    }

    @Test
    void customAssignmentWithNoLiveDeptLeft_seesNothing_ratherThanFallingBackToTheRole() {
        // Its departments were force-deleted. Falling back to the role default
        // could widen access (ALL) — fail closed instead.
        when(roleMapper.findRolesByUserId("u1", "acme")).thenReturn(List.of(
                role("r1", DataScopeQueryService.SCOPE_ALL)));
        when(userRoleMapper.findActiveByUserId("u1", "acme"))
                .thenReturn(List.of(link("r1", DataScopeQueryService.SCOPE_CUSTOM)));
        when(userRoleDeptMapper.findActiveByUserId("u1", "acme")).thenReturn(List.of());

        assertThat(service.loadGrants("u1").decisionFor("task:read").hasNoAccess()).isTrue();
    }

    @Test
    void managerInOneStore_staffInAnother_keepsTheTwoApart() {
        when(roleMapper.findRolesByUserId("u1", "acme")).thenReturn(List.of(
                role("manager", DataScopeQueryService.SCOPE_DEPT),
                role("staff", DataScopeQueryService.SCOPE_DEPT)));
        when(permissionMapper.findPermissionCodesByRoleId("manager", "acme"))
                .thenReturn(List.of("task:read", "task:delete"));
        when(permissionMapper.findPermissionCodesByRoleId("staff", "acme")).thenReturn(List.of("task:read"));
        when(userRoleMapper.findActiveByUserId("u1", "acme")).thenReturn(List.of(
                link("manager", DataScopeQueryService.SCOPE_CUSTOM),
                link("staff", DataScopeQueryService.SCOPE_CUSTOM)));
        when(userRoleDeptMapper.findActiveByUserId("u1", "acme"))
                .thenReturn(List.of(linkDept("manager", "storeA"), linkDept("staff", "storeB")));
        when(deptMapper.selectById("storeA")).thenReturn(dept("storeA", "/storeA"));
        when(deptMapper.selectById("storeB")).thenReturn(dept("storeB", "/storeB"));
        when(deptMapper.findSubtreeIds("/storeA", "acme")).thenReturn(List.of("storeA"));
        when(deptMapper.findSubtreeIds("/storeB", "acme")).thenReturn(List.of("storeB"));

        var grants = service.loadGrants("u1");

        assertThat(grants.decisionFor("task:read").visibleDeptIds()).containsExactlyInAnyOrder("storeA", "storeB");
        assertThat(grants.decisionFor("task:delete").visibleDeptIds()).containsExactly("storeA");
    }
}
