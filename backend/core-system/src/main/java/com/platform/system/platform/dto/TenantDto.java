package com.platform.system.platform.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * DTO container for the platform tenant management API. All records are
 * kept here so platform-ops endpoints have a single source of truth for
 * request / response shape.
 */
public final class TenantDto {

    private TenantDto() {}

    /**
     * Aggregate counts for the platform tenant dashboard
     * ({@code GET /platform/tenants/stats}). Computed across ALL registry rows
     * (mark=1), the system/demo tenants included, so the KPI totals match
     * what the list shows. {@code monthly} is a dense 12-month window (current
     * month back 11), gaps filled with 0 — ready to plot.
     */
    public record Stats(
            long total,
            long active,
            long suspended,
            long newThisMonth,
            List<MonthlyCount> monthly
    ) {}

    /** One point on the "new tenants per month" trend. {@code month} is 'YYYY-MM'. */
    public record MonthlyCount(
            String month,
            long count
    ) {}

    /** Read shape returned by {@code GET /platform/tenants}. */
    public record View(
            String id,
            String tenantCode,
            String displayName,
            String contactEmail,
            Integer status,
            long userCount,
            OffsetDateTime createTime,
            OffsetDateTime updateTime
    ) {}

    /**
     * Create body. The {@code tenantCode} is what becomes both the
     * Keycloak realm name and the tenant_id on every business row;
     * once chosen it's effectively immutable (rename is not supported).
     *
     * <p>{@code adminUsername} is the username of the auto-provisioned
     * SUPER_ADMIN user. When blank, the server derives it from
     * {@code contactEmail}'s local-part (lowercased and sanitised to
     * {@code [a-z0-9_-]}, plus {@code -admin} when shorter than 3
     * characters); if that derivation yields an empty username, the server
     * falls back to {@code "admin"}.
     * Operators wanting a specific username can override here. Whatever
     * username lands, the user is created with {@code password_hash=NULL}
     * and receives an invite mail at {@code contactEmail}.
     */
    public record CreateRequest(
            @NotBlank
            @Pattern(regexp = "^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$",
                    message = "tenantCode must be a lowercase RFC1035 label")
            String tenantCode,

            @NotBlank @Size(max = 128) String displayName,

            @Email @Size(max = 255) String contactEmail,

            @Size(max = 64)
            @Pattern(regexp = "^[a-z0-9][a-z0-9_-]{2,63}$|^$",
                    message = "adminUsername must be 3-64 characters, lowercase alphanumeric / dash / underscore")
            String adminUsername
    ) {}

    /**
     * Patch body for the registry row. tenant_code stays immutable
     * (renaming it would require coordinated changes across Keycloak realm,
     * every business row's tenant_id, and external clients) — anything else
     * about the tenant is fair game from the platform-ops console.
     */
    public record UpdateRequest(
            @NotBlank @Size(max = 128) String displayName,
            @Email @Size(max = 255) String contactEmail,
            // The version the form was loaded with, null = not checked (ConcurrentEdit.requireUnchanged).
            OffsetDateTime updateTime
    ) {}

    /**
     * Request body for {@code DELETE /platform/tenants/{id}}. The
     * {@code confirmCode} must match the target tenant's
     * {@code tenant_code} exactly — backend re-validates so a curl-armed
     * operator can't slip a path-id past the frontend's typed gate.
     */
    public record HardDeleteRequest(
            @NotBlank @Size(max = 64) String confirmCode
    ) {}

    /**
     * Request body for {@code POST /platform/tenants/{id}/resend-invite}.
     * {@code email} is OPTIONAL: when blank, the invite is re-sent to the
     * admin's current address (use when the first email simply didn't arrive);
     * when provided, it CORRECTS the admin's email everywhere (core_auth_user +
     * Keycloak user + the tenant's contact email) before re-sending (use when
     * the first address was wrong).
     */
    public record ResendInviteRequest(
            @Email @Size(max = 255) String email
    ) {}

    /**
     * Request body for {@code POST /platform/tenants/{id}/support-session}.
     * A non-blank {@code reason} is mandatory — it's the primary audit
     * justification and lands in {@code core_oplog.request_body} via the
     * {@code @OpLog} aspect.
     */
    public record SupportSessionRequest(
            @NotBlank @Size(max = 255) String reason
    ) {}

    /**
     * Request body for {@code POST /platform/tenants/support-session/terminate}.
     * The client sends the active session's id (from the JWT act claim / the
     * support-session response) when the operator exits, so the backend can mark
     * the {@code core_support_session} row ended.
     */
    public record TerminateSupportRequest(
            @NotBlank @Size(max = 64) String sessionId
    ) {}

    /**
     * Response shape from starting a support session. The frontend stashes
     * {@code token} as its active Bearer (saving the prior ops token for
     * restoration on terminate) and renders the countdown / banner from
     * {@code expiresAt} / {@code expiresInSec}.
     */
    public record SupportSessionResponse(
            String token,
            String sessionId,
            String tenantCode,
            String displayName,
            String expiresAt,
            long expiresInSec
    ) {}
}
