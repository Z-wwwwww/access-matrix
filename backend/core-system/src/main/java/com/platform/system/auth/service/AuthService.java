package com.platform.system.auth.service;

import com.platform.core.common.time.AppTime;
import com.platform.system.auth.dto.TokenResponse;
import com.platform.system.auth.entity.UserEntity;
import com.platform.system.auth.mapper.UserMapper;
import com.platform.system.dict.builtin.TenantStatus;
import com.platform.system.platform.entity.TenantEntity;
import com.platform.system.platform.mapper.TenantMapper;
import com.platform.system.rbac.mapper.RoleMapper;
import com.platform.system.rbac.service.BuiltInRoleLookup;
import com.platform.system.rbac.service.PermissionQueryService;
import com.platform.core.common.context.RequestContext;
import com.platform.core.common.error.BusinessException;
import com.platform.core.common.error.ErrorCode;
import com.platform.core.common.security.PermissionMatcher;
import com.platform.core.infrastructure.audit.OpLogRecord;
import com.platform.core.infrastructure.audit.OpLogSink;
import com.platform.core.infrastructure.config.properties.AppMailProperties;
import com.platform.core.infrastructure.mail.MailService;
import com.platform.core.infrastructure.security.AccountLockoutService;
import com.platform.core.infrastructure.security.ForceLogoutService;
import com.platform.core.infrastructure.security.JwtIssuer;
import com.platform.core.infrastructure.security.RefreshTokenStore;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    // A pre-computed BCrypt hash to use during user-not-found "fake compare" — prevents timing leaks.
    private static final String DUMMY_BCRYPT =
            "$2a$12$abcdefghijklmnopqrstuu7K3jvA1nv/9p2eYJpZxRZ8ZeKbV.r4u";

    static final String COMPACT_MARKER = "__compact__";

    private final UserMapper userMapper;
    private final PasswordEncoder encoder;
    private final JwtIssuer jwtIssuer;
    private final RefreshTokenStore refreshStore;
    private final AccountLockoutService lockoutService;
    private final LoginAuditService auditService;
    private final PermissionQueryService permissionQueryService;
    private final RoleMapper roleMapper;
    private final BuiltInRoleLookup roleLookup;
    private final ForceLogoutService forceLogoutService;
    private final TenantMapper tenantMapper;
    private final MailService mailService;
    private final com.platform.core.infrastructure.security.ClientIpResolver clientIpResolver;
    private final AppMailProperties mailProps;
    /** Async best-effort audit sink — used to record break-glass logins (see {@link #recordBreakGlassUse}). */
    private final OpLogSink opLogSink;

    /**
     * Active security mode. Drives the break-glass alert below: a
     * successful /auth/login in OIDC mode means somebody used the
     * emergency credential, which is worth notifying the account owner
     * about. In jwt / permit-all mode this endpoint is the daily login
     * path, so the alert would just be spam.
     */
    @Value("${app.security.mode:permit-all}")
    private String securityMode;

    public AuthService(UserMapper userMapper, PasswordEncoder encoder, JwtIssuer jwtIssuer,
                       RefreshTokenStore refreshStore, AccountLockoutService lockoutService,
                       LoginAuditService auditService,
                       PermissionQueryService permissionQueryService,
                       RoleMapper roleMapper,
                       BuiltInRoleLookup roleLookup,
                       ForceLogoutService forceLogoutService,
                       TenantMapper tenantMapper,
                       MailService mailService,
                       AppMailProperties mailProps,
                       OpLogSink opLogSink,
                       com.platform.core.infrastructure.security.ClientIpResolver clientIpResolver) {
        this.userMapper = userMapper;
        this.encoder = encoder;
        this.jwtIssuer = jwtIssuer;
        this.refreshStore = refreshStore;
        this.lockoutService = lockoutService;
        this.auditService = auditService;
        this.permissionQueryService = permissionQueryService;
        this.roleMapper = roleMapper;
        this.roleLookup = roleLookup;
        this.forceLogoutService = forceLogoutService;
        this.tenantMapper = tenantMapper;
        this.mailService = mailService;
        this.mailProps = mailProps;
        this.opLogSink = opLogSink;
        this.clientIpResolver = clientIpResolver;
    }

    /**
     * Reject login/refresh into a suspended (or missing) tenant. The OIDC path is
     * already covered (disabling the KC realm blocks SSO + the tenant-wide kick
     * terminates existing tokens); this guards the password-mode path, which
     * otherwise only checks the user's status, not the tenant's.
     */
    private void assertTenantActive(String tenantId) {
        TenantEntity tenant = tenantMapper.findActiveByCode(tenantId);
        if (tenant == null || tenant.getStatus() == null
                || !tenant.getStatus().equals(TenantStatus.ACTIVE.code())) {
            throw new BusinessException(ErrorCode.ACCOUNT_DISABLED, "error.auth.tenantSuspended");
        }
    }

    public LoginResult login(String identifier, String password, HttpServletRequest req) {
        String clientIp = clientIpResolver.resolve(req);
        String userAgent = req.getHeader("User-Agent");
        // CoreRequestContextFilter has already resolved the tenant for this
        // pre-auth request from X-Tenant-Id (or filled in "demo"). We pass it
        // explicitly to findByIdentifier; the tenant interceptor scopes that
        // query to the same tenant. The separate core_tenant registry lookup
        // in assertTenantActive must NOT be scoped this way — see
        // TenantMapper.findActiveByCode (@InterceptorIgnore) for why.
        String tenantId = currentTenantOrDefault();

        UserEntity user = userMapper.findByIdentifier(tenantId, identifier);

        // Lockout is evaluated on the IDENTIFIER, BEFORE branching on existence.
        // The dummy-BCrypt compare below already equalises timing between the two
        // branches; the lockout state has to be equalised too, or it becomes the
        // oracle instead: with the check (and the recordFailure) reachable only
        // for a resolved user, a real username started answering ACCOUNT_LOCKED
        // after maxFailures attempts while a made-up one answered BAD_CREDENTIALS
        // forever — send maxFailures+1 wrong passwords per candidate and read off
        // which accounts exist. It also let existence-probing traffic bypass the
        // throttle that exists for exactly that.
        long remaining = lockoutService.remainingLockSeconds(tenantId, identifier);
        if (remaining > 0) {
            auditService.record(tenantId, user == null ? null : user.getId(), identifier,
                    clientIp, userAgent, false, "account-locked");
            throw new BusinessException(ErrorCode.ACCOUNT_LOCKED,
                    "Account locked. Try again in " + remaining + " seconds.");
        }

        if (user == null) {
            encoder.matches(password, DUMMY_BCRYPT); // timing-safe dummy compare
            lockoutService.recordFailure(tenantId, identifier);   // same budget as a real account
            auditService.record(tenantId, null, identifier, clientIp, userAgent, false, "user-not-found");
            throw new BusinessException(ErrorCode.BAD_CREDENTIALS, "Bad credentials");
        }

        // An SSO-only account gets exactly the wrong-password treatment, so nothing
        // tells the caller that the leftover password was right.
        String refusal = !encoder.matches(password, user.getPasswordHash()) ? "bad-credentials"
                : isSsoOnly(user) ? "sso-only" : null;
        if (refusal != null) {
            lockoutService.recordFailure(tenantId, identifier);
            auditService.record(tenantId, user.getId(), identifier, clientIp, userAgent, false, refusal);
            throw new BusinessException(ErrorCode.BAD_CREDENTIALS, "Bad credentials");
        }

        if (user.getStatus() == null || user.getStatus() != 1) {
            auditService.record(tenantId, user.getId(), identifier, clientIp, userAgent, false, "account-disabled");
            throw new BusinessException(ErrorCode.ACCOUNT_DISABLED, "Account is disabled");
        }
        // A disabled user must not log in; neither must any user of a suspended tenant.
        assertTenantActive(tenantId);

        lockoutService.reset(tenantId, identifier);
        TokenResponse tokens = issueTokens(user);
        auditService.record(tenantId, user.getId(), identifier, clientIp, userAgent, true, null);

        // Break-glass alert: when /auth/login succeeds in OIDC mode, somebody
        // used the emergency credential. Notify the account owner asynchronously
        // so they can react if they didn't initiate it. Self-notification only —
        // not broader broadcasting — to keep the email volume sane and the
        // privacy surface small (a real "someone is breaking in" event needs
        // the alert at the email the attacker would not control: the owner's,
        // not all-super-admins).
        maybeFireBreakGlassAlert(user, clientIp, userAgent);

        return new LoginResult(user, tokens);
    }

    /**
     * In OIDC mode Keycloak owns the credential of every linked account, so a
     * local hash still on the row must not open a way past SSO. Exempt are the
     * break-glass holders and accounts without a Keycloak link (the SSO→password
     * reverse migration, see {@code PasswordResetController}).
     */
    private boolean isSsoOnly(UserEntity user) {
        return "oidc".equalsIgnoreCase(securityMode)
                && user.getKeycloakId() != null && !user.getKeycloakId().isBlank()
                && !roleLookup.mayHoldBreakGlass(user.getId(), user.getTenantId());
    }

    /**
     * Fire-and-forget alert email to the user themselves when /auth/login
     * succeeded under OIDC mode (= break-glass was used). Best-effort:
     * mail failure must NOT roll back the successful login — the operator
     * is trying to recover from a SSO outage, the LAST thing they need is
     * for SMTP to also be down + cascade into "you can't log in".
     */
    private void maybeFireBreakGlassAlert(UserEntity user, String clientIp, String userAgent) {
        try {
            if (!"oidc".equalsIgnoreCase(securityMode)) {
                return;   // password / permit-all: /auth/login is the daily path
            }
            // Break-glass confirmed: a successful /auth/login under OIDC means SSO was
            // bypassed with the emergency credential. Record a queryable audit row so the
            // platform security dashboard can surface it. Done before the email-null guard
            // below so even an emailless account is still audited.
            recordBreakGlassUse(user, clientIp, userAgent);
            if (user.getEmail() == null || user.getEmail().isBlank()) {
                log.warn("[break-glass] user {} (tenant {}) used break-glass but has no email — alert skipped",
                        user.getId(), user.getTenantId());
                return;
            }
            // A linked account without break-glass rights was refused in login()
            // (isSsoOnly), so anyone else here has no Keycloak link — expected
            // only after the SSO→password reverse migration. Log it AND still
            // alert the user so they can rotate.
            boolean breakGlassHolder;
            try {
                breakGlassHolder = roleLookup.mayHoldBreakGlass(user.getId(), user.getTenantId());
            } catch (Exception e) {
                log.warn("[break-glass] role lookup failed for {} ({}), assuming non-super-admin",
                        user.getId(), e.toString());
                breakGlassHolder = false;
            }
            if (!breakGlassHolder) {
                log.error("[break-glass] NON-SUPER-ADMIN user {} (tenant {}, username {}) successfully used "
                                + "/auth/login in OIDC mode — expected only after the SSO->password reverse migration",
                        user.getId(), user.getTenantId(), user.getUsername());
                // Still notify them — if their hash was set without their
                // knowledge, the alert is even more important.
            }

            Map<String, Object> model = new HashMap<>();
            model.put("appName",      mailProps.fromName());
            model.put("username",     user.getUsername());
            model.put("displayName",  user.getDisplayName() == null ? user.getUsername() : user.getDisplayName());
            model.put("tenantId",     user.getTenantId());
            model.put("supportEmail", mailProps.from());
            model.put("loginAt",      OffsetDateTime.now(AppTime.zone()).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            model.put("clientIp",     clientIp == null || clientIp.isBlank() ? "unknown" : clientIp);
            model.put("userAgent",    userAgent == null || userAgent.isBlank() ? "unknown" : userAgent);
            model.put("rotateUrl",    mailProps.baseUrl() + "/");   // SPA → user menu → Break-glass
            Object[] subjectArgs = new Object[] { "[" + mailProps.fromName() + "]" };

            // Recipient locale: take the user's request locale from
            // RequestContext (set by CoreRequestContextFilter from
            // Accept-Language). Fall back to JP if absent — matches the
            // rest of the app's MailService defaults.
            Locale loc = RequestContext.locale();
            if (loc == null) loc = Locale.JAPAN;

            mailService.sendHtmlAsync(user.getEmail(), loc,
                    "user-break-glass-used.subject", subjectArgs,
                    "user-break-glass-used", model);

            log.info("[break-glass] alert email dispatched to {} for user {} (tenant {})",
                    user.getEmail(), user.getId(), user.getTenantId());
        } catch (Exception e) {
            // Best-effort: NEVER let a mail hiccup block the recovery flow.
            log.warn("[break-glass] could not dispatch alert email for user {} ({}): {}",
                    user.getId(), user.getTenantId(), e.toString());
        }
    }

    /**
     * Record a break-glass login to {@code core_oplog} ({@code system /
     * auth.breakGlass}) so the platform security dashboard can count and list
     * "SSO bypassed" events. Best-effort: the sink is already {@code @Async} and
     * swallows its own errors, but we also guard here so a misconfigured sink can
     * never break the emergency login the operator is relying on. Fields are set
     * explicitly (not from RequestContext) since this runs pre-auth and the sink
     * persists on a separate thread.
     */
    private void recordBreakGlassUse(UserEntity user, String clientIp, String userAgent) {
        try {
            opLogSink.record(new OpLogRecord(
                    user.getTenantId(), user.getId(), user.getUsername(),
                    "system", "auth.breakGlass", "user", user.getId(),
                    "/auth/login", "POST", clientIp, userAgent, null,
                    true, null, null, 0));
        } catch (Exception e) {
            log.warn("[break-glass] could not record audit oplog for user {} ({}): {}",
                    user.getId(), user.getTenantId(), e.toString());
        }
    }

    public TokenResponse refresh(String refreshToken) {
        RefreshTokenStore.Holder holder = refreshStore.rotate(refreshToken)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_TOKEN, "Invalid refresh token"));
        String userId = holder.userId();
        if (userId == null || userId.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_TOKEN, "Invalid refresh token");
        }
        // Force-logout cuts off /auth/refresh too — otherwise a kicked-out user
        // could ride their old refresh token to a fresh access token. A legacy
        // entry without issuedAt is treated as "issued before any conceivable
        // kick" so it always loses to a non-zero kickOutAt. The tenant-wide kick
        // counts too: assertTenantActive below stops refusing once the tenant is
        // resumed, and a session from before the suspend must stay dead then.
        long kickAt = Math.max(forceLogoutService.kickOutAt(userId),
                forceLogoutService.tenantKickOutAt(holder.tenantId()));
        if (kickAt > 0 && holder.issuedAtEpochSec() <= kickAt) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "Session terminated by administrator");
        }
        // Resolve the user under the tenant baked into the refresh token, not
        // whatever X-Tenant-Id the refresh request happens to carry — otherwise
        // a missing/mismatched header would silently invalidate a legitimate
        // (already-rotated) token under the MyBatis-Plus tenant interceptor.
        //
        // Passing holder.tenantId() to findByIdAndTenant is NOT enough on its own:
        // MyBatis-Plus rewrites ALL SQL, hand-written @Select included (that is why
        // PasswordResetTokenMapper / UserInviteMapper / TenantMapper carry
        // @InterceptorIgnore), so the lookup also gets
        // `AND tenant_id = <RequestContext.tenantId()>` — the header — appended, and
        // two disagreeing predicates match nothing. rotate() has already GETDEL'd the
        // token by this point, so the user is logged out for good: exactly the failure
        // the comment above says it prevents. The permission / role loads inside
        // issueTokens are scoped the same way and would otherwise mint a token with an
        // empty scope claim. Re-establish the context on the token's tenant for the
        // rest of the method, then restore (same shape as
        // DynamicJobScheduler.loadEnabled).
        RequestContext caller = RequestContext.current();
        RequestContext.set(holder.tenantId(),
                caller == null ? null : caller.getUserId(),
                caller == null ? null : caller.getUsername(),
                caller == null ? null : caller.getLocale(),
                caller == null ? null : caller.getTraceId());
        try {
            UserEntity user = userMapper.findByIdAndTenant(userId, holder.tenantId());
            if (user == null) {
                throw new BusinessException(ErrorCode.INVALID_TOKEN, "User not found");
            }
            // A session opened with a local password ends here once its account is SSO-only.
            if (isSsoOnly(user)) {
                throw new BusinessException(ErrorCode.INVALID_TOKEN, "Invalid refresh token");
            }
            if (user.getStatus() == null || user.getStatus() != 1) {
                throw new BusinessException(ErrorCode.ACCOUNT_DISABLED, "Account is disabled");
            }
            // Block refresh into a suspended tenant — otherwise a still-valid refresh
            // token would keep minting access tokens after the tenant was suspended.
            assertTenantActive(holder.tenantId());
            return issueTokens(user);
        } finally {
            if (caller == null) {
                RequestContext.clear();
            } else {
                RequestContext.set(caller.getTenantId(), caller.getUserId(), caller.getUsername(),
                        caller.getLocale(), caller.getTraceId());
            }
        }
    }

    public void logout(String refreshToken) {
        if (refreshToken != null) refreshStore.revoke(refreshToken);
    }

    public TokenResponse issueTokens(UserEntity user) {
        Set<String> perms = permissionQueryService.loadUserPermissions(user.getId());
        List<String> roleIds = roleMapper.findRoleIdsByUserId(user.getId(), user.getTenantId());
        String scopeClaim = chooseScopeClaim(perms);

        JwtIssuer.TokenIssue access = jwtIssuer.issue(
                user.getId(), user.getTenantId(), user.getUsername(), scopeClaim, roleIds);
        String refresh = refreshStore.issue(user.getId(), user.getTenantId());
        return TokenResponse.of(access.token(), refresh, access.expiresInSec());
    }

    /**
     * Encode the user's permissions into the JWT scope claim.
     *
     * <p>We deliberately never inline the actual permission codes:
     * <ul>
     *   <li>Super admin → {@code "*:*"} (zero permission lookup needed)</li>
     *   <li>Empty set  → {@code ""} (caller has no authorities)</li>
     *   <li>Anything else → {@link #COMPACT_MARKER}; resolver fetches via
     *       {@code UserPermissionsLookup} (Caffeine-cached)</li>
     * </ul>
     *
     * <p>Reason for going compact-only: inlining freezes the permission set
     * at token-issue time, so an admin's role/permission revoke can't take
     * effect until the JWT expires. The cached lookup path lets
     * {@code PermissionCacheService.evictRole} invalidate the next request.
     */
    static String chooseScopeClaim(Set<String> perms) {
        if (perms == null || perms.isEmpty()) return "";
        if (perms.contains(PermissionMatcher.SUPER)) return PermissionMatcher.SUPER;
        return COMPACT_MARKER;
    }

    public static List<String> parseJsonArray(String json) {
        if (json == null || json.isBlank()) return List.of();
        String trimmed = json.trim();
        if (trimmed.startsWith("[")) trimmed = trimmed.substring(1);
        if (trimmed.endsWith("]")) trimmed = trimmed.substring(0, trimmed.length() - 1);
        if (trimmed.isBlank()) return List.of();
        List<String> out = new ArrayList<>();
        for (String part : Arrays.asList(trimmed.split(","))) {
            String s = part.trim();
            if (s.startsWith("\"") && s.endsWith("\"") && s.length() >= 2) {
                s = s.substring(1, s.length() - 1);
            }
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }

    private static String currentTenantOrDefault() {
        String tid = RequestContext.tenantId();
        return (tid == null || tid.isBlank()) ? "demo" : tid;
    }


    public record LoginResult(UserEntity user, TokenResponse tokens) {}
}
