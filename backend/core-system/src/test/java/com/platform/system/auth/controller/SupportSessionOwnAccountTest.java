package com.platform.system.auth.controller;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.OctetSequenceKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.platform.core.common.error.BusinessException;
import com.platform.core.common.error.ErrorCode;
import com.platform.core.common.security.BuiltInRoles;
import com.platform.core.infrastructure.config.properties.AppSecurityProperties;
import com.platform.core.infrastructure.security.JwtIssuer;
import com.platform.core.infrastructure.security.OidcUserResolver;
import com.platform.core.infrastructure.security.PasswordPolicyService;
import com.platform.core.infrastructure.web.CoreRequestContextFilter;
import com.platform.system.auth.entity.UserEntity;
import com.platform.system.auth.mapper.UserMapper;
import com.platform.system.rbac.dto.UserDto;
import com.platform.system.rbac.mapper.RoleMapper;
import com.platform.system.rbac.service.BuiltInRoleLookup;
import com.platform.system.rbac.service.PermissionQueryService;
import com.platform.system.rbac.service.UserAdminService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * A support-session token carries the tenant administrator's user id, so "change my own
 * password / profile" would change the administrator's and outlive the session. Runs real
 * tokens (signed by {@link JwtIssuer}) through the real filter, so the claim that is written
 * is the claim that is read.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SupportSessionOwnAccountTest {

    private static final String ADMIN = "ULID-TENANT-ADMIN";
    private static final byte[] SECRET =
            "unit-test-only-hs256-key-0123456789".getBytes(StandardCharsets.UTF_8);

    @Mock UserMapper userMapper;
    @Mock RoleMapper roleMapper;
    @Mock BuiltInRoleLookup roleLookup;
    @Mock PasswordEncoder encoder;
    @Mock PasswordPolicyService passwordPolicy;
    @Mock PermissionQueryService permissionQueryService;
    @Mock UserAdminService userAdminService;
    @Mock ObjectProvider<OidcUserResolver> noOidc;

    private JwtIssuer issuer;
    private CoreRequestContextFilter filter;
    private BreakGlassController breakGlass;
    private UserController user;

    @BeforeEach
    void setUp() {
        issuer = new JwtIssuer(
                new NimbusJwtEncoder(new ImmutableJWKSet<>(
                        new JWKSet(new OctetSequenceKey.Builder(SECRET).build()))),
                new AppSecurityProperties("jwt", null, null, null, null, null));
        filter = new CoreRequestContextFilter(noOidc, NimbusJwtDecoder
                .withSecretKey(new SecretKeySpec(SECRET, "HmacSHA256"))
                .macAlgorithm(MacAlgorithm.HS256).build());
        breakGlass = new BreakGlassController(userMapper, roleLookup, encoder, passwordPolicy);
        user = new UserController(userMapper, roleMapper, permissionQueryService, userAdminService);

        when(roleLookup.mayHoldBreakGlass(ADMIN, "acme")).thenReturn(true);
    }

    private String supportToken(Map<String, Object> act) {
        return issuer.issueSupportSession(ADMIN, "acme", "[support] ops", "tenant:*",
                List.of(BuiltInRoles.SUPER_ADMIN_ID), act, Duration.ofMinutes(30)).token();
    }

    private String supportToken() {
        return supportToken(Map.of("sub", "ULID-OPS", "tid", "system", "username", "ops"));
    }

    private String adminToken() {
        return issuer.issue(ADMIN, "acme", "admin", "*:*", List.of(BuiltInRoles.SUPER_ADMIN_ID)).token();
    }

    private void as(String token, Runnable call) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", "Bearer " + token);
        filter.doFilter(req, new MockHttpServletResponse(), (rq, rs) -> call.run());
    }

    private void setBreakGlassPassword() {
        breakGlass.setBreakGlassPassword(new BreakGlassController.SetBreakGlassRequest("NewBreakGlass!23"));
    }

    private void changeEmail() {
        user.updateMyProfile(new UserDto.ProfileUpdateRequest("ops@platform.example", null));
    }

    private void assertRefused(Runnable call) {
        assertThatThrownBy(() -> as(supportToken(), call))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.FORBIDDEN))
                .hasMessage("error.auth.supportSessionForbidden");
    }

    @Test
    void supportSession_cannotSetTheAdminsBreakGlassPassword() {
        assertRefused(this::setBreakGlassPassword);
        verify(userMapper, never()).update(any(), any());
        verifyNoInteractions(passwordPolicy, encoder);
    }

    @Test
    void supportSession_cannotChangeTheAdminsProfile() {
        assertRefused(this::changeEmail);
        verifyNoInteractions(userAdminService);
    }

    @Test
    void supportSession_keepsItsOtherAccess() throws Exception {
        UserEntity admin = new UserEntity();
        admin.setPasswordHash("$2a$12$existinghash");
        when(userMapper.selectById(ADMIN)).thenReturn(admin);

        as(supportToken(), () -> assertThat(breakGlass.status().data()).containsEntry("configured", true));
    }

    @Test
    void theAdministrator_changesBoth() throws Exception {
        as(adminToken(), this::setBreakGlassPassword);
        as(adminToken(), this::changeEmail);

        verify(userMapper).update(any(), any());
        verify(userAdminService).updateOwnProfile(any());
    }

    @Test
    void anEmptyActClaim_isNotASupportSession() throws Exception {
        as(supportToken(Map.of()), this::changeEmail);

        verify(userAdminService).updateOwnProfile(any());
    }
}
