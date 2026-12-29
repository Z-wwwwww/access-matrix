package com.platform.system.rbac.service;

import com.platform.core.common.context.RequestContext;
import com.platform.core.infrastructure.cache.CacheInvalidator;
import com.platform.system.rbac.mapper.UserRoleMapper;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Names which RBAC caches each kind of write makes stale. {@link CacheInvalidator}
 * takes care of the timing (after commit) and of the other instances.
 *
 * <p>Called by:
 * <ul>
 *   <li>user-role link changes → {@link #evictUser(String)}</li>
 *   <li>role-permission link changes (or role status flip) → {@link #evictRole(String)}
 *       which fans out to every user that holds the role</li>
 *   <li>permission rename / delete → {@link #evictAll()}</li>
 * </ul>
 */
@Service
public class PermissionCacheService {

    private static final String CACHE_PERMS = "userPermissions";
    private static final String CACHE_MENU  = "userMenu";
    private static final String CACHE_SCOPE = "userDataScope";
    private static final String CACHE_DEPT_TREE = "deptTree";
    private static final String CACHE_DEPT_SUB  = "deptSubtree";

    private final CacheInvalidator invalidator;
    private final UserRoleMapper userRoleMapper;

    public PermissionCacheService(CacheInvalidator invalidator, UserRoleMapper userRoleMapper) {
        this.invalidator = invalidator;
        this.userRoleMapper = userRoleMapper;
    }

    public void evictUser(String userId) {
        invalidator.evict(List.of(userId), CACHE_PERMS, CACHE_MENU, CACHE_SCOPE);
    }

    /** The holders are looked up now, so call this while their links are still live. */
    public void evictRole(String roleId) {
        invalidator.evict(userRoleMapper.findUserIdsByRoleId(roleId, RequestContext.tenantIdOrDefault()),
                CACHE_PERMS, CACHE_MENU, CACHE_SCOPE);
    }

    /** Dept tree change → evict whole-tenant tree, all subtrees, and every user's data-scope. */
    public void evictAllDepts() {
        invalidator.clear(CACHE_DEPT_TREE, CACHE_DEPT_SUB, CACHE_SCOPE);
    }

    /** Menu changes affect every user that holds any role linked to the menu. */
    public void evictAllMenus() {
        invalidator.clear(CACHE_MENU);
    }

    public void evictAll() {
        invalidator.clear(CACHE_PERMS, CACHE_MENU, CACHE_SCOPE, CACHE_DEPT_TREE, CACHE_DEPT_SUB);
    }
}
