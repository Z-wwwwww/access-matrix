package com.platform.system.platform.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.platform.core.common.error.BusinessException;
import com.platform.core.infrastructure.config.properties.AppMailProperties;
import com.platform.core.infrastructure.mail.MailService;
import com.platform.core.infrastructure.numbering.NumberingService;
import com.platform.core.infrastructure.security.keycloak.KeycloakRealmService;
import com.platform.core.infrastructure.security.keycloak.KeycloakUserService;
import com.platform.system.auth.service.InviteTokenService;
import com.platform.system.platform.dto.TenantDto;
import com.platform.system.platform.entity.TenantEntity;
import com.platform.system.platform.mapper.TenantMapper;
import com.platform.system.rbac.service.RbacSeederService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pins the TenantAdminService branching that matters most:
 *
 *   1. The reserved code 'system' cannot be created ('demo' is ordinary now).
 *   2. Existing code conflicts fail BEFORE we touch Keycloak (so we
 *      never leak orphan realms on duplicate-name attempts).
 *   3. The two-sided create writes Keycloak FIRST, then DB, and the
 *      onboarding flow (numbering → rbac seed → user create → KC user
 *      → invite mint → mail) runs in that order so a failure at any
 *      step doesn't leave a half-provisioned tenant.
 *   4. softDelete refuses built-in tenants AND disables the KC realm
 *      before marking the registry row dead.
 *   5. Suspend / resume call the right KC methods and toggle status.
 *   6. update propagates displayName to KC.
 *   7. Admin username resolution: explicit → use as-is; null → derive
 *      from email local-part.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TenantAdminServiceTest {

    @Mock TenantMapper tenantMapper;
    @Mock KeycloakRealmService realmService;
    @Mock KeycloakUserService kcUserService;
    @Mock NumberingService numberingService;
    @Mock RbacSeederService rbacSeederService;
    @Mock InviteTokenService inviteTokenService;
    @Mock MailService mailService;
    @Mock AppMailProperties mailProps;
    @Mock JdbcTemplate jdbc;
    @Mock com.platform.system.auth.service.SessionTerminationService sessionTermination;
    @Mock com.platform.system.rbac.service.BuiltInRoleLookup roleLookup;
    @Mock com.platform.system.rbac.service.PermissionCacheService permissionCacheService;

    private ObjectProvider<KeycloakRealmService> realmServiceProvider;
    private ObjectProvider<KeycloakUserService> userServiceProvider;
    private ObjectProvider<MailService> mailProvider;
    private ObjectProvider<TenantAdminService> selfProvider;
    private TenantAdminService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        realmServiceProvider = (ObjectProvider<KeycloakRealmService>) mock(ObjectProvider.class);
        userServiceProvider = (ObjectProvider<KeycloakUserService>) mock(ObjectProvider.class);
        mailProvider = (ObjectProvider<MailService>) mock(ObjectProvider.class);
        selfProvider = (ObjectProvider<TenantAdminService>) mock(ObjectProvider.class);
        when(realmServiceProvider.getIfAvailable()).thenReturn(realmService);
        when(userServiceProvider.getIfAvailable()).thenReturn(kcUserService);
        when(mailProvider.getIfAvailable()).thenReturn(mailService);
        when(mailProps.baseUrl()).thenReturn("https://app.test");
        when(mailProps.fromName()).thenReturn("Access Matrix");
        when(mailProps.from()).thenReturn("noreply@test");

        // Default happy-path stubs the create flow needs to reach the end.
        when(kcUserService.createUser(anyString(), anyString(), anyString(), anyString(), eq(null)))
                .thenReturn("kc-uuid-new");
        when(numberingService.next(eq("USER"), anyString())).thenReturn("U00000001");
        when(rbacSeederService.seedDefaultsForTenant(anyString())).thenReturn("ROLE-NEW-SUPER");
        when(inviteTokenService.mint(anyString(), anyString(), anyString())).thenReturn("invite-token-xyz");

        service = new TenantAdminService(tenantMapper, realmServiceProvider, userServiceProvider,
                numberingService, rbacSeederService, inviteTokenService,
                mailProvider, mailProps, jdbc, selfProvider, sessionTermination, roleLookup,
                permissionCacheService);
        // In-process self-proxy: persistNewTenant runs directly on the same
        // instance (no real transaction in a unit test — interactions still verify).
        when(selfProvider.getObject()).thenReturn(service);
    }

    private TenantEntity row(String id, String code) {
        TenantEntity e = new TenantEntity();
        e.setId(id);
        e.setTenantId("system");
        e.setTenantCode(code);
        e.setDisplayName(code + " display");
        e.setStatus(1);
        e.setMark(1);
        return e;
    }

    // ─── create: validation gates ──────────────────────────────────────

    @Test
    void create_reservedSystemCode_rejected() {
        TenantDto.CreateRequest req = new TenantDto.CreateRequest(
                "system", "Should not work", null, null);

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("reserved");

        verify(realmService, never()).realmExists(any());
        verify(realmService, never()).createRealmFromTemplate(any(), any());
        verify(tenantMapper, never()).insert(any(TenantEntity.class));
    }

    @Test
    void create_demoCode_noLongerReserved() {
        // 'demo' is now an ordinary tenant code — the reserved gate must NOT fire.
        // It already exists (seeded), so create falls through to the duplicate
        // check; we assert the failure is "already exists", NOT "reserved".
        when(tenantMapper.findActiveByCode("demo")).thenReturn(row("id-demo", "demo"));
        TenantDto.CreateRequest req = new TenantDto.CreateRequest(
                "demo", "Should hit duplicate, not reserved", null, null);

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already exists")
                .hasMessageNotContaining("reserved");

        verify(tenantMapper, never()).insert(any(TenantEntity.class));
    }

    @Test
    void create_codeAlreadyInRegistry_failsBeforeTouchingKeycloak() {
        when(tenantMapper.findActiveByCode("acme")).thenReturn(row("ULID-EXIST", "acme"));
        TenantDto.CreateRequest req = new TenantDto.CreateRequest(
                "acme", "Duplicate", null, null);

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already exists");

        verify(realmService, never()).createRealmFromTemplate(any(), any());
        verify(tenantMapper, never()).insert(any(TenantEntity.class));
    }

    @Test
    void create_realmExistsInKc_failsBeforeRegistryInsert() {
        when(tenantMapper.findActiveByCode("acme")).thenReturn(null);
        when(realmService.realmExists("acme")).thenReturn(true);
        TenantDto.CreateRequest req = new TenantDto.CreateRequest(
                "acme", "Acme", null, null);

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already exists in Keycloak");

        verify(realmService, never()).createRealmFromTemplate(any(), any());
        verify(tenantMapper, never()).insert(any(TenantEntity.class));
    }

    @Test
    void create_kcAbsent_refuses() {
        when(tenantMapper.findActiveByCode("acme")).thenReturn(null);
        when(realmServiceProvider.getIfAvailable()).thenReturn(null);

        assertThatThrownBy(() -> service.create(new TenantDto.CreateRequest(
                "acme", "Acme", null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Keycloak is not enabled");

        verify(tenantMapper, never()).insert(any(TenantEntity.class));
    }

    // ─── create: full onboarding happy path ────────────────────────────

    @Test
    void create_happyPath_orderingThroughOnboarding() {
        when(tenantMapper.findActiveByCode("acme")).thenReturn(null);
        when(realmService.realmExists("acme")).thenReturn(false);
        TenantDto.CreateRequest req = new TenantDto.CreateRequest(
                "acme", "Acme Corp.", "admin@acme.example", null);

        String newId = service.create(req);
        assertThat(newId).hasSize(26);   // ULID

        // Ordering after the saga refactor: both EXTERNAL Keycloak mutations
        // (realm, then admin user) run FIRST and outside the DB transaction,
        // so they can be compensated by realm-delete if the DB work fails.
        // The DB writes then run as one atomic block. So KC createUser now
        // precedes tenantMapper.insert (it used to be interleaved mid-DB).
        org.mockito.InOrder inOrder = org.mockito.Mockito.inOrder(
                realmService, kcUserService, tenantMapper, numberingService,
                rbacSeederService, inviteTokenService, mailService);
        inOrder.verify(realmService).createRealmFromTemplate("acme", "Acme Corp.");
        inOrder.verify(kcUserService).createUser(eq("acme"), eq("admin"),
                eq("admin@acme.example"), anyString(), eq(null));
        inOrder.verify(tenantMapper).insert(any(TenantEntity.class));
        inOrder.verify(numberingService).seedDefaultsForTenant("acme");
        inOrder.verify(rbacSeederService).seedDefaultsForTenant("acme");
        inOrder.verify(inviteTokenService).mint(eq("acme"), anyString(), eq("kc-uuid-new"));
        inOrder.verify(mailService).sendHtmlAsync(eq("admin@acme.example"),
                any(), eq("user-invite.subject"), any(Object[].class),
                eq("user-invite"), any());
        // Happy path must NOT compensate.
        verify(realmService, never()).deleteRealm(any());
    }

    // ─── create: compensation on failure ───────────────────────────────

    @Test
    void create_dbWriteFails_compensatesByDeletingRealm() {
        when(tenantMapper.findActiveByCode("acme")).thenReturn(null);
        when(realmService.realmExists("acme")).thenReturn(false);
        // A DB-side step throws AFTER the realm + KC user were created.
        when(rbacSeederService.seedDefaultsForTenant("acme"))
                .thenThrow(new RuntimeException("rbac seed blew up"));
        TenantDto.CreateRequest req = new TenantDto.CreateRequest(
                "acme", "Acme", "admin@acme.example", null);

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("rbac seed blew up");

        // Realm was created, DB failed → compensate by deleting the realm so
        // no orphan blocks a retry. (Realm delete cascades the KC user too.)
        verify(realmService).createRealmFromTemplate("acme", "Acme");
        verify(realmService).deleteRealm("acme");
    }

    @Test
    void create_kcUserCreateFails_compensatesByDeletingRealm() {
        when(tenantMapper.findActiveByCode("acme")).thenReturn(null);
        when(realmService.realmExists("acme")).thenReturn(false);
        // The realm is created, but provisioning its admin user fails.
        when(kcUserService.createUser(anyString(), anyString(), anyString(), anyString(), eq(null)))
                .thenThrow(new KeycloakUserService.KeycloakOperationException("kc user create failed"));
        TenantDto.CreateRequest req = new TenantDto.CreateRequest(
                "acme", "Acme", "admin@acme.example", null);

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(RuntimeException.class);

        verify(realmService).createRealmFromTemplate("acme", "Acme");
        verify(realmService).deleteRealm("acme");
        // DB transaction never got a chance to insert anything.
        verify(tenantMapper, never()).insert(any(TenantEntity.class));
    }

    @Test
    void create_explicitAdminUsername_usedVerbatim() {
        when(tenantMapper.findActiveByCode("acme")).thenReturn(null);
        when(realmService.realmExists("acme")).thenReturn(false);
        TenantDto.CreateRequest req = new TenantDto.CreateRequest(
                "acme", "Acme", "ops@acme.example", "tenant-owner");

        service.create(req);

        verify(kcUserService).createUser(eq("acme"), eq("tenant-owner"),
                eq("ops@acme.example"), anyString(), eq(null));
    }

    @Test
    void create_explicitAdminUsernameTooShortForKeycloak_refusedBeforeTheRealmExists() {
        assertThatThrownBy(() -> service.create(new TenantDto.CreateRequest(
                "acme", "Acme", "ops@example.com", "li")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("adminUsername");

        verify(realmService, never()).createRealmFromTemplate(any(), any());
    }

    @Test
    void create_nullContactEmail_stillProvisionsUserButSkipsMail() {
        // Operator might be onboarding a tenant whose admin email isn't
        // known yet. Don't block creation — the registry + user + invite
        // token exist; operator can resend invite via a follow-up endpoint.
        when(tenantMapper.findActiveByCode("acme")).thenReturn(null);
        when(realmService.realmExists("acme")).thenReturn(false);
        TenantDto.CreateRequest req = new TenantDto.CreateRequest(
                "acme", "Acme", null, "admin");

        service.create(req);

        verify(rbacSeederService).seedDefaultsForTenant("acme");
        // Mail step short-circuits when email is null — never call mailService.
        verify(mailService, never()).sendHtmlAsync(any(), any(), any(),
                any(Object[].class), any(), any());
    }

    // ─── resendAdminInvite ────────────────────────────────────────────

    /** Stub a tenant with one pending invite + its admin user. */
    private void stubPendingInvite(String code, String userId, String kcId,
                                   String username, String displayName, String email) {
        when(tenantMapper.selectById("id-" + code)).thenReturn(row("id-" + code, code));
        java.util.Map<String, Object> invite = new java.util.HashMap<>();
        invite.put("user_id", userId);
        invite.put("keycloak_id", kcId);
        when(jdbc.queryForList(org.mockito.ArgumentMatchers.contains("core_user_invite"),
                org.mockito.ArgumentMatchers.<Object[]>any())).thenReturn(List.of(invite));
        java.util.Map<String, Object> user = new java.util.HashMap<>();
        user.put("username", username);
        user.put("display_name", displayName);
        user.put("email", email);
        when(jdbc.queryForMap(org.mockito.ArgumentMatchers.contains("core_auth_user"),
                org.mockito.ArgumentMatchers.<Object[]>any())).thenReturn(user);
    }

    @Test
    void resendInvite_noCorrection_resendsToCurrentEmail() {
        stubPendingInvite("acme", "u-admin", "kc-admin", "admin", "Acme Admin", "admin@acme.example");

        service.resendAdminInvite("id-acme", null);

        // Old links closed, then re-minted + mailed to the CURRENT address; no email correction anywhere.
        var inOrder = org.mockito.Mockito.inOrder(inviteTokenService);
        inOrder.verify(inviteTokenService).closeOpen("acme", "u-admin");
        inOrder.verify(inviteTokenService).mint("acme", "u-admin", "kc-admin");
        verify(mailService).sendHtmlAsync(eq("admin@acme.example"), any(),
                eq("user-invite.subject"), any(Object[].class), eq("user-invite"), any());
        verify(kcUserService, never()).updateEmail(anyString(), anyString(), anyString());
    }

    @Test
    void resendInvite_correctedEmailAlreadyTaken_saysSoPrecisely() {
        // The fourth email-edit path. UserAdminService.update / .updateOwnProfile go
        // through assertEmailAvailable, and PlatformUserAdminService.create / .update
        // run their own dup counts, all so the operator is told WHICH field clashed --
        // that was the point of "duplicate-email pre-check on all email-edit paths".
        // This one had no check, so the clash surfaced only as the unique index
        // firing: a DuplicateKeyException mapped to the generic 700
        // "error.common.duplicateKey" ("this name or code is already taken"), which
        // does not tell the operator the EMAIL is the problem.
        stubPendingInvite("acme", "u-admin", "kc-admin", "admin", "Acme Admin", "old@wrong.example");
        when(jdbc.queryForObject(org.mockito.ArgumentMatchers.contains("COUNT(*)"),
                eq(Long.class), any(), any(), any())).thenReturn(1L);

        assertThatThrownBy(() -> service.resendAdminInvite("id-acme", "taken@acme.example"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("error.user.emailExists");

        // Nothing may have been touched: not the row, not the tenant contact, not KC,
        // and above all no invite mail to an address we just refused.
        verify(jdbc, never()).update(org.mockito.ArgumentMatchers.contains("UPDATE core_auth_user SET email"),
                any(Object[].class));
        verify(kcUserService, never()).updateEmail(anyString(), anyString(), anyString());
        verify(mailService, never()).sendHtmlAsync(anyString(), any(), anyString(),
                any(Object[].class), anyString(), any());
    }

    @Test
    void resendInvite_withCorrectedEmail_fixesEverywhereThenResends() {
        stubPendingInvite("acme", "u-admin", "kc-admin", "admin", "Acme Admin", "old@wrong.example");

        service.resendAdminInvite("id-acme", "right@acme.example");

        // Email corrected in the user row, the tenant contact, and Keycloak...
        verify(jdbc).update(org.mockito.ArgumentMatchers.contains("UPDATE core_auth_user SET email"),
                any(Object[].class));
        verify(jdbc).update(org.mockito.ArgumentMatchers.contains("UPDATE core_tenant SET contact_email"),
                any(Object[].class));
        verify(kcUserService).updateEmail("acme", "kc-admin", "right@acme.example");
        // ...then re-sent to the NEW address.
        verify(inviteTokenService).mint(eq("acme"), eq("u-admin"), eq("kc-admin"));
        verify(mailService).sendHtmlAsync(eq("right@acme.example"), any(),
                eq("user-invite.subject"), any(Object[].class), eq("user-invite"), any());
    }

    @Test
    void resendInvite_noPendingInvite_rejected() {
        when(tenantMapper.selectById("id-acme")).thenReturn(row("id-acme", "acme"));
        when(jdbc.queryForList(org.mockito.ArgumentMatchers.contains("core_user_invite"),
                org.mockito.ArgumentMatchers.<Object[]>any())).thenReturn(List.of());

        assertThatThrownBy(() -> service.resendAdminInvite("id-acme", null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("No pending admin invite");

        verify(inviteTokenService, never()).mint(anyString(), anyString(), anyString());
    }

    @Test
    void resendInvite_selectsTheAdminByBuiltInRole_notTheNewestInvite() {
        // The pick must be scoped to the holder of the tenant's built-in SUPER_ADMIN
        // role. Ordinary business users invited via UserAdminService (INVITE mode)
        // land in the SAME core_user_invite table under the SAME tenant_id and share
        // app.invite.token-ttl, so the old "ORDER BY expires_at DESC LIMIT 1" simply
        // returned the most recently invited person — verified against the real DB
        // that this was a business user, not the admin. Assert the SQL carries the
        // role join; without it the statement cannot be discriminating.
        stubPendingInvite("acme", "u-admin", "kc-admin", "admin", "Acme Admin", "admin@acme.example");

        service.resendAdminInvite("id-acme", null);

        org.mockito.ArgumentCaptor<String> sql = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(jdbc).queryForList(sql.capture(), org.mockito.ArgumentMatchers.<Object[]>any());
        assertThat(sql.getValue())
                .contains("core_rbac_user_role")
                .contains("is_built_in = 1")
                .doesNotContain("SELECT user_id, keycloak_id FROM core_user_invite WHERE");
    }

    @Test
    void resendInvite_refusedForTheBuiltInSystemTenant() {
        // The UI disables the button for the built-in tenant; the endpoint is the real
        // boundary. 'system' carries the PLATFORM_ADMIN / PLATFORM_OPERATOR built-in
        // roles plus the ops users' own pending invites, so the role join alone would
        // still match an ops user and re-mail them with TENANT-admin wording.
        when(tenantMapper.selectById("id-system")).thenReturn(row("id-system", "system"));

        assertThatThrownBy(() -> service.resendAdminInvite("id-system", null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Built-in tenant");

        verify(inviteTokenService, never()).mint(anyString(), anyString(), anyString());
        verify(jdbc, never()).queryForList(anyString(), org.mockito.ArgumentMatchers.<Object[]>any());
    }

    // ─── SUPER_ADMIN-role-id cache invalidation ───────────────────────
    //
    // BuiltInRoleLookup caches tenantCode -> SUPER_ADMIN role id for 10 minutes, and
    // caches the "not found" answer too (its loader wraps in Optional so Caffeine
    // will). This service is the only thing that changes that mapping, and
    // invalidate() had ZERO callers. Hard-delete + RE-CREATE of the same code is a
    // supported workflow (uk_core_tenant_code is partial on mark = 1) and the
    // re-seeded role gets a FRESH ULID — verified against the real DB that the id
    // changes and that existsActiveLink() with the old id returns 0 rows, i.e.
    // isTenantSuperAdmin() stops recognising the new tenant's super admin.

    @Test
    void hardDelete_invalidatesTheCachedSuperAdminRoleId() {
        TenantEntity row = row("id-acme", "acme");
        row.setStatus(0);   // must be suspended first
        when(tenantMapper.selectById("id-acme")).thenReturn(row);

        service.hardDelete("id-acme", "acme");

        verify(roleLookup).invalidate("acme");
    }

    // The second cache keyed by TENANT CODE, and the one that was missed.
    // deptTree is @Cacheable(key = "#tenantId") with a 30-minute TTL
    // (app.cache.specs), so after a hard-delete its rows are gone from
    // core_rbac_dept while the cached tree survives — and a re-create of the
    // same code (the supported workflow the test above exists for) serves the
    // DELETED tenant's departments to the NEW tenant's admin, in /dept/tree and
    // in every picker built on it. Picking one writes a dept_id matching no row,
    // and DataScopeQueryService then resolves a null path and falls back to that
    // dangling id, so the user silently sees nothing.
    @Test
    void hardDelete_invalidatesTheTenantKeyedDeptCaches() {
        TenantEntity row = row("id-acme", "acme");
        row.setStatus(0);
        when(tenantMapper.selectById("id-acme")).thenReturn(row);

        service.hardDelete("id-acme", "acme");

        verify(permissionCacheService).evictAllDepts();
    }

    @Test
    void create_invalidatesTheCachedSuperAdminRoleId() {
        // Covers the negative-caching half: a code probed before its role existed
        // (e.g. right after the previous tenant of the same code was hard-deleted)
        // would otherwise keep answering null for up to 10 minutes.
        service.create(new TenantDto.CreateRequest("acme", "Acme", "admin@acme.example", null));

        verify(roleLookup).invalidate("acme");
    }

    // ─── deriveUsernameFromEmail unit tests ───────────────────────────

    @Test
    void deriveUsername_basicLocalPart() {
        assertThat(TenantAdminService.deriveUsernameFromEmail("admin@acme.example")).isEqualTo("admin");
        assertThat(TenantAdminService.deriveUsernameFromEmail("Ops.Team@acme.example")).isEqualTo("opsteam");
    }

    @Test
    void deriveUsername_plusAddressing_stripsPlus() {
        // info+platform@acme.com is the Gmail-style alias — '+' isn't valid
        // in our username, drop everything outside [a-z0-9_-].
        assertThat(TenantAdminService.deriveUsernameFromEmail("info+team@acme.com")).isEqualTo("infoteam");
    }

    @Test
    void deriveUsername_emptyOrUnparseable_fallsBackToAdmin() {
        assertThat(TenantAdminService.deriveUsernameFromEmail(null)).isEqualTo("admin");
        assertThat(TenantAdminService.deriveUsernameFromEmail("")).isEqualTo("admin");
        assertThat(TenantAdminService.deriveUsernameFromEmail("...@acme.com")).isEqualTo("admin");
        assertThat(TenantAdminService.deriveUsernameFromEmail("@acme.com")).isEqualTo("admin");
    }

    @Test
    void deriveUsername_leadingSeparator_stripped() {
        // Username must start with alphanumeric; strip leading dash/underscore.
        assertThat(TenantAdminService.deriveUsernameFromEmail("_internal@acme.com")).isEqualTo("internal");
    }

    @Test
    void deriveUsername_tooShortForKeycloak_getsAdminSuffix() {
        assertThat(TenantAdminService.deriveUsernameFromEmail("li@example.com")).isEqualTo("li-admin");
        assertThat(TenantAdminService.deriveUsernameFromEmail("_Z.@example.com")).isEqualTo("z-admin");
        assertThat(TenantAdminService.deriveUsernameFromEmail("bob@example.com")).isEqualTo("bob");
    }

    // ─── hardDelete ──────────────────────────────────────────────────
    // Recycle-bin model: tenant must already be suspended (status=0)
    // before hardDelete is callable. confirmCode must match tenant_code.

    private TenantEntity suspendedRow(String id, String code) {
        TenantEntity e = row(id, code);
        e.setStatus(0);
        return e;
    }

    @Test
    void hardDelete_builtInSystem_refused() {
        when(tenantMapper.selectById("id-sys")).thenReturn(suspendedRow("id-sys", "system"));

        assertThatThrownBy(() -> service.hardDelete("id-sys", "system"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Built-in tenant");

        verify(realmService, never()).deleteRealm(any());
    }

    @Test
    void hardDelete_activeTenant_refused_mustSuspendFirst() {
        // status=1 → active → recycle-bin rule kicks in: refuse.
        when(tenantMapper.selectById("id-acme")).thenReturn(row("id-acme", "acme"));

        assertThatThrownBy(() -> service.hardDelete("id-acme", "acme"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("must be suspended before delete");

        verify(realmService, never()).deleteRealm(any());
        verify(jdbc, never()).update(anyString(), org.mockito.ArgumentMatchers.<Object[]>any());
    }

    @Test
    void hardDelete_mismatchedConfirmCode_refused() {
        when(tenantMapper.selectById("id-acme")).thenReturn(suspendedRow("id-acme", "acme"));

        assertThatThrownBy(() -> service.hardDelete("id-acme", "acmeXXX"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("confirmCode must match");

        verify(realmService, never()).deleteRealm(any());
        verify(jdbc, never()).update(anyString(), org.mockito.ArgumentMatchers.<Object[]>any());
    }

    @Test
    void hardDelete_alreadyDeleted_notFound() {
        TenantEntity gone = suspendedRow("id-x", "x");
        gone.setMark(0);
        when(tenantMapper.selectById("id-x")).thenReturn(gone);

        assertThatThrownBy(() -> service.hardDelete("id-x", "x"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("not found");
    }

    @Test
    void hardDelete_happyPath_dropsBusinessRowsThenKcThenRegistry() {
        when(tenantMapper.selectById("id-acme")).thenReturn(suspendedRow("id-acme", "acme"));
        when(jdbc.update(anyString(), org.mockito.ArgumentMatchers.<Object[]>any())).thenReturn(1);

        service.hardDelete("id-acme", "acme");

        // Order: every business DELETE before KC realm delete, registry DELETE last.
        org.mockito.InOrder inOrder = org.mockito.Mockito.inOrder(jdbc, realmService);
        // Junction tables fire first; we just confirm at least one biz DELETE
        // happens before the realm delete, then a registry DELETE last.
        inOrder.verify(jdbc, org.mockito.Mockito.atLeastOnce()).update(
                org.mockito.ArgumentMatchers.contains("core_rbac_role_dept"),
                org.mockito.ArgumentMatchers.<Object[]>any());
        inOrder.verify(realmService).deleteRealm("acme");
        inOrder.verify(jdbc).update(
                org.mockito.ArgumentMatchers.contains("DELETE FROM core_tenant"),
                org.mockito.ArgumentMatchers.<Object[]>any());
    }

    // ─── suspend / resume ────────────────────────────────────────────

    @Test
    void suspend_happyPath_disablesRealmAndFlipsStatus() {
        when(tenantMapper.selectById("id-acme")).thenReturn(row("id-acme", "acme"));

        service.suspend("id-acme");

        org.mockito.InOrder inOrder = org.mockito.Mockito.inOrder(realmService, tenantMapper, sessionTermination);
        inOrder.verify(realmService).disableRealm("acme");
        @SuppressWarnings("unchecked")
        ArgumentCaptor<UpdateWrapper<TenantEntity>> cap = ArgumentCaptor.forClass(UpdateWrapper.class);
        inOrder.verify(tenantMapper).update(org.mockito.ArgumentMatchers.isNull(), cap.capture());
        // status=0, mark stays 1 (distinct from softDelete which sets mark=0).
        assertThat(cap.getValue().getSqlSet()).contains("status=");
        assertThat(cap.getValue().getSqlSet()).doesNotContain("mark=");
        // Existing sessions of the tenant are terminated NOW (tenant-wide kick + KC
        // logout-all) — realm-disable alone only blocks new logins, not in-flight
        // access tokens. After the disable: before it, a new session could still open.
        inOrder.verify(sessionTermination).terminateTenant("acme");
    }

    @Test
    void suspend_realmDisableFails_nothingElseHappens() {
        when(tenantMapper.selectById("id-acme")).thenReturn(row("id-acme", "acme"));
        org.mockito.Mockito.doThrow(new IllegalStateException("KC down")).when(realmService).disableRealm("acme");

        assertThatThrownBy(() -> service.suspend("id-acme")).isInstanceOf(BusinessException.class);

        // Still active on both sides, so nobody is logged out either.
        verify(tenantMapper, never()).update(any(), any());
        verify(sessionTermination, never()).terminateTenant(any());
    }

    @Test
    void suspend_alreadySuspended_idempotentNoOp() {
        TenantEntity suspended = row("id-acme", "acme");
        suspended.setStatus(0);
        when(tenantMapper.selectById("id-acme")).thenReturn(suspended);

        service.suspend("id-acme");

        verify(realmService, never()).disableRealm(any());
        verify(tenantMapper, never()).update(any(), any());
        verify(sessionTermination, never()).terminateTenant(any());
    }

    @Test
    void suspend_builtIn_refused() {
        // Only 'system' is built-in/protected now; 'demo' suspends like any tenant.
        when(tenantMapper.selectById("id-sys")).thenReturn(row("id-sys", "system"));

        assertThatThrownBy(() -> service.suspend("id-sys"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Built-in tenant");
    }

    @Test
    void resume_happyPath_enablesRealmAndFlipsStatus() {
        TenantEntity suspended = row("id-acme", "acme");
        suspended.setStatus(0);
        when(tenantMapper.selectById("id-acme")).thenReturn(suspended);

        service.resume("id-acme");

        org.mockito.InOrder inOrder = org.mockito.Mockito.inOrder(realmService, tenantMapper);
        inOrder.verify(realmService).enableRealm("acme");
        @SuppressWarnings("unchecked")
        ArgumentCaptor<UpdateWrapper<TenantEntity>> cap = ArgumentCaptor.forClass(UpdateWrapper.class);
        inOrder.verify(tenantMapper).update(org.mockito.ArgumentMatchers.isNull(), cap.capture());
        assertThat(cap.getValue().getSqlSet()).contains("status=");
        assertThat(cap.getValue().getParamNameValuePairs().values()).contains(1);
        // The kick from the suspend stays — lifting it would revive old sessions.
        org.mockito.Mockito.verifyNoInteractions(sessionTermination);
    }

    @Test
    void resume_alreadyActive_idempotentNoOp() {
        when(tenantMapper.selectById("id-acme")).thenReturn(row("id-acme", "acme"));   // status=1

        service.resume("id-acme");

        verify(realmService, never()).enableRealm(any());
        verify(tenantMapper, never()).update(any(), any());
    }

    // ─── update ──────────────────────────────────────────────────────

    @Test
    void update_writesTheRow_thenPropagatesDisplayNameToKc() {
        when(tenantMapper.selectById("id-acme")).thenReturn(row("id-acme", "acme"));
        when(tenantMapper.update(any(), any())).thenReturn(1);
        TenantDto.UpdateRequest req = new TenantDto.UpdateRequest("Acme Inc.", "new@acme.example", null);

        service.update("id-acme", req);

        org.mockito.InOrder inOrder = org.mockito.Mockito.inOrder(realmService, tenantMapper);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<UpdateWrapper<TenantEntity>> cap = ArgumentCaptor.forClass(UpdateWrapper.class);
        inOrder.verify(tenantMapper).update(org.mockito.ArgumentMatchers.isNull(), cap.capture());
        inOrder.verify(realmService).updateDisplayName("acme", "Acme Inc.");
        String sql = cap.getValue().getSqlSet();
        assertThat(sql).contains("display_name=");
        assertThat(sql).contains("contact_email=");
        assertThat(cap.getValue().getParamNameValuePairs().values()).contains("Acme Inc.", "new@acme.example");
    }

    @Test
    void update_kcFails_propagates_soTheRowRollsBack() throws Exception {
        when(tenantMapper.selectById("id-acme")).thenReturn(row("id-acme", "acme"));
        when(tenantMapper.update(any(), any())).thenReturn(1);
        org.mockito.Mockito.doThrow(new KeycloakUserService.KeycloakOperationException("KC down"))
                .when(realmService).updateDisplayName(anyString(), anyString());

        assertThatThrownBy(() -> service.update("id-acme",
                new TenantDto.UpdateRequest("New Name", "x@y.example", null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Could not update realm");

        assertThat(TenantAdminService.class.getMethod("update", String.class, TenantDto.UpdateRequest.class)
                .isAnnotationPresent(org.springframework.transaction.annotation.Transactional.class)).isTrue();
    }

    private static final OffsetDateTime STORED = OffsetDateTime.parse("2026-01-01T00:00:00.123456Z");

    private static TenantDto.UpdateRequest rename(OffsetDateTime loaded) {
        return new TenantDto.UpdateRequest("Acme Inc.", "new@example.com", loaded);
    }

    @Test
    void update_onAnOutdatedForm_isRefused_andNothingHappens() {
        TenantEntity acme = row("id-acme", "acme");
        acme.setUpdateTime(STORED);
        when(tenantMapper.selectById("id-acme")).thenReturn(acme);

        assertThatThrownBy(() -> service.update("id-acme", rename(STORED.minusSeconds(1))))
                .hasMessage("error.common.concurrentEdit");

        verify(tenantMapper, never()).update(any(), any());
        org.mockito.Mockito.verifyNoInteractions(realmService, mailService);
    }

    @Test
    @SuppressWarnings("unchecked")
    void update_withTheLoadedVersion_orNone_writesTheRowItRead() {
        TenantEntity acme = row("id-acme", "acme");
        acme.setUpdateTime(STORED);
        when(tenantMapper.selectById("id-acme")).thenReturn(acme);
        when(tenantMapper.update(any(), any())).thenReturn(1);

        service.update("id-acme", rename(STORED));
        service.update("id-acme", rename(null));

        ArgumentCaptor<UpdateWrapper<TenantEntity>> written = ArgumentCaptor.forClass(UpdateWrapper.class);
        verify(tenantMapper, org.mockito.Mockito.times(2)).update(any(), written.capture());
        assertThat(written.getAllValues()).allSatisfy(w -> {
            assertThat(w.getSqlSegment()).contains("update_time =");
            assertThat(w.getParamNameValuePairs().values()).contains(STORED);
        });
    }

    @Test
    void update_thatLostARace_isRefused_beforeKeycloak() {
        when(tenantMapper.selectById("id-acme")).thenReturn(row("id-acme", "acme"));
        when(tenantMapper.update(any(), any())).thenReturn(0);

        assertThatThrownBy(() -> service.update("id-acme", rename(null))).hasMessage("error.common.concurrentEdit");

        org.mockito.Mockito.verifyNoInteractions(realmService);
    }

    // ─── list ────────────────────────────────────────────────────────

    @Test
    void list_returnsViewsMappedFromEntities() {
        TenantEntity e1 = row("id-1", "acme");
        TenantEntity e2 = row("id-2", "beta");
        Page<TenantEntity> page = new Page<>(1, 20);
        page.setRecords(List.of(e1, e2));
        page.setTotal(2L);
        when(tenantMapper.selectPage(any(Page.class), any(Wrapper.class))).thenReturn(page);

        var result = service.list(1, 20, null, null);

        assertThat(result.total()).isEqualTo(2);
        assertThat(result.records()).hasSize(2);
        assertThat(result.records().get(0).tenantCode()).isEqualTo("acme");
        assertThat(result.records().get(1).tenantCode()).isEqualTo("beta");
    }

    @Test
    @SuppressWarnings("unchecked")
    void list_statusFilter_addsStatusPredicate() {
        Page<TenantEntity> page = new Page<>(1, 20);
        page.setRecords(List.of());
        page.setTotal(0L);
        when(tenantMapper.selectPage(any(Page.class), any(Wrapper.class))).thenReturn(page);

        ArgumentCaptor<Wrapper<TenantEntity>> cap = ArgumentCaptor.forClass(Wrapper.class);

        // null status → no status predicate in the generated SQL
        service.list(1, 20, null, null);
        verify(tenantMapper).selectPage(any(Page.class), cap.capture());
        assertThat(cap.getValue().getTargetSql()).doesNotContain("status");

        // explicit status (0=suspended) → status predicate is added
        service.list(1, 20, null, 0);
        verify(tenantMapper, org.mockito.Mockito.times(2)).selectPage(any(Page.class), cap.capture());
        assertThat(cap.getValue().getTargetSql()).contains("status");
    }
}
