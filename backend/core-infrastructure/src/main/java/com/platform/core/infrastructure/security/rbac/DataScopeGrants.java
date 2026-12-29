package com.platform.core.infrastructure.security.rbac;

import com.platform.core.common.security.PermissionMatcher;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Everything a user's roles grant, kept as <b>pairs</b> of "which permissions"
 * and "over which rows" — one {@link Grant} per role assignment.
 *
 * <p>The pairing is the point. Merging the scopes of all roles up front loses
 * it: a user who may <em>read</em> everything (role A, ALL) and <em>delete</em>
 * only their own rows (role B, SELF) would come out as "ALL" for both, i.e.
 * able to delete everything. {@link #decisionFor} therefore unions only the
 * grants whose role actually carries the permission being exercised.
 */
public record DataScopeGrants(String userId, List<Grant> grants) {

    /** What one role assignment contributes. {@code permissions} may contain wildcards. */
    public record Grant(Set<String> permissions, boolean all, Set<String> deptIds, boolean self) {

        public Grant {
            permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
            deptIds = deptIds == null ? Set.of() : Set.copyOf(deptIds);
        }
    }

    public DataScopeGrants {
        grants = grants == null ? List.of() : List.copyOf(grants);
    }

    public static DataScopeGrants empty(String userId) {
        return new DataScopeGrants(userId, List.of());
    }

    /**
     * Row visibility for one permission: the union of the grants that carry it
     * (wildcard-aware). No matching grant → no access.
     */
    public DataScopeDecision decisionFor(String permission) {
        return union(grants.stream()
                .filter(g -> PermissionMatcher.matches(g.permissions(), permission))
                .toList());
    }

    /** Whether any grant carries this permission (wildcard-aware), whatever its scope. */
    public boolean holds(String permission) {
        return grants.stream().anyMatch(g -> PermissionMatcher.matches(g.permissions(), permission));
    }

    /** Union over every grant regardless of permission. For display only — never filter with it. */
    public DataScopeDecision overall() {
        return union(grants);
    }

    private DataScopeDecision union(List<Grant> matched) {
        Set<String> deptIds = new HashSet<>();
        boolean self = false;
        for (Grant g : matched) {
            if (g.all()) return DataScopeDecision.unrestricted(userId);
            deptIds.addAll(g.deptIds());
            self |= g.self();
        }
        return new DataScopeDecision(false, deptIds, self, userId);
    }
}
