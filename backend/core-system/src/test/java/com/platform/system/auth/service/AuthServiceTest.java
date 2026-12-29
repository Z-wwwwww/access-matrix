package com.platform.system.auth.service;

import com.platform.core.common.context.RequestContext;
import com.platform.core.common.error.BusinessException;
import com.platform.core.common.error.ErrorCode;
import com.platform.core.common.security.BuiltInRoles;
import com.platform.core.infrastructure.cache.CacheInvalidators;
import com.platform.core.infrastructure.config.properties.AppMailProperties;
import com.platform.core.infrastructure.mail.MailService;
import com.platform.core.infrastructure.security.AccountLockoutService;
import com.platform.core.infrastructure.security.ForceLogoutService;
import com.platform.core.infrastructure.security.JwtIssuer;
import com.platform.core.infrastructure.security.RefreshTokenStore;
import com.platform.system.auth.dto.TokenResponse;
import com.platform.system.auth.entity.UserEntity;
import com.platform.system.auth.mapper.UserMapper;
import com.platform.system.rbac.entity.RoleEntity;
import com.platform.system.rbac.mapper.RoleMapper;
import com.platform.system.rbac.service.BuiltInRoleLookup;
import com.platform.system.rbac.service.PermissionQueryService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Locale;
import java.util.Set;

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
 * Pins the break-glass self-alert behavior in {@link AuthService#login}.
 *
 * <p>The login path itself is exercised end-to-end in
 * {@code OidcJitProvisioningIT} and the password-mode IT suite; this
 * file focuses on the specific branch we just added: a successful login
 * under {@code mode=oidc} fires a notification email to the user themselves,
 * and only under those conditions.
 *
 * <p>The success-and-failure permutations we pin:
 * <ul>
 *   <li>OIDC mode + super-admin + has email → alert fires</li>
 *   <li>OIDC mode + super-admin + no email → no alert, no exception</li>
 *   <li>OIDC mode + non-super-admin without a Keycloak link → alert STILL
 *       fires; with a link the login itself is refused</li>
 *   <li>password / permit-all mode → no alert (regular login path)</li>
 *   <li>login failure (bad creds) → no alert (never reaches the line)</li>
 *   <li>mail.sendHtmlAsync throws → login still succeeds</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthServiceTest {

    @Mock UserMapper userMapper;
    @Mock PasswordEncoder encoder;
    @Mock JwtIssuer jwtIssuer;
    @Mock RefreshTokenStore refreshStore;
    @Mock AccountLockoutService lockoutService;
    @Mock LoginAuditService auditService;
    @Mock PermissionQueryService permissionQueryService;
    @Mock RoleMapper roleMapper;
    @Mock ForceLogoutService forceLogoutService;
    @Mock com.platform.system.platform.mapper.TenantMapper tenantMapper;
    @Mock MailService mailService;
    @Mock AppMailProperties mailProps;
    @Mock com.platform.core.infrastructure.audit.OpLogSink opLogSink;
    @Mock com.platform.core.infrastructure.security.ClientIpResolver clientIpResolver;

    private AuthService service;

    private HttpServletRequest req;

    @BeforeEach
    void setUp() {
        // The real lookup, so these tests run against the real break-glass rule.
        service = new AuthService(userMapper, encoder, jwtIssuer, refreshStore, lockoutService,
                auditService, permissionQueryService, roleMapper,
                new BuiltInRoleLookup(roleMapper, CacheInvalidators.local()),
                forceLogoutService, tenantMapper, mailService, mailProps, opLogSink, clientIpResolver);
        req = mock(HttpServletRequest.class);
        when(req.getHeader("User-Agent")).thenReturn("test-agent/1.0");
        when(req.getRemoteAddr()).thenReturn("10.0.0.1");
        when(clientIpResolver.resolve(org.mockito.ArgumentMatchers.any())).thenReturn("10.0.0.1");
        when(mailProps.fromName()).thenReturn("Access Matrix");
        when(mailProps.from()).thenReturn("noreply@example.com");
        when(mailProps.baseUrl()).thenReturn("https://app.example.com");
        // RequestContext.tenantId() is read by AuthService; set a synthetic one.
        RequestContext.set("demo", null, null, Locale.JAPAN, "test-trace");
        // Tenant-active guard (login/refresh): default to an ACTIVE tenant so the
        // success-path tests proceed. A suspended-tenant case stubs status=0.
        com.platform.system.platform.entity.TenantEntity activeTenant =
                new com.platform.system.platform.entity.TenantEntity();
        activeTenant.setStatus(1);
        when(tenantMapper.findActiveByCode(anyString())).thenReturn(activeTenant);
        // Stub the rest of the login dependencies so the success path completes.
        when(jwtIssuer.issue(any(), any(), any(), any(), any()))
                .thenReturn(new JwtIssuer.TokenIssue(
                        "test-access-token", "test-token-id",
                        java.time.Instant.now(),
                        java.time.Instant.now().plusSeconds(1800),
                        1800L));
        when(refreshStore.issue(any(), any())).thenReturn("test-refresh-token");
        when(permissionQueryService.loadUserPermissions(any())).thenReturn(Set.of());
        when(roleMapper.findRoleIdsByUserId(any(), any())).thenReturn(List.of());
        // The demo tenant's super-admin role. Super-admin tests additionally stub
        // findRoleIdsByUserId to return its id.
        RoleEntity demoSuperAdmin = new RoleEntity();
        demoSuperAdmin.setId(BuiltInRoles.SUPER_ADMIN_ID);
        when(roleMapper.selectOne(any())).thenReturn(demoSuperAdmin);
    }

    @AfterEach
    void clearContext() {
        RequestContext.clear();
    }

    private UserEntity successfulUserRow() {
        UserEntity u = new UserEntity();
        u.setId("ULID-USER-26");
        u.setTenantId("demo");
        u.setUsername("demo-admin");
        u.setEmail("demo-admin@example.com");
        u.setDisplayName("Demo Admin");
        u.setPasswordHash("$2a$12$fakehash");
        u.setStatus(1);
        return u;
    }

    private void stubLoginSuccess(UserEntity user) {
        when(userMapper.findByIdentifier("demo", "demo-admin")).thenReturn(user);
        when(lockoutService.remainingLockSeconds("demo", "demo-admin")).thenReturn(0L);
        when(encoder.matches("RightPassword", user.getPasswordHash())).thenReturn(true);
    }

    @Test
    void oidcMode_superAdminLoginSuccess_firesAlertToOwnEmail() {
        ReflectionTestUtils.setField(service, "securityMode", "oidc");
        UserEntity user = successfulUserRow();
        stubLoginSuccess(user);
        when(roleMapper.findRoleIdsByUserId("ULID-USER-26", "demo"))
                .thenReturn(List.of(BuiltInRoles.SUPER_ADMIN_ID));

        AuthService.LoginResult result = service.login("demo-admin", "RightPassword", req);

        // Login itself succeeded (token issued).
        org.assertj.core.api.Assertions.assertThat(result.tokens()).isNotNull();
        // Self-alert email dispatched to the user's OWN address.
        verify(mailService).sendHtmlAsync(
                eq("demo-admin@example.com"),
                any(Locale.class),
                eq("user-break-glass-used.subject"),
                any(Object[].class),
                eq("user-break-glass-used"),
                any());
    }

    @Test
    void oidcMode_superAdminLoginSuccess_butNoEmail_noAlertNoException() {
        ReflectionTestUtils.setField(service, "securityMode", "oidc");
        UserEntity user = successfulUserRow();
        user.setEmail(null);
        stubLoginSuccess(user);
        when(roleMapper.findRoleIdsByUserId(any(), any()))
                .thenReturn(List.of(BuiltInRoles.SUPER_ADMIN_ID));

        // Must not throw — operator may be deliberately logging in via
        // break-glass during an SMTP outage too.
        AuthService.LoginResult result = service.login("demo-admin", "RightPassword", req);

        org.assertj.core.api.Assertions.assertThat(result.tokens()).isNotNull();
        verify(mailService, never()).sendHtmlAsync(any(), any(), any(), any(Object[].class), any(), any());
    }

    @Test
    void oidcMode_nonSuperAdminLoginSuccess_stillFiresAlert() {
        // No Keycloak link: the SSO→password reverse migration. The password
        // login stays open for them, and they still get the alert.
        ReflectionTestUtils.setField(service, "securityMode", "oidc");
        UserEntity user = successfulUserRow();
        stubLoginSuccess(user);
        when(roleMapper.findRoleIdsByUserId(any(), any())).thenReturn(List.of());   // not super-admin

        service.login("demo-admin", "RightPassword", req);

        verify(mailService).sendHtmlAsync(
                eq("demo-admin@example.com"),
                any(Locale.class),
                eq("user-break-glass-used.subject"),
                any(Object[].class),
                eq("user-break-glass-used"),
                any());
    }

    @Test
    void passwordMode_loginSuccess_noAlert() {
        // In password mode /auth/login is the daily login path. Spamming
        // the user with an alert on every sign-in would train them to
        // ignore the warning.
        ReflectionTestUtils.setField(service, "securityMode", "password");
        UserEntity user = successfulUserRow();
        stubLoginSuccess(user);

        service.login("demo-admin", "RightPassword", req);

        verify(mailService, never()).sendHtmlAsync(any(), any(), any(), any(Object[].class), any(), any());
    }

    @Test
    void permitAllMode_loginSuccess_noAlert() {
        ReflectionTestUtils.setField(service, "securityMode", "permit-all");
        UserEntity user = successfulUserRow();
        stubLoginSuccess(user);

        service.login("demo-admin", "RightPassword", req);

        verify(mailService, never()).sendHtmlAsync(any(), any(), any(), any(Object[].class), any(), any());
    }

    @Test
    void mailServiceThrows_loginStillSucceeds() {
        ReflectionTestUtils.setField(service, "securityMode", "oidc");
        UserEntity user = successfulUserRow();
        stubLoginSuccess(user);
        when(roleMapper.findRoleIdsByUserId(any(), any()))
                .thenReturn(List.of(BuiltInRoles.SUPER_ADMIN_ID));
        org.mockito.Mockito.doThrow(new RuntimeException("SMTP down"))
                .when(mailService).sendHtmlAsync(anyString(), any(),
                        anyString(), any(Object[].class), anyString(), any());

        // Critical: a mail hiccup must not block login. Operator recovering
        // from an SSO outage doesn't need SMTP also taking down their
        // /auth/login.
        AuthService.LoginResult result = service.login("demo-admin", "RightPassword", req);

        org.assertj.core.api.Assertions.assertThat(result.tokens()).isNotNull();
    }

    @Test
    void login_suspendedTenant_rejected() {
        // Password-mode hardening: a suspended tenant blocks login even when the
        // user's own status is fine (the user-status check passes, the tenant
        // check then fails).
        ReflectionTestUtils.setField(service, "securityMode", "password");
        UserEntity user = successfulUserRow();
        stubLoginSuccess(user);
        com.platform.system.platform.entity.TenantEntity suspended =
                new com.platform.system.platform.entity.TenantEntity();
        suspended.setStatus(0);
        when(tenantMapper.findActiveByCode(anyString())).thenReturn(suspended);

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> service.login("demo-admin", "RightPassword", req))
                .isInstanceOf(com.platform.core.common.error.BusinessException.class)
                .hasMessageContaining("error.auth.tenantSuspended");
    }

    // ─── OIDC mode: a leftover local hash must not open a way past SSO ───

    @Test
    void oidcMode_linkedOrdinaryUser_isAnsweredLikeAWrongPassword() {
        ReflectionTestUtils.setField(service, "securityMode", "oidc");
        UserEntity user = successfulUserRow();
        user.setKeycloakId("kc-1");
        stubLoginSuccess(user);

        assertThatThrownBy(() -> service.login("demo-admin", "RightPassword", req))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.errorCode()).isEqualTo(ErrorCode.BAD_CREDENTIALS);
                    assertThat(e).hasMessage("Bad credentials");
                });

        verify(lockoutService).recordFailure("demo", "demo-admin");
        verify(auditService).record("demo", "ULID-USER-26", "demo-admin", "10.0.0.1", "test-agent/1.0", false, "sso-only");
        verify(refreshStore, never()).issue(any(), any());
    }

    @Test
    void oidcMode_linkedSuperAdmin_keepsBreakGlass() {
        ReflectionTestUtils.setField(service, "securityMode", "oidc");
        UserEntity user = successfulUserRow();
        user.setKeycloakId("kc-1");
        stubLoginSuccess(user);
        when(roleMapper.findRoleIdsByUserId("ULID-USER-26", "demo"))
                .thenReturn(List.of(BuiltInRoles.SUPER_ADMIN_ID));

        assertThat(service.login("demo-admin", "RightPassword", req).tokens()).isNotNull();
    }

    @Test
    void oidcMode_linkedPlatformAdmin_keepsBreakGlass() {
        // The system tenant has no SUPER_ADMIN role; its administrator is "ops".
        ReflectionTestUtils.setField(service, "securityMode", "oidc");
        when(roleMapper.selectOne(any())).thenReturn(null);
        RequestContext.set("system", null, null, Locale.JAPAN, "test-trace");
        UserEntity ops = successfulUserRow();
        ops.setTenantId("system");
        ops.setUsername("ops");
        ops.setKeycloakId("kc-ops");
        when(userMapper.findByIdentifier("system", "ops")).thenReturn(ops);
        when(encoder.matches("RightPassword", ops.getPasswordHash())).thenReturn(true);
        when(roleMapper.findRoleIdsByUserId("ULID-USER-26", "system"))
                .thenReturn(List.of(BuiltInRoles.PLATFORM_ADMIN_ID));

        assertThat(service.login("ops", "RightPassword", req).tokens()).isNotNull();
    }

    @Test
    void oidcMode_roleLookupFailsForTheAlert_stillAlertsAndLogsIn() {
        ReflectionTestUtils.setField(service, "securityMode", "oidc");
        stubLoginSuccess(successfulUserRow());   // no Keycloak link, so only the alert asks for the role
        when(roleMapper.selectOne(any())).thenThrow(new RuntimeException("DB blip"));

        assertThat(service.login("demo-admin", "RightPassword", req).tokens()).isNotNull();
        verify(mailService).sendHtmlAsync(eq("demo-admin@example.com"), any(), any(), any(Object[].class), any(), any());
    }

    @Test
    void passwordMode_linkedOrdinaryUser_logsInNormally() {
        // Rolled back from OIDC: the rows are still linked, SSO is gone.
        ReflectionTestUtils.setField(service, "securityMode", "jwt");
        UserEntity user = successfulUserRow();
        user.setKeycloakId("kc-1");
        stubLoginSuccess(user);

        assertThat(service.login("demo-admin", "RightPassword", req).tokens()).isNotNull();
    }

    // ─── refresh vs. the kick, which outlives re-enable / resume ─────────

    private void stubRefreshToken(long issuedAt) {
        when(refreshStore.rotate("rt")).thenReturn(java.util.Optional.of(
                new RefreshTokenStore.Holder("ULID-USER-26", "demo", issuedAt)));
        when(userMapper.findByIdAndTenant("ULID-USER-26", "demo")).thenReturn(successfulUserRow());
    }

    @Test
    void refresh_fromBeforeATenantSuspend_staysDeadAfterTheResume() {
        stubRefreshToken(1_000L);
        when(forceLogoutService.tenantKickOutAt("demo")).thenReturn(1_000L);

        assertThatThrownBy(() -> service.refresh("rt"))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
    }

    @Test
    void refresh_fromALoginAfterTheKick_worksWhileTheKickIsStillThere() {
        stubRefreshToken(1_001L);
        when(forceLogoutService.kickOutAt("ULID-USER-26")).thenReturn(1_000L);
        when(forceLogoutService.tenantKickOutAt("demo")).thenReturn(1_000L);

        assertThat(service.refresh("rt")).isNotNull();
    }

    // ─── refresh follows the same SSO-only rule as login ─────────────────

    private void stubRefreshOf(String tenantId, String keycloakId, String... roleIds) {
        UserEntity user = successfulUserRow();
        user.setTenantId(tenantId);
        user.setKeycloakId(keycloakId);
        when(refreshStore.rotate("rt")).thenReturn(java.util.Optional.of(
                new RefreshTokenStore.Holder("ULID-USER-26", tenantId, 1_000L)));
        when(userMapper.findByIdAndTenant("ULID-USER-26", tenantId)).thenReturn(user);
        when(roleMapper.findRoleIdsByUserId("ULID-USER-26", tenantId)).thenReturn(List.of(roleIds));
    }

    @Test
    void refresh_oidcMode_linkedOrdinaryUser_isAnsweredLikeAnInvalidToken() {
        ReflectionTestUtils.setField(service, "securityMode", "oidc");
        stubRefreshOf("demo", "kc-1", "SOME-CUSTOM-ROLE");

        assertThatThrownBy(() -> service.refresh("rt"))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.errorCode()).isEqualTo(ErrorCode.INVALID_TOKEN);
                    assertThat(e).hasMessage("Invalid refresh token");
                });
        verify(refreshStore, never()).issue(any(), any());
    }

    @Test
    void refresh_oidcMode_platformOperator_isRefusedToo() {
        ReflectionTestUtils.setField(service, "securityMode", "oidc");
        when(roleMapper.selectOne(any())).thenReturn(null);
        stubRefreshOf("system", "kc-op", BuiltInRoles.PLATFORM_OPERATOR_ID);

        assertThatThrownBy(() -> service.refresh("rt"))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.INVALID_TOKEN));
    }

    @Test
    void refresh_oidcMode_linkedSuperAdmin_continues() {
        ReflectionTestUtils.setField(service, "securityMode", "oidc");
        stubRefreshOf("demo", "kc-1", BuiltInRoles.SUPER_ADMIN_ID);

        assertThat(service.refresh("rt")).isNotNull();
    }

    @Test
    void refresh_oidcMode_linkedPlatformAdmin_continues() {
        ReflectionTestUtils.setField(service, "securityMode", "oidc");
        when(roleMapper.selectOne(any())).thenReturn(null);
        stubRefreshOf("system", "kc-ops", BuiltInRoles.PLATFORM_ADMIN_ID);

        assertThat(service.refresh("rt")).isNotNull();
    }

    @Test
    void refresh_oidcMode_userWithoutKeycloakLink_continues() {
        ReflectionTestUtils.setField(service, "securityMode", "oidc");
        stubRefreshOf("demo", null);

        assertThat(service.refresh("rt")).isNotNull();
    }

    @Test
    void refresh_passwordMode_linkedOrdinaryUser_continues() {
        ReflectionTestUtils.setField(service, "securityMode", "jwt");
        stubRefreshOf("demo", "kc-1");

        assertThat(service.refresh("rt")).isNotNull();
    }
}
