package com.platform.system.rbac.service;

import com.platform.core.common.context.RequestContext;
import com.platform.core.common.error.BusinessException;
import com.platform.core.common.error.ErrorCode;
import com.platform.system.rbac.dto.RoleDto;
import com.platform.system.rbac.entity.PermissionEntity;
import com.platform.system.rbac.entity.RoleDeptEntity;
import com.platform.system.rbac.entity.RoleEntity;
import com.platform.system.rbac.entity.RolePermissionEntity;
import com.platform.system.rbac.mapper.DeptMapper;
import com.platform.system.rbac.mapper.MenuMapper;
import com.platform.system.rbac.mapper.PermissionMapper;
import com.platform.system.rbac.mapper.RoleDeptMapper;
import com.platform.system.rbac.mapper.RoleMapper;
import com.platform.system.rbac.mapper.RoleMenuMapper;
import com.platform.system.rbac.mapper.RolePermissionMapper;
import com.platform.system.rbac.mapper.UserRoleDeptMapper;
import com.platform.system.rbac.mapper.UserRoleMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Which role edits {@link RoleAdminService} puts to the {@link GrantCeiling}, and that a refusal writes nothing. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RoleAdminServiceCeilingTest {

    private static final BusinessException REFUSED =
            new BusinessException(ErrorCode.FORBIDDEN, "error.grant.beyondOwn");

    @Mock RoleMapper roleMapper;
    @Mock RolePermissionMapper rolePermissionMapper;
    @Mock RoleMenuMapper roleMenuMapper;
    @Mock RoleDeptMapper roleDeptMapper;
    @Mock UserRoleMapper userRoleMapper;
    @Mock UserRoleDeptMapper userRoleDeptMapper;
    @Mock PermissionMapper permissionMapper;
    @Mock MenuMapper menuMapper;
    @Mock DeptMapper deptMapper;
    @Mock PermissionCacheService cacheService;
    @Mock GrantCeiling ceiling;

    @InjectMocks RoleAdminService service;

    private final RoleEntity role = new RoleEntity();

    @BeforeEach
    void setUp() {
        RequestContext.set("acme", "me", "me", Locale.JAPAN, "t");
        role.setId("r1");
        role.setName("Role");
        role.setIsBuiltIn(0);
        role.setStatus(1);
        role.setDataScope(4);
        role.setMark(1);
        when(roleMapper.selectById("r1")).thenReturn(role);
        when(roleMapper.updateById(any(RoleEntity.class))).thenReturn(1);
    }

    @AfterEach
    void tearDown() {
        RequestContext.clear();
    }

    private static RoleDto.UpdateRequest update(Integer scope, Integer status) {
        return new RoleDto.UpdateRequest(null, null, scope, null, status, null);
    }

    @Test
    void everyKindOfEditIsRefusedOnTheCallersOwnRole() {
        doThrow(new BusinessException(ErrorCode.FORBIDDEN, "error.role.ownRoleForbidden"))
                .when(ceiling).assertNotOwnRole("r1");

        List.<org.assertj.core.api.ThrowableAssert.ThrowingCallable>of(
                () -> service.update("r1", update(1, null)),
                () -> service.delete("r1", true),
                () -> service.bindPermissions("r1", List.of("p1")),
                () -> service.bindMenus("r1", List.of("m1")),
                () -> service.bindDepts("r1", List.of("d1"))
        ).forEach(call -> assertThatThrownBy(call).hasMessage("error.role.ownRoleForbidden"));

        verify(roleMapper, never()).updateById(any(RoleEntity.class));
        verify(roleMapper, never()).update(any(), any());
        verify(rolePermissionMapper, never()).update(any(), any());
    }

    @Test
    void bindingPermissions_checksOnlyTheAddedOnes() {
        when(permissionMapper.selectCount(any())).thenReturn(2L, 0L);
        when(rolePermissionMapper.findActivePermissionIdsByRoleId("r1", "acme")).thenReturn(List.of("p-old"));
        PermissionEntity added = new PermissionEntity();
        added.setCode("task:delete");
        when(permissionMapper.selectList(any())).thenReturn(List.of(added));
        doThrow(REFUSED).when(ceiling).assertCanAddPermissions(role, List.of("task:delete"));

        assertThatThrownBy(() -> service.bindPermissions("r1", List.of("p-old", "p-new"))).isSameAs(REFUSED);

        verify(rolePermissionMapper, never()).update(any(), any());
        verify(rolePermissionMapper, never()).insert(any(RolePermissionEntity.class));
    }

    @Test
    void takingPermissionsAwayNeedsNoCeiling() {
        when(permissionMapper.selectCount(any())).thenReturn(1L, 0L);
        when(rolePermissionMapper.findActivePermissionIdsByRoleId("r1", "acme")).thenReturn(List.of("p1", "p2"));

        service.bindPermissions("r1", List.of("p1"));

        verify(ceiling, never()).assertCanAddPermissions(any(), any());
        verify(rolePermissionMapper).insert(any(RolePermissionEntity.class));
    }

    @Test
    void wideningTheScopeAndEnablingAreChecked_theRestIsNot() {
        service.update("r1", update(4, 1));      // nothing changes
        service.update("r1", update(null, 0));   // switched off
        verify(ceiling, never()).assertCanChangeScope(any());
        verify(ceiling, never()).assertCanEnable(any());

        service.update("r1", update(null, 1));   // back on: holders regain everything
        verify(ceiling).assertCanEnable(role);
        service.update("r1", update(1, null));
        verify(ceiling).assertCanChangeScope(role);
    }

    @Test
    void narrowingToOwnRowsIsAlwaysAllowed() {
        role.setDataScope(1);

        service.update("r1", update(4, null));

        verify(ceiling, never()).assertCanChangeScope(any());
    }

    @Test
    void departmentsAreCheckedOnlyWhileTheScopeUsesThem() {
        when(deptMapper.selectCount(any())).thenReturn(1L);

        service.bindDepts("r1", List.of("d1"));
        verify(ceiling, never()).assertCanAddDepts(any(), any());

        role.setDataScope(5);
        doThrow(REFUSED).when(ceiling).assertCanAddDepts(role, Set.of("d1"));
        assertThatThrownBy(() -> service.bindDepts("r1", List.of("d1"))).isSameAs(REFUSED);
        verify(roleDeptMapper).insert(any(RoleDeptEntity.class));   // the first call only
    }

    // ─── the version the form was loaded with ───────────────────────────

    private static final OffsetDateTime STORED = OffsetDateTime.parse("2026-01-01T00:00:00.123456Z");

    private static RoleDto.UpdateRequest describe(OffsetDateTime loaded) {
        return new RoleDto.UpdateRequest(null, "new text", null, null, null, loaded);
    }

    @Test
    void anOutdatedForm_isRefused_andNothingWritten() {
        role.setUpdateTime(STORED);

        assertThatThrownBy(() -> service.update("r1", describe(STORED.minusSeconds(1))))
                .hasMessage("error.common.concurrentEdit");

        verify(roleMapper, never()).updateById(any(RoleEntity.class));
        verify(cacheService, never()).evictRole(any());
    }

    @Test
    void theLoadedVersion_orNone_isSaved() {
        role.setUpdateTime(STORED);
        assertThat(service.get("r1").updateTime()).isEqualTo(STORED);

        service.update("r1", describe(STORED));
        service.update("r1", describe(null));

        verify(roleMapper, times(2)).updateById(role);
    }

    /** The drawer stays open when a binding after the PUT fails; its retry must not look outdated. */
    @Test
    void theAnswerIsTheVersionOfTheNextSave() {
        role.setUpdateTime(STORED);
        when(roleMapper.updateById(role)).thenAnswer(inv -> {
            role.setUpdateTime(STORED.plusSeconds(5));   // what MyBatis-Plus leaves on the entity: UpdateByIdTest
            return 1;
        });

        OffsetDateTime next = service.update("r1", describe(STORED));

        assertThat(next).isEqualTo(STORED.plusSeconds(5));
        service.update("r1", describe(next));
    }
}
