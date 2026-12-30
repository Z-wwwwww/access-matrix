package com.platform.system.rbac.service;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.platform.core.common.context.RequestContext;
import com.platform.core.common.error.BusinessException;
import com.platform.core.common.error.ErrorCode;
import com.platform.core.common.security.BuiltInRoles;
import com.platform.core.infrastructure.config.properties.AppMailProperties;
import com.platform.core.infrastructure.mail.MailService;
import com.platform.core.infrastructure.numbering.NumberingService;
import com.platform.system.auth.service.SessionTerminationService;
import com.platform.core.infrastructure.security.PasswordPolicyService;
import com.platform.core.infrastructure.security.keycloak.KeycloakUserService;
import com.platform.system.auth.entity.UserEntity;
import com.platform.system.auth.mapper.UserMapper;
import com.platform.system.auth.service.InviteTokenService;
import com.platform.system.auth.service.PasswordResetTokenService;
import com.platform.system.rbac.dto.UserDto;
import com.platform.system.rbac.entity.UserRoleDeptEntity;
import com.platform.system.rbac.entity.UserRoleEntity;
import com.platform.system.rbac.mapper.DeptMapper;
import com.platform.system.rbac.mapper.UserRoleDeptMapper;
import com.platform.system.rbac.mapper.UserRoleMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pins three non-obvious UserAdminService invariants the repo has tripped on
 * before:
 *
 *   1. {@code userNo} numbering is keyed by the *current* tenant — multi-tenant
 *      installs need per-tenant counters (USER + tenantId), not a global one.
 *   2. Protected admins (built-in admin / tenant SUPER_ADMIN, resolved via
 *      the seeded {@link BuiltInRoles#SUPER_ADMIN_ID} — not a code/name
 *      lookup) are fully read-only in the console: update / role-assign /
 *      dept / status / delete / reset / kick are all refused, whoever calls.
 *   3. Soft deletes go through {@code UpdateWrapper.set("mark", 0)} — the
 *      historical {@code setMark(0)+updateById} no-op'd because {@code @TableLogic}
 *      strips the field from BaseMapper's SET clause.
 */
@ExtendWith(MockitoExtension.class)
class UserAdminServiceTest {

    @Mock UserMapper userMapper;
    @Mock UserRoleMapper userRoleMapper;
    @Mock UserRoleDeptMapper userRoleDeptMapper;
    @Mock DeptMapper deptMapper;
    @Mock com.platform.system.rbac.service.BuiltInRoleLookup roleLookup;
    @Mock PasswordEncoder encoder;
    @Mock PasswordPolicyService passwordPolicy;
    @Mock PermissionCacheService cacheService;
    @Mock GrantCeiling ceiling;
    @Mock SessionTerminationService sessionTermination;
    @Mock NumberingService numberingService;
    @Mock PasswordResetTokenService resetTokens;
    // ObjectProvider mocks for the three OIDC-conditional beans + the mail
    // properties record. Default behaviour: getIfAvailable() returns null,
    // meaning the legacy / non-OIDC code path runs (no Keycloak side-effects,
    // no email send) — keeps these unit tests focused on the DB plumbing.
    @Mock ObjectProvider<KeycloakUserService> keycloakProvider;
    @Mock ObjectProvider<InviteTokenService> inviteProvider;
    @Mock ObjectProvider<MailService> mailProvider;
    AppMailProperties mailProps = new AppMailProperties(false, null, null, null);

    UserAdminService service;

    @BeforeEach
    void seedTenant() {
        // Manual construction instead of @InjectMocks: the three ObjectProvider
        // mocks share the same erased type, so Mockito's constructor injection
        // can shuffle them between slots (the keycloak slot silently getting the
        // invite provider, etc.). Explicit args pin each provider to its slot.
        service = new UserAdminService(userMapper, userRoleMapper, userRoleDeptMapper, deptMapper, roleLookup, encoder,
                passwordPolicy, cacheService, ceiling, sessionTermination, numberingService, resetTokens,
                keycloakProvider, inviteProvider, mailProvider, mailProps);
        RequestContext.set("acme", "tester", "tester", Locale.JAPAN, "trace-1");
        // Tests run as tenant=acme; pre-refactor stubs used the constant
        // SUPER_ADMIN_ID directly. After the lookup refactor, the service
        // resolves the tenant's super-admin role id via BuiltInRoleLookup —
        // mirror that resolution here so the existsActiveLink / count
        // queries keyed on SUPER_ADMIN_ID still match.
        org.mockito.Mockito.lenient()
                .when(roleLookup.superAdminRoleId("acme"))
                .thenReturn(BuiltInRoles.SUPER_ADMIN_ID);
        // Happy-path default for assignRoles' existence guard: every supplied
        // role id is a live role of this tenant. Tests that care about the guard
        // override this (see assignRoles_refusesUnknownRoleId).
        org.mockito.Mockito.lenient()
                .when(userRoleMapper.countLiveRoles(any(), anyString()))
                .thenAnswer(inv -> (long) ((java.util.Collection<?>) inv.getArgument(0)).size());
        // updateById now goes through ConcurrentEdit.requireApplied(...): 0 affected rows
        // means a concurrent editor advanced the @Version column. Mockito defaults an int
        // return to 0, so every mocked update would look like a lost update.
        org.mockito.Mockito.lenient()
                .when(userMapper.updateById(org.mockito.ArgumentMatchers.any(UserEntity.class)))
                .thenReturn(1);
    }

    @AfterEach
    void clearTenant() {
        RequestContext.clear();
    }

    private UserEntity user(String id, String username) {
        UserEntity u = new UserEntity();
        u.setId(id);
        u.setUsername(username);
        u.setMark(1);
        u.setStatus(1);
        return u;
    }

    private UserEntity builtInAdmin() {
        UserEntity u = user("u1", "demo-admin");
        u.setTenantId("demo");
        return u;
    }

    /** Assignments that inherit the role's default scope. */
    private static List<UserDto.RoleAssignment> roles(String... roleIds) {
        return java.util.Arrays.stream(roleIds)
                .map(id -> new UserDto.RoleAssignment(id, null, null))
                .toList();
    }

    @Test
    void create_passesCurrentTenantToNumberingService() {
        // The seeded numbering counter is keyed (kbn, tenantId) — passing a wrong
        // tenant would silently collide with another tenant's user-no sequence.
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(encoder.encode(anyString())).thenReturn("HASHED");
        when(numberingService.next("USER", "acme")).thenReturn("U00000001");

        UserDto.CreateRequest req = new UserDto.CreateRequest(
                "alice", "Password!23", "alice@example.com", "Alice", null, 1,
                UserDto.ProvisionMode.DIRECT);
        String id = service.create(req);

        assertThat(id).isNotBlank();
        verify(numberingService).next("USER", "acme");
        verify(userMapper).insert(any(UserEntity.class));
    }

    @Test
    void create_fallsBackToDefaultTenantWhenContextEmpty() {
        // RequestContext.tenantId() can be null in local / batch / test paths —
        // the service must fall back to "demo" rather than NPE.
        RequestContext.clear();
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(encoder.encode(anyString())).thenReturn("HASHED");
        when(numberingService.next("USER", "demo")).thenReturn("U00000099");

        UserDto.CreateRequest req = new UserDto.CreateRequest(
                "bob", "Password!23", "bob@example.com", "Bob", null, 1,
                UserDto.ProvisionMode.DIRECT);
        service.create(req);

        verify(numberingService).next("USER", "demo");
    }

    @Test
    void list_withRoleFilter_addsParameterizedExistsClause() {
        // The role filter must be a BOUND subquery (no string concat — roleId
        // is client input) against active user_role links, with the outer id
        // table-qualified so the link table's own `id` doesn't shadow it.
        Page<UserEntity> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(userMapper.selectPage(any(), any())).thenReturn(page);
        when(userRoleMapper.findUserIdsByRoleId(BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(List.of());

        service.list(1, 20, null, null, "role-1");

        ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<UserEntity>> cap =
                ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.query.QueryWrapper.class);
        verify(userMapper).selectPage(any(), cap.capture());
        assertThat(cap.getValue().getSqlSegment()).contains("EXISTS");
        assertThat(cap.getValue().getSqlSegment()).contains("ur.user_id = core_auth_user.id");
        assertThat(cap.getValue().getParamNameValuePairs().values()).contains("role-1", "acme");
    }

    @Test
    void delete_softDeletesViaUpdateWrapper_andKicksOut() {
        when(userMapper.selectById("u1")).thenReturn(user("u1", "alice"));
        // not super admin
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);

        service.delete("u1");

        // Both user + user_role soft-deletes go through UpdateWrapper, not setMark+updateById.
        ArgumentCaptor<UpdateWrapper<UserEntity>> userCap = ArgumentCaptor.forClass(UpdateWrapper.class);
        verify(userMapper).update(eq(null), userCap.capture());
        assertThat(userCap.getValue().getSqlSet()).contains("mark=");
        assertThat(userCap.getValue().getParamNameValuePairs().values()).contains(0);
        // Linchpin invariant: the soft-delete must NOT touch keycloak_id. The
        // retained (mark=0, keycloak_id) "tombstone" is what OIDC JIT reads to
        // refuse re-provisioning a deleted user (countDeletedByKeycloakIdAndTenant).
        // Null it / purge the row and a stale token would re-land as a ghost.
        assertThat(userCap.getValue().getSqlSet()).doesNotContain("keycloak_id");

        verify(userRoleMapper).update(eq(null), any(UpdateWrapper.class));
        verify(cacheService).evictUser("u1");
        // Tokens must die immediately on user delete — otherwise the deleted
        // user can keep hitting endpoints until their token naturally expires.
        verify(sessionTermination).terminateUser("u1");
    }

    @Test
    void delete_closesTheUsersOpenInviteAndResetLinks() {
        InviteTokenService invites = org.mockito.Mockito.mock(InviteTokenService.class);
        when(inviteProvider.getIfAvailable()).thenReturn(invites);
        when(userMapper.selectById("u1")).thenReturn(user("u1", "alice"));
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);

        service.delete("u1");

        verify(invites).closeOpen("acme", "u1");
        verify(resetTokens).closeOpen("acme", "u1");
    }

    @Test
    void delete_refusesBuiltInAdmin() {
        when(userMapper.selectById("u1")).thenReturn(builtInAdmin());

        assertThatThrownBy(() -> service.delete("u1"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("error.user.adminProtected");

        verify(userMapper, never()).update(any(), any());
        verify(sessionTermination, never()).terminateUser(any());
    }

    // ─── protected admins are fully read-only in this console ──────────
    // The built-in admin and the tenant's singular SUPER_ADMIN cannot be
    // edited by ANY other user, whatever user-management permission they
    // hold — including contact fields. The admin edits their own info via
    // the Profile page (updateOwnProfile).

    @Test
    void update_refusesBuiltInAdmin() {
        when(userMapper.selectById("u1")).thenReturn(builtInAdmin());

        assertThatThrownBy(() -> service.update("u1", new UserDto.UpdateRequest(
                "admin-new@platform.local", "Local Admin", null, null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("error.user.adminProtected");

        verify(userMapper, never()).updateById(any(UserEntity.class));
    }

    @Test
    void update_refusesTenantSuperAdmin() {
        // The regression this pins: a user holding user:update could edit the
        // tenant admin's email / display name. Now the SUPER_ADMIN holder is
        // wholly off-limits, even for contact fields.
        when(userMapper.selectById("u1")).thenReturn(user("u1", "owner"));
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(1);

        assertThatThrownBy(() -> service.update("u1", new UserDto.UpdateRequest(
                "owner-new@example.com", null, null, null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("error.user.adminProtected");

        verify(userMapper, never()).updateById(any(UserEntity.class));
    }

    @Test
    void changeDept_refusesTenantSuperAdmin() {
        when(userMapper.selectById("u1")).thenReturn(user("u1", "owner"));
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(1);

        assertThatThrownBy(() -> service.changeDept("u1", "DEPT-OTHER"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("error.user.adminProtected");

        verify(userMapper, never()).updateById(any(UserEntity.class));
    }

    @Test
    void changeStatus_refusesTenantSuperAdmin_bothDirections() {
        when(userMapper.selectById("u1")).thenReturn(user("u1", "owner"));
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(1);

        assertThatThrownBy(() -> service.changeStatus("u1", 0))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("error.user.adminProtected");
        assertThatThrownBy(() -> service.changeStatus("u1", 1))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("error.user.adminProtected");

        verify(sessionTermination, never()).applyEnabled(any(), org.mockito.ArgumentMatchers.anyBoolean());
    }

    // ─── KC profile sync on email / displayName edits ──────────────────
    // Both the admin console edit and the self-service Profile page must
    // mirror contact changes into Keycloak — otherwise KC keeps the old
    // email and its "forgot password" flow mails the stale address.

    @Test
    void create_deletesTheKeycloakUserWhenTheDbInsertFails() {
        // COMPENSATION. KC is provisioned first so its uuid can be stored on the
        // row; if the insert then fails this @Transactional method rolls back and
        // the KC user would survive as an orphan with no business row. The operator
        // could then never retry from the UI: the DB pre-checks pass (no row), but
        // KC answers 409 → "Keycloak user already exists". Both sibling flows
        // (TenantAdminService / PlatformUserAdminService) already compensate.
        KeycloakUserService kc = org.mockito.Mockito.mock(KeycloakUserService.class);
        when(keycloakProvider.getIfAvailable()).thenReturn(kc);
        when(kc.createUser(anyString(), anyString(), any(), any(), any())).thenReturn("kc-new");
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(numberingService.next(eq("USER"), anyString())).thenReturn("U00000009");
        org.mockito.Mockito.doThrow(new IllegalStateException("unique violation"))
                .when(userMapper).insert(any(UserEntity.class));

        UserDto.CreateRequest req = new UserDto.CreateRequest(
                "carol", null, "carol@example.com", "Carol", null, 1,
                UserDto.ProvisionMode.INVITE);

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(IllegalStateException.class);

        verify(kc).deleteUser("acme", "kc-new");
    }

    @Test
    void create_doesNotCallKeycloakDeleteOnTheHappyPath() {
        KeycloakUserService kc = org.mockito.Mockito.mock(KeycloakUserService.class);
        when(keycloakProvider.getIfAvailable()).thenReturn(kc);
        when(kc.createUser(anyString(), anyString(), any(), any(), any())).thenReturn("kc-new");
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(numberingService.next(eq("USER"), anyString())).thenReturn("U00000009");

        service.create(new UserDto.CreateRequest(
                "carol", null, "carol@example.com", "Carol", null, 1,
                UserDto.ProvisionMode.INVITE));

        verify(userMapper).insert(any(UserEntity.class));
        verify(kc, never()).deleteUser(anyString(), anyString());
    }

    @Test
    void update_syncsEmailAndDisplayNameToKeycloak() {
        UserEntity u = user("u1", "alice");
        u.setKeycloakId("kc-1");
        when(userMapper.selectById("u1")).thenReturn(u);
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);
        KeycloakUserService kc = org.mockito.Mockito.mock(KeycloakUserService.class);
        when(keycloakProvider.getIfAvailable()).thenReturn(kc);

        service.update("u1", new UserDto.UpdateRequest(
                "alice-new@example.com", "Alice New", null, null, null));

        verify(kc).updateProfile("acme", "kc-1", "alice-new@example.com", "Alice New");
        verify(userMapper).updateById(u);
    }

    @Test
    void update_keycloakFailurePropagates_soTheRowRollsBack() throws Exception {
        // Swallowed, or outside a transaction, the row would stay written: DB and
        // KC diverge and the operator gets no signal.
        UserEntity u = user("u1", "alice");
        u.setKeycloakId("kc-1");
        when(userMapper.selectById("u1")).thenReturn(u);
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);
        KeycloakUserService kc = org.mockito.Mockito.mock(KeycloakUserService.class);
        when(keycloakProvider.getIfAvailable()).thenReturn(kc);
        org.mockito.Mockito.doThrow(new KeycloakUserService.KeycloakOperationException("boom"))
                .when(kc).updateProfile(anyString(), anyString(), any(), any());

        assertThatThrownBy(() -> service.update("u1", new UserDto.UpdateRequest(
                "alice-new@example.com", null, null, null, null)))
                .isInstanceOf(KeycloakUserService.KeycloakOperationException.class);

        assertThat(UserAdminService.class.getMethod("update", String.class, UserDto.UpdateRequest.class)
                .isAnnotationPresent(Transactional.class)).isTrue();
    }

    @Test
    void update_refusesDuplicateEmail() {
        // Email doubles as a login identifier (findByIdentifier … LIMIT 1) —
        // the edit paths need the same precise pre-check as create, or in
        // legacy mode a duplicate lands in the DB and email login turns
        // ambiguous. Checked BEFORE the KC mirror so KC is never touched.
        UserEntity u = user("u1", "alice");
        u.setKeycloakId("kc-1");
        when(userMapper.selectById("u1")).thenReturn(u);
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);
        when(userMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> service.update("u1", new UserDto.UpdateRequest(
                "taken@example.com", null, null, null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("error.user.emailExists");

        verify(userMapper, never()).updateById(any(UserEntity.class));
        verify(keycloakProvider, never()).getIfAvailable();
    }

    @Test
    void updateOwnProfile_refusesDuplicateEmail() {
        UserEntity me = user("tester", "tester");
        when(userMapper.selectById("tester")).thenReturn(me);
        when(userMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> service.updateOwnProfile(
                new UserDto.ProfileUpdateRequest("taken@example.com", null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("error.user.emailExists");

        verify(userMapper, never()).updateById(any(UserEntity.class));
    }

    @Test
    void updateOwnProfile_syncsToKeycloak() {
        // RequestContext userId is "tester" (seeded above) — the Profile page
        // edits the caller's OWN row.
        UserEntity me = user("tester", "tester");
        me.setKeycloakId("kc-me");
        when(userMapper.selectById("tester")).thenReturn(me);
        KeycloakUserService kc = org.mockito.Mockito.mock(KeycloakUserService.class);
        when(keycloakProvider.getIfAvailable()).thenReturn(kc);

        service.updateOwnProfile(new UserDto.ProfileUpdateRequest("me-new@example.com", "Me New"));

        verify(kc).updateProfile("acme", "kc-me", "me-new@example.com", "Me New");
        verify(userMapper).updateById(me);
    }

    @Test
    void delete_refusesTenantSuperAdmin() {
        // Subsumes the old "last active SUPER_ADMIN" guard: the holder is a
        // protected admin and can never be deleted, so the tenant always
        // keeps its one super admin.
        when(userMapper.selectById("u1")).thenReturn(user("u1", "alice"));
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(1);

        assertThatThrownBy(() -> service.delete("u1"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("error.user.adminProtected");

        // No soft-delete or token kick when we bail out early.
        verify(userMapper, never()).update(any(), any());
        verify(sessionTermination, never()).terminateUser(any());
    }

    @Test
    void changeStatus_disable_appliesDisabledState() {
        when(userMapper.selectById("u1")).thenReturn(user("u1", "alice"));
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);

        service.changeStatus("u1", 0);

        // All session/KC side-effects of "disabled" are owned by SessionTerminationService
        // (kick + KC user disable + end session — tested in SessionTerminationServiceTest).
        verify(sessionTermination).applyEnabled("u1", false);
        verify(cacheService).evictUser("u1");
    }

    @Test
    void changeStatus_enable_appliesEnabledState() {
        when(userMapper.selectById("u1")).thenReturn(user("u1", "alice"));
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);

        service.changeStatus("u1", 1);

        verify(sessionTermination).applyEnabled("u1", true);
    }

    // ─── the edit form also carries the status ──────────────────────────

    @Test
    void update_disabling_hasTheSameEffectsAsTheToggle() {
        editable("u1");

        service.update("u1", new UserDto.UpdateRequest(null, null, null, 0, null));

        verify(sessionTermination).applyEnabled("u1", false);
        verify(cacheService).evictUser("u1");
    }

    @Test
    void update_enabling_reEnablesTheKeycloakUser() {
        editable("u1").setStatus(0);

        service.update("u1", new UserDto.UpdateRequest(null, null, null, 1, null));

        verify(sessionTermination).applyEnabled("u1", true);
    }

    @Test
    void update_withAnUnchangedStatus_leavesSessionsAlone() {
        editable("u1");

        // The form always sends the status, whatever was edited.
        service.update("u1", new UserDto.UpdateRequest(null, "Alice New", null, 1, null));

        org.mockito.Mockito.verifyNoInteractions(sessionTermination);
    }

    @Test
    void update_thatLostARace_touchesNeitherSessionNorKeycloak() {
        editable("u1");
        when(userMapper.updateById(any(UserEntity.class))).thenReturn(0);

        assertThatThrownBy(() -> service.update("u1", new UserDto.UpdateRequest(null, "Alice New", null, 0, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("error.common.concurrentEdit");

        org.mockito.Mockito.verifyNoInteractions(sessionTermination, keycloakProvider);
    }

    // ─── blank e-mail / department = no value = NULL ────────────────────

    private UserEntity editable(String id) {
        UserEntity u = user(id, "alice");
        u.setEmail("alice@example.com");
        u.setDeptId("d1");
        u.setKeycloakId("kc-1");
        when(userMapper.selectById(id)).thenReturn(u);
        // Mockito answers 0 for an unstubbed Integer, which reads as "is super admin".
        org.mockito.Mockito.lenient()
                .when(userRoleMapper.existsActiveLink(id, BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);
        return u;
    }

    private UserEntity created(UserDto.CreateRequest req) {
        when(userMapper.selectCount(any())).thenReturn(0L);
        service.create(req);
        ArgumentCaptor<UserEntity> row = ArgumentCaptor.forClass(UserEntity.class);
        verify(userMapper).insert(row.capture());
        return row.getValue();
    }

    @Test
    void create_storesABlankEmailAndDeptAsNull() {
        UserEntity row = created(new UserDto.CreateRequest(
                "bob", "Secret#123", "", "Bob", "", 1, UserDto.ProvisionMode.DIRECT));

        assertThat(row.getEmail()).isNull();
        assertThat(row.getDeptId()).isNull();
    }

    @Test
    void create_invite_stillRequiresAnEmail() {
        assertThatThrownBy(() -> service.create(new UserDto.CreateRequest(
                "bob", null, "", "Bob", "", 1, UserDto.ProvisionMode.INVITE)))
                .hasMessage("error.user.emailRequired");
    }

    @Test
    void update_nullLeavesEmailAndDept_blankClearsThem() {
        UserEntity u = editable("u1");

        service.update("u1", new UserDto.UpdateRequest(null, null, null, null, null));
        assertThat(u.getEmail()).isEqualTo("alice@example.com");
        assertThat(u.getDeptId()).isEqualTo("d1");

        service.update("u1", new UserDto.UpdateRequest("", null, "", null, null));
        assertThat(u.getEmail()).isNull();
        assertThat(u.getDeptId()).isNull();
    }

    @Test
    void update_clearingTheEmail_clearsItInKeycloakToo() {
        editable("u1");
        KeycloakUserService kc = org.mockito.Mockito.mock(KeycloakUserService.class);
        when(keycloakProvider.getIfAvailable()).thenReturn(kc);

        service.update("u1", new UserDto.UpdateRequest("", null, null, null, null));

        // "" is what Keycloak reads as "remove"; it ignores a null.
        verify(kc).updateEmail("acme", "kc-1", "");
        verify(kc, never()).updateProfile(any(), any(), any(), any());
    }

    @Test
    void update_blankEmailOfAUserWithoutOne_doesNotCallKeycloak() {
        editable("u1").setEmail(null);

        service.update("u1", new UserDto.UpdateRequest("", null, null, null, null));

        verify(keycloakProvider, never()).getIfAvailable();
    }

    @Test
    void updateOwnProfile_blankClearsTheEmail() {
        UserEntity me = editable("tester");

        service.updateOwnProfile(new UserDto.ProfileUpdateRequest("", null));

        assertThat(me.getEmail()).isNull();
        assertThat(me.getDeptId()).isEqualTo("d1");
    }

    @Test
    void changeDept_nullLeavesTheDept_blankClearsIt() {
        UserEntity u = editable("u1");

        service.changeDept("u1", null);
        assertThat(u.getDeptId()).isEqualTo("d1");

        service.changeDept("u1", "");
        assertThat(u.getDeptId()).isNull();
    }

    // ─── who owns the initial password ──────────────────────────────────

    @Test
    void create_direct_withKeycloak_storesNoLocalHash() {
        KeycloakUserService kc = org.mockito.Mockito.mock(KeycloakUserService.class);
        when(keycloakProvider.getIfAvailable()).thenReturn(kc);
        when(kc.createUser("acme", "bob", null, "Bob", "Secret#123")).thenReturn("kc-bob");

        UserEntity row = created(new UserDto.CreateRequest(
                "bob", "Secret#123", "", "Bob", null, 1, UserDto.ProvisionMode.DIRECT));

        assertThat(row.getKeycloakId()).isEqualTo("kc-bob");
        assertThat(row.getPasswordHash()).isNull();
        verify(encoder, never()).encode(any());
    }

    @Test
    void create_direct_withoutKeycloak_storesTheHash() {
        when(encoder.encode("Secret#123")).thenReturn("hash");

        UserEntity row = created(new UserDto.CreateRequest(
                "bob", "Secret#123", null, "Bob", null, 1, UserDto.ProvisionMode.DIRECT));

        assertThat(row.getPasswordHash()).isEqualTo("hash");
    }

    // ─── admin password reset (aligned with the platform-user console) ──
    // The admin never types a password: the service rotates a generated temp
    // password (KC temporary=true in OIDC mode / local hash in legacy mode),
    // terminates the target's sessions, and returns the temp password once.

    @Test
    void resetPassword_oidc_rotatesKeycloakTempPassword_andTerminatesSessions() {
        UserEntity u = user("u1", "alice");
        u.setKeycloakId("kc-1");
        when(userMapper.selectById("u1")).thenReturn(u);
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);
        KeycloakUserService kc = org.mockito.Mockito.mock(KeycloakUserService.class);
        when(keycloakProvider.getIfAvailable()).thenReturn(kc);

        UserDto.ResetPwResponse res = service.resetPassword("u1");

        assertThat(res.tempPassword()).hasSize(16);
        assertThat(res.username()).isEqualTo("alice");
        // OIDC mode: the credential lives in Keycloak (realm = tenant), marked
        // temporary so KC forces the user to pick their own on next login. The
        // local password_hash must stay untouched ("as-if-always-OIDC").
        verify(kc).setPassword(eq("acme"), eq("kc-1"), eq(res.tempPassword()), eq(true));
        verify(userMapper, never()).updateById(any(UserEntity.class));
        // Reset must evict the (possibly hijacked) current session holder.
        verify(sessionTermination).terminateUser("u1");
    }

    @Test
    void resetPassword_legacyMode_writesLocalHash() {
        UserEntity u = user("u1", "alice");
        when(userMapper.selectById("u1")).thenReturn(u);
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);
        when(encoder.encode(anyString())).thenReturn("HASHED");

        UserDto.ResetPwResponse res = service.resetPassword("u1");

        assertThat(res.tempPassword()).hasSize(16);
        assertThat(u.getPasswordHash()).isEqualTo("HASHED");
        verify(userMapper).updateById(u);
        verify(sessionTermination).terminateUser("u1");
    }

    @Test
    void resetPassword_legacyMode_reportsAConflictInsteadOfHandingOutADeadPassword() {
        // Legacy mode is the ONE reset path that writes through MyBatis-Plus, so it
        // is the one carrying @Version on update_time. `require(id)` loads the row,
        // then updateById re-checks that version; a concurrent edit in between makes
        // it match nothing. Unchecked, the method still returned the generated temp
        // password and emailed it — the admin hands the user a credential that was
        // never persisted, and the old one still works. Every other updateById in
        // this service already goes through ConcurrentEdit.requireApplied.
        UserEntity u = user("u1", "alice");
        when(userMapper.selectById("u1")).thenReturn(u);
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);
        when(encoder.encode(anyString())).thenReturn("HASHED");
        when(userMapper.updateById(any(UserEntity.class))).thenReturn(0);   // version moved

        assertThatThrownBy(() -> service.resetPassword("u1"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).errorCode())
                .isEqualTo(ErrorCode.OPTIMISTIC_LOCK_CONFLICT);

        // And the side-effects must not have happened: kicking the user's sessions
        // while leaving the old hash in place would lock them out for nothing.
        verify(sessionTermination, never()).terminateUser(anyString());
    }

    @Test
    void resetPassword_refusesProtectedAdmin() {
        when(userMapper.selectById("u1")).thenReturn(builtInAdmin());

        assertThatThrownBy(() -> service.resetPassword("u1"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("error.user.adminProtected");

        verify(sessionTermination, never()).terminateUser(any());
    }

    @Test
    void resetPassword_refusesSelf() {
        // RequestContext userId is "tester" (seeded above) — resetting your own
        // password from the admin console is a self-management footgun; the
        // sanctioned self path is the KC account console.
        assertThatThrownBy(() -> service.resetPassword("tester"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("error.user.selfManagementForbidden");
    }

    @Test
    void assignRoles_refusesTenantSuperAdminTarget() {
        // The SUPER_ADMIN holder is a protected admin: nobody can touch their
        // role bindings (which also makes stripping the super role impossible).
        when(userMapper.selectById("u1")).thenReturn(user("u1", "alice"));
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(1);

        assertThatThrownBy(() -> service.assignRoles("u1", roles("some-other-role-id")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("error.user.adminProtected");

        verify(userRoleMapper, never()).update(any(), any(UpdateWrapper.class));
    }

    @Test
    void assignRoles_refusesGrantingSuperToSecondUser() {
        // SUPER_ADMIN is singular — it can never be granted to a second user.
        when(userMapper.selectById("u1")).thenReturn(user("u1", "alice"));
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);

        assertThatThrownBy(() -> service.assignRoles("u1", roles(BuiltInRoles.SUPER_ADMIN_ID)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("error.user.superAdminSingleton");

        verify(userRoleMapper, never()).update(any(), any(UpdateWrapper.class));
    }

    @Test
    void assignRoles_allowsNormalUserRoleChange() {
        when(userMapper.selectById("u1")).thenReturn(user("u1", "alice"));
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);

        service.assignRoles("u1", roles("other-role"));

        verify(userRoleMapper).update(eq(null), any(UpdateWrapper.class)); // unlink-all step
        verify(userRoleMapper).insert(any(UserRoleEntity.class));
        verify(cacheService).evictUser("u1");
    }

    @Test
    void assignRoles_refusesUnknownRoleId() {
        // Only 1 of the 2 supplied ids is a live role of this tenant. Without
        // this guard the link insert relied on the DB: an unknown id trips the
        // role FK → 500 "Unhandled exception"; a soft-deleted or ANOTHER
        // TENANT's id satisfies the FK (it references core_rbac_role(id) only,
        // not the tenant) and silently inserts a junk link.
        when(userMapper.selectById("u1")).thenReturn(user("u1", "alice"));
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);
        when(userRoleMapper.countLiveRoles(any(), eq("acme"))).thenReturn(1L);

        assertThatThrownBy(() -> service.assignRoles("u1", roles("live-role", "ghost-role")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("error.user.roleNotFound");

        // Nothing written — not even the unlink-all step.
        verify(userRoleMapper, never()).update(any(), any(UpdateWrapper.class));
        verify(userRoleMapper, never()).insert(any(UserRoleEntity.class));
    }

    // ── malformed roleIds: validated set must equal written set ──────────────
    //
    // assertRolesExist used to dedup + drop null/blank internally while the insert
    // loop iterated the RAW request list, so these three bodies passed validation
    // and then died at the DB as a 500 (each verified against the real DB):
    //   ["R1","R1"] → duplicate key value violates uk_core_rbac_user_role
    //   ["R1",null] → null value in column "role_id" violates not-null constraint
    //   ["R1",""]   → violates fk_core_rbac_user_role_role
    // RoleAdminService's three sibling bind methods never had the gap (dedupOrEmpty).

    @Test
    void assignRoles_duplicateRoleIdIsCollapsed_notInsertedTwice() {
        when(userMapper.selectById("u1")).thenReturn(user("u1", "alice"));
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);

        service.assignRoles("u1", roles("dup-role", "dup-role", "dup-role"));

        ArgumentCaptor<UserRoleEntity> cap = ArgumentCaptor.forClass(UserRoleEntity.class);
        verify(userRoleMapper, times(1)).insert(cap.capture());
        assertThat(cap.getValue().getRoleId()).isEqualTo("dup-role");
    }

    @Test
    void assignRoles_nullAndBlankRoleIdsAreDropped_neverReachTheInsert() {
        when(userMapper.selectById("u1")).thenReturn(user("u1", "alice"));
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);

        service.assignRoles("u1", roles("real-role", null, "", "   "));

        ArgumentCaptor<UserRoleEntity> cap = ArgumentCaptor.forClass(UserRoleEntity.class);
        verify(userRoleMapper, times(1)).insert(cap.capture());
        assertThat(cap.getValue().getRoleId()).isEqualTo("real-role");
    }

    @Test
    void assignRoles_existenceGuardSeesTheSanitisedSet_notTheRawList() {
        // The count the guard compares against must be the size of what will
        // actually be written. With ["R1","R1"] the DB holds 1 live role, so a
        // guard fed the raw 2-element list would wrongly reject a valid request.
        when(userMapper.selectById("u1")).thenReturn(user("u1", "alice"));
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);
        when(userRoleMapper.countLiveRoles(any(), eq("acme"))).thenReturn(1L);

        service.assignRoles("u1", roles("dup-role", "dup-role"));

        verify(userRoleMapper).insert(any(UserRoleEntity.class));
    }

    @Test
    void assignRoles_allBlankListIsTreatedAsClearAll() {
        when(userMapper.selectById("u1")).thenReturn(user("u1", "alice"));
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);

        service.assignRoles("u1", roles(null, "", "  "));

        verify(userRoleMapper).update(eq(null), any(UpdateWrapper.class));   // unlink-all still runs
        verify(userRoleMapper, never()).insert(any(UserRoleEntity.class));
    }

    @Test
    void assignRoles_allowsClearingAllRoles() {
        // An empty list is "strip every role" — the guard must not reject it.
        when(userMapper.selectById("u1")).thenReturn(user("u1", "alice"));
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);

        service.assignRoles("u1", roles());

        verify(userRoleMapper).update(eq(null), any(UpdateWrapper.class));
        verify(userRoleMapper, never()).insert(any(UserRoleEntity.class));
    }

    @Test
    void listRoleAssignments_returnsOnlyLiveTenantRoles_withTheirScope() {
        // Must go through the JOIN-to-role query, not a bare user_role select:
        // a dangling link (soft-deleted or cross-tenant role) would otherwise
        // show up as a checked-but-unknown role in the assignment dialog.
        when(userMapper.selectById("u1")).thenReturn(user("u1", "alice"));
        UserRoleEntity inherited = new UserRoleEntity();
        inherited.setRoleId("r-inherit");
        UserRoleEntity custom = new UserRoleEntity();
        custom.setRoleId("r-custom");
        custom.setDataScope(5);
        when(userRoleMapper.findActiveByUserId("u1", "acme")).thenReturn(List.of(inherited, custom));
        UserRoleDeptEntity dept = new UserRoleDeptEntity();
        dept.setRoleId("r-custom");
        dept.setDeptId("d1");
        when(userRoleDeptMapper.findActiveByUserId("u1", "acme")).thenReturn(List.of(dept));

        assertThat(service.listRoleAssignments("u1")).containsExactly(
                new UserDto.RoleAssignment("r-inherit", null, List.of()),
                new UserDto.RoleAssignment("r-custom", 5, List.of("d1")));

        verify(userRoleMapper, never()).selectList(any());
    }

    // ── per-assignment data scope ────────────────────────────────────────────

    private void assignable() {
        when(userMapper.selectById("u1")).thenReturn(user("u1", "alice"));
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);
    }

    @Test
    void assignRoles_storesTheCustomScopeWithItsDedupedDepts() {
        assignable();
        when(deptMapper.selectCount(any())).thenReturn(2L);

        service.assignRoles("u1", List.of(
                new UserDto.RoleAssignment("manager", 5, java.util.Arrays.asList("dA", "dB", "dA", null, " "))));

        ArgumentCaptor<UserRoleEntity> link = ArgumentCaptor.forClass(UserRoleEntity.class);
        verify(userRoleMapper).insert(link.capture());
        assertThat(link.getValue().getDataScope()).isEqualTo(5);

        ArgumentCaptor<UserRoleDeptEntity> depts = ArgumentCaptor.forClass(UserRoleDeptEntity.class);
        verify(userRoleDeptMapper, times(2)).insert(depts.capture());
        assertThat(depts.getAllValues()).extracting(UserRoleDeptEntity::getDeptId).containsExactly("dA", "dB");
        assertThat(depts.getAllValues()).allSatisfy(d -> {
            assertThat(d.getUserId()).isEqualTo("u1");
            assertThat(d.getRoleId()).isEqualTo("manager");
        });
        verify(cacheService).evictUser("u1");
    }

    @Test
    void assignRoles_dropsDeptsLeftOverFromAScopeThatIsNotCustom() {
        assignable();

        service.assignRoles("u1", List.of(new UserDto.RoleAssignment("manager", 3, List.of("dA"))));

        verify(userRoleDeptMapper, never()).insert(any(UserRoleDeptEntity.class));
        verify(deptMapper, never()).selectCount(any());
    }

    @Test
    void assignRoles_clearsThePreviousCustomDepts() {
        assignable();

        service.assignRoles("u1", roles("manager"));

        ArgumentCaptor<UpdateWrapper<UserRoleDeptEntity>> cap = ArgumentCaptor.forClass(UpdateWrapper.class);
        verify(userRoleDeptMapper).update(eq(null), cap.capture());
        assertThat(cap.getValue().getSqlSet()).contains("mark=");
    }

    @Test
    void assignRoles_refusesAnInvalidScope_beforeWritingAnything() {
        assignable();

        // CUSTOM with nothing selected — would silently mean "sees nothing".
        assertThatThrownBy(() -> service.assignRoles("u1",
                List.of(new UserDto.RoleAssignment("manager", 5, List.of()))))
                .hasMessageContaining("error.user.scopeDeptRequired");
        // Unknown scope code.
        assertThatThrownBy(() -> service.assignRoles("u1",
                List.of(new UserDto.RoleAssignment("manager", 99, null))))
                .hasMessageContaining("dataScope");
        // Deleted / other-tenant department.
        when(deptMapper.selectCount(any())).thenReturn(1L);
        assertThatThrownBy(() -> service.assignRoles("u1",
                List.of(new UserDto.RoleAssignment("manager", 5, List.of("live", "ghost")))))
                .hasMessageContaining("error.user.scopeDeptNotFound");

        verify(userRoleMapper, never()).update(any(), any(UpdateWrapper.class));
        verify(userRoleMapper, never()).insert(any(UserRoleEntity.class));
        verify(userRoleDeptMapper, never()).insert(any(UserRoleDeptEntity.class));
    }

    @Test
    void aUserWhoMerelySharesTheBuiltInName_inAnotherTenant_isOrdinary() {
        UserEntity u = user("u1", "demo-admin");
        u.setTenantId("acme");
        when(userMapper.selectById("u1")).thenReturn(u);
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);

        service.changeDept("u1", "d1");

        verify(userMapper).updateById(u);
        assertThat(service.get("u1").builtin()).isFalse();
    }

    @Test
    void assignRoles_checksTheCeilingOnlyForWhatChanges() {
        when(userMapper.selectById("u1")).thenReturn(user("u1", "someone"));
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);
        UserRoleEntity held = new UserRoleEntity();
        held.setRoleId("held");
        when(userRoleMapper.findActiveByUserId("u1", "acme")).thenReturn(List.of(held));

        service.assignRoles("u1", roles("held", "added"));

        // "held" may well exceed the caller; re-saving it unchanged grants nothing.
        verify(ceiling).assertCanAssign(any(), org.mockito.ArgumentMatchers.argThat(a -> a.roleId().equals("added")));
        verify(ceiling, never()).assertCanAssign(any(), org.mockito.ArgumentMatchers.argThat(a -> a.roleId().equals("held")));
    }

    @Test
    void assignRoles_beyondTheCeiling_writesNothing() {
        when(userMapper.selectById("u1")).thenReturn(user("u1", "someone"));
        when(userRoleMapper.existsActiveLink("u1", BuiltInRoles.SUPER_ADMIN_ID, "acme")).thenReturn(null);
        org.mockito.Mockito.doThrow(new BusinessException(ErrorCode.FORBIDDEN, "error.grant.beyondOwn"))
                .when(ceiling).assertCanAssign(any(), any());

        assertThatThrownBy(() -> service.assignRoles("u1", roles("stronger")))
                .isInstanceOf(BusinessException.class).hasMessage("error.grant.beyondOwn");

        verify(userRoleMapper, never()).update(any(), any());
        verify(userRoleMapper, never()).insert(any(UserRoleEntity.class));
    }

    // ─── the version the form was loaded with ───────────────────────────

    private static final OffsetDateTime STORED = OffsetDateTime.parse("2026-01-01T00:00:00.123456Z");

    private static UserDto.UpdateRequest rename(OffsetDateTime loaded) {
        return new UserDto.UpdateRequest("alice-new@example.com", "Alice New", null, 0, loaded);
    }

    @Test
    void update_onAnOutdatedForm_isRefused_andNothingHappens() {
        editable("u1").setUpdateTime(STORED);

        assertThatThrownBy(() -> service.update("u1", rename(STORED.minusSeconds(1))))
                .hasMessage("error.common.concurrentEdit");

        verify(userMapper, never()).updateById(any(UserEntity.class));
        org.mockito.Mockito.verifyNoInteractions(keycloakProvider, sessionTermination, cacheService, mailProvider);
    }

    @Test
    void update_withTheLoadedVersion_orNone_isSaved() {
        UserEntity u = editable("u1");
        u.setUpdateTime(STORED);
        assertThat(service.get("u1").updateTime()).isEqualTo(STORED);

        service.update("u1", rename(STORED));
        service.update("u1", rename(null));

        verify(userMapper, times(2)).updateById(u);
    }

    /** The drawer stays open when assigning roles after the PUT fails; its retry must not look outdated. */
    @Test
    void update_answersTheVersionOfTheNextSave() {
        UserEntity u = editable("u1");
        u.setUpdateTime(STORED);
        when(userMapper.updateById(u)).thenAnswer(inv -> {
            u.setUpdateTime(STORED.plusSeconds(5));   // what MyBatis-Plus leaves on the entity: UpdateByIdTest
            return 1;
        });

        OffsetDateTime next = service.update("u1", rename(STORED));

        assertThat(next).isEqualTo(STORED.plusSeconds(5));
        service.update("u1", rename(next));
    }
}
