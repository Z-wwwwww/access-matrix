package com.platform.system.auth.controller;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.platform.core.common.audit.OpLog;
import com.platform.core.common.context.RequestContext;
import com.platform.core.common.error.BusinessException;
import com.platform.core.common.error.ErrorCode;
import com.platform.core.common.result.JsonResult;
import com.platform.system.rbac.service.BuiltInRoleLookup;
import com.platform.core.common.security.RequiresPermission;
import com.platform.core.infrastructure.security.PasswordPolicyService;
import com.platform.system.auth.entity.UserEntity;
import com.platform.system.auth.mapper.UserMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * Self-service break-glass credential management for the tenant super admin and the Platform Admin.
 *
 * <h3>What is the break-glass password?</h3>
 * <p>In OIDC mode, regular users authenticate via Keycloak — their daily
 * password lives in KC and we never store it locally. But if Keycloak
 * becomes unavailable, the system needs <em>some</em> way for an
 * administrator to log in and intervene. {@code core_auth_user.password_hash}
 * still exists for exactly this purpose, and {@code DualModeJwtDecoder}
 * still accepts HS256 tokens signed by the legacy {@code /auth/login}
 * path that validates against that hash.
 *
 * <p>This is the "break-glass" credential — a separate, independently-
 * managed password used <em>only</em> when SSO is unreachable. It is
 * different from the user's daily SSO password (which lives in
 * Keycloak); they are not synced and they should NOT be the same.
 *
 * <h3>Who gets one</h3>
 * {@link BuiltInRoleLookup#mayHoldBreakGlass}: the tenant's super admin, and
 * the Platform Admin ({@code ops}) of the {@code system} tenant. Platform
 * Operators do not. The {@code OidcJitUserService} bind path preserves the
 * holders' {@code password_hash} during SSO migration; for everyone else the
 * hash is cleared on first SSO login, {@code AuthService} refuses the password
 * login, and this controller refuses to set one.
 *
 * <h3>Endpoints</h3>
 * <ul>
 *   <li>{@code GET /me/break-glass-password/status} — read whether the
 *       caller currently has a configured break-glass password. Used by
 *       the UI to render "you have one / you don't" + a rotate-now CTA.</li>
 *   <li>{@code POST /me/break-glass-password} — set a new break-glass
 *       password for the caller. Subject to {@link PasswordPolicyService}
 *       (length, complexity, HIBP-pwned check) just like a regular
 *       password. Audit-logged via {@code @OpLog} so a compromised admin
 *       session can't silently rotate the credential without a trace.</li>
 * </ul>
 *
 * <h3>Why no "change someone else's break-glass password"</h3>
 * Self-service only — admin A cannot set admin B's break-glass password
 * via this endpoint. If admin B forgot theirs and SSO is reachable, they
 * can call this endpoint themselves. If SSO is down AND they forgot,
 * the operator must use a SQL UPDATE as last resort (documented in
 * docs/break-glass.md). Centralising on self-service keeps the
 * audit trail clean (the row's {@code update_user} is always the same
 * person as the {@code user_id}).
 */
@RestController
@RequestMapping("/me/break-glass-password")
public class BreakGlassController {

    private static final Logger log = LoggerFactory.getLogger(BreakGlassController.class);

    private final UserMapper userMapper;
    private final BuiltInRoleLookup roleLookup;
    private final PasswordEncoder encoder;
    private final PasswordPolicyService passwordPolicy;

    public BreakGlassController(UserMapper userMapper,
                                BuiltInRoleLookup roleLookup,
                                PasswordEncoder encoder,
                                PasswordPolicyService passwordPolicy) {
        this.userMapper = userMapper;
        this.roleLookup = roleLookup;
        this.encoder = encoder;
        this.passwordPolicy = passwordPolicy;
    }

    /**
     * Whether the caller has a break-glass password configured. Used by
     * the dialog to show "Configured" vs "Not configured" + a CTA. No
     * sensitive data returned (never the hash itself, never a timestamp
     * an attacker could correlate with leaked credentials).
     */
    @GetMapping("/status")
    @RequiresPermission("*:*")
    public JsonResult<Map<String, Object>> status() {
        String userId = requireBreakGlassHolder();
        UserEntity row = userMapper.selectById(userId);
        boolean configured = row != null
                && row.getPasswordHash() != null
                && !row.getPasswordHash().isBlank();
        return JsonResult.ok(Map.of(
                "configured", configured
        ));
    }

    /**
     * Set / rotate the caller's break-glass password. The permission alone does
     * not decide: Platform Operators hold {@code *:*} too, the role check in
     * {@link #requireBreakGlassHolder} keeps them out.
     */
    @PostMapping
    @RequiresPermission("*:*")
    @OpLog(module = "system", action = "auth.breakGlassSet", targetType = "user")
    public JsonResult<Void> setBreakGlassPassword(@Valid @RequestBody SetBreakGlassRequest req) {
        RequestContext.refuseSupportSession();
        String userId = requireBreakGlassHolder();
        String tenantId = RequestContext.tenantIdOrDefault();

        // Same policy gate as every other password write. HIBP is on by
        // default (see application.yml app.security.password-policy.hibp-enabled);
        // an admin reusing a common password gets a 400 before we hash.
        passwordPolicy.validate(req.password());

        String hash = encoder.encode(req.password());
        userMapper.update(null,
                new UpdateWrapper<UserEntity>()
                        .eq("id", userId)
                        .eq("tenant_id", tenantId)
                        .set("password_hash", hash)
                        .set("update_user", "self-break-glass-set")
                        .set("update_time", OffsetDateTime.now()));

        log.info("[break-glass] {} (tenant {}) rotated their break-glass password",
                userId, tenantId);
        return JsonResult.ok();
    }

    /**
     * The current user's id if they may hold a break-glass password, otherwise throws.
     */
    private String requireBreakGlassHolder() {
        String userId = RequestContext.userId();
        if (userId == null || userId.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "Not authenticated");
        }
        String tenantId = RequestContext.tenantIdOrDefault();
        boolean holder;
        try {
            holder = roleLookup.mayHoldBreakGlass(userId, tenantId);
        } catch (Exception e) {
            // Conservative: break-glass is security-sensitive enough that a
            // failed check should refuse, not allow. Opposite default of the
            // OidcJitUserService check, which protects EXISTING holders from
            // accidental hash clearing — here we're guarding a write, not
            // preserving state.
            log.warn("[break-glass] role-lookup failed for {} ({}) — refusing", userId, e.toString());
            throw new BusinessException(ErrorCode.FORBIDDEN,
                    "Could not verify the break-glass role; refusing for safety");
        }
        if (!holder) {
            throw new BusinessException(ErrorCode.FORBIDDEN,
                    "Break-glass credentials are only available to the tenant super-admin and the platform admin. "
                            + "Regular users authenticate exclusively via SSO; when SSO is down, please wait.");
        }
        return userId;
    }

    public record SetBreakGlassRequest(
            @NotBlank @Size(min = 8, max = 128) String password) {}
}
