package com.platform.core.infrastructure.security.rbac;

/**
 * Loads a user's per-role data-scope grants from persistent storage.
 *
 * <p>Defined in infrastructure so the request-scoped {@code DataScopeResolver}
 * does not have to import from {@code core-system}. The implementation lives
 * in {@code core-system} and is wired by Spring at runtime — mirrors the
 * {@link UserPermissionsLookup} pattern from Stage 1.
 */
public interface UserDataScopeLookup {

    /**
     * @param userId the subject identifier
     * @return the user's grants; never null. {@link DataScopeGrants#empty(String)}
     *         if the user has no roles or all roles are disabled.
     */
    DataScopeGrants loadGrants(String userId);
}
