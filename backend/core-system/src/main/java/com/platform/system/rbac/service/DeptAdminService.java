package com.platform.system.rbac.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.platform.core.common.context.RequestContext;
import com.platform.core.common.dict.CommonStatus;
import com.platform.core.common.dict.DictEnum;
import com.platform.core.common.error.BusinessException;
import com.platform.core.common.error.ConcurrentEdit;
import com.platform.core.common.error.ErrorCode;
import com.platform.core.common.id.IdGenerator;
import com.platform.system.auth.entity.UserEntity;
import com.platform.system.auth.mapper.UserMapper;
import com.platform.system.rbac.dto.DeptAdminDto;
import com.platform.system.rbac.entity.DeptEntity;
import com.platform.system.rbac.entity.RoleDeptEntity;
import com.platform.system.rbac.entity.UserRoleDeptEntity;
import com.platform.system.rbac.mapper.DeptMapper;
import com.platform.system.rbac.mapper.RoleDeptMapper;
import com.platform.system.rbac.mapper.UserRoleDeptMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Objects;

@Service
public class DeptAdminService {

    private final DeptMapper deptMapper;
    private final RoleDeptMapper roleDeptMapper;
    private final UserRoleDeptMapper userRoleDeptMapper;
    private final UserMapper userMapper;
    private final PermissionCacheService cacheService;

    public DeptAdminService(DeptMapper deptMapper,
                            RoleDeptMapper roleDeptMapper,
                            UserRoleDeptMapper userRoleDeptMapper,
                            UserMapper userMapper,
                            PermissionCacheService cacheService) {
        this.deptMapper = deptMapper;
        this.roleDeptMapper = roleDeptMapper;
        this.userRoleDeptMapper = userRoleDeptMapper;
        this.userMapper = userMapper;
        this.cacheService = cacheService;
    }

    @Transactional
    public String create(DeptAdminDto.CreateRequest req) {
        Long dup = deptMapper.selectCount(new QueryWrapper<DeptEntity>().eq("mark", 1).eq("code", req.code()));
        if (dup != null && dup > 0) {
            throw new BusinessException(ErrorCode.BUSINESS_ERROR, "Department code already exists: " + req.code());
        }
        DeptEntity parent = null;
        if (req.parentId() != null && !req.parentId().isBlank()) {
            parent = require(req.parentId());
        }
        validateLeaderUserId(req.leaderUserId());
        DeptEntity d = new DeptEntity();
        d.setId(IdGenerator.ulid());
        d.setParentId(parent == null ? null : parent.getId());
        d.setCode(req.code());
        d.setName(req.name());
        d.setLevel(parent == null ? 1 : parent.getLevel() + 1);
        d.setPath(parent == null
                ? "/" + d.getId()
                : parent.getPath() + "/" + d.getId());
        d.setSortOrder(req.sortOrder() == null ? 0 : req.sortOrder());
        d.setLeaderUserId(blankToNull(req.leaderUserId()));
        Integer status = req.status() == null ? CommonStatus.ENABLED.code() : req.status();
        DictEnum.requireValid(CommonStatus.class, status, "status");
        d.setStatus(status);
        deptMapper.insert(d);
        cacheService.evictAllDepts();
        return d.getId();
    }

    @Transactional
    public void update(String id, DeptAdminDto.UpdateRequest req, boolean force) {
        DeptEntity d = require(id);
        ConcurrentEdit.requireUnchanged(req.updateTime(), d.getUpdateTime());
        // null = leave where it is, blank = move to the top level.
        String newParentId = blankToNull(req.parentId());
        if (req.parentId() != null && !Objects.equals(newParentId, d.getParentId())) {
            if (id.equals(newParentId)) {
                throw new BusinessException(ErrorCode.BUSINESS_ERROR, "A department cannot be its own parent");
            }
            // Disallow assigning the parent to one of the dept's own descendants — would create a cycle.
            // Must be the ANY-STATUS subtree: findSubtreeIds filters status=1, so a
            // *disabled* descendant was invisible here and passed the check, while
            // require() below happily accepts it (it only asserts mark=1). Verified
            // against the DB that this produced a real parent_id cycle (A→B→A) and a
            // path containing the dept's own id.
            for (String descendantId : deptMapper.findSubtreeIdsAnyStatus(
                    d.getPath(), RequestContext.tenantIdOrDefault())) {
                if (descendantId.equals(newParentId)) {
                    throw new BusinessException(ErrorCode.BUSINESS_ERROR,
                            "New parent is a descendant — would create a cycle");
                }
            }
            DeptEntity newParent = newParentId == null ? null : require(newParentId);
            String oldPath = d.getPath();
            int oldLevel = d.getLevel() == null ? 1 : d.getLevel();
            d.setParentId(newParentId);
            d.setLevel(newParent == null ? 1 : newParent.getLevel() + 1);
            d.setPath(newParent == null
                    ? "/" + d.getId()
                    : newParent.getPath() + "/" + d.getId());
            // Cascade to the descendants IN THE SAME TRANSACTION. path/level are derived
            // from the parent chain, so rewriting them only on the moved node leaves the
            // tree self-inconsistent: parent_id (what the admin UI renders) stays right
            // while path — what the data-scope resolution keys on — still describes the
            // old position. Verified against the DB that moving a dept with a child made
            // DEPT_AND_SUB for the moved node return only itself while the child remained
            // in the old ancestor's subtree. This used to be deferred to a "rebuild paths"
            // admin command that was never built.
            deptMapper.reRootDescendants(oldPath, oldPath.length(), d.getPath(),
                    d.getLevel() - oldLevel, RequestContext.tenantIdOrDefault());
        }
        if (req.name() != null) d.setName(req.name());
        if (req.sortOrder() != null) d.setSortOrder(req.sortOrder());
        if (req.leaderUserId() != null) {
            // Empty string is the front-end's "clear the leader" payload.
            String normalized = blankToNull(req.leaderUserId());
            validateLeaderUserId(normalized);
            d.setLeaderUserId(normalized);
        }
        if (req.status() != null) {
            DictEnum.requireValid(CommonStatus.class, req.status(), "status");
            // Disabling silently shrinks every SCOPE_CUSTOM role — and every
            // per-user role assignment with a custom scope — that references
            // this dept: findSubtreeIds filters status=1, so the dept's own rows
            // drop out of those roles' visible set with no signal anywhere (the
            // role-edit dept tree hides disabled depts, so the binding becomes
            // an invisible ghost). Same IN_USE + force handshake as delete so
            // the admin disables with eyes open.
            boolean disabling = req.status() == CommonStatus.DISABLED.code()
                    && d.getStatus() != null && d.getStatus() == CommonStatus.ENABLED.code();
            if (disabling && !force) {
                long roles = countNonNull(roleDeptMapper.selectCount(
                        new QueryWrapper<RoleDeptEntity>().eq("mark", 1).eq("dept_id", id)));
                long assignments = countNonNull(userRoleDeptMapper.countUsersByDeptId(
                        id, RequestContext.tenantIdOrDefault()));
                if (roles > 0 || assignments > 0) {
                    throw new BusinessException(ErrorCode.IN_USE,
                            "Department is set as custom data scope by " + roles + " role(s) and "
                                    + assignments + " user role assignment(s)",
                            java.util.Map.of("roles", roles, "assignments", assignments));
                }
            }
            d.setStatus(req.status());
        }
        ConcurrentEdit.requireApplied(deptMapper.updateById(d));
        cacheService.evictAllDepts();
    }

    @Transactional
    public void delete(String id, boolean force) {
        DeptEntity d = require(id);
        long children = countNonNull(deptMapper.selectCount(
                new QueryWrapper<DeptEntity>().eq("mark", 1).eq("parent_id", id)));
        long users = countNonNull(userMapper.selectCount(
                new QueryWrapper<UserEntity>().eq("mark", 1).eq("dept_id", id)));
        // role_dept 経由の参照（SCOPE_CUSTOM の role が ここを範囲に含めている件数）。
        // ここを数えないと、子も user もないが role に引用されている dept が無声で削除され、
        // 該当 role のデータ範囲が静かに狭まる事故になる。
        long roles = countNonNull(roleDeptMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<RoleDeptEntity>()
                        .eq("mark", 1).eq("dept_id", id)));
        // Same for users whose role assignment names this dept as its own custom scope.
        long assignments = countNonNull(userRoleDeptMapper.countUsersByDeptId(
                id, RequestContext.tenantIdOrDefault()));
        boolean inUse = children > 0 || users > 0 || roles > 0 || assignments > 0;
        if (inUse && !force) {
            // IN_USE — caller may retry with force=true to cascade-clean the subtree.
            // detail map ships structured counts so the frontend can format an i18n message.
            StringBuilder sb = new StringBuilder("Department in use: ");
            boolean first = true;
            if (children > 0) { sb.append(children).append(" sub-department(s)"); first = false; }
            if (users > 0) { if (!first) sb.append(", "); sb.append(users).append(" user(s) assigned"); first = false; }
            if (roles > 0) { if (!first) sb.append(", "); sb.append(roles).append(" role(s) referencing"); first = false; }
            if (assignments > 0) { if (!first) sb.append(", "); sb.append(assignments).append(" user role assignment(s) referencing"); }
            throw new BusinessException(ErrorCode.IN_USE, sb.toString(),
                    java.util.Map.of("children", children, "users", users, "roles", roles,
                            "assignments", assignments));
        }
        if (inUse) {
            // Subtree force-delete: soft-delete all descendant depts, null user.dept_id
            // for users in the subtree, and cascade role_dept / user_role_dept references.
            // ANY-STATUS subtree. This used to call findSubtreeIds, which filters
            // status=1 — but the IN_USE pre-check above counts children with no
            // status filter, so the two disagreed: a DISABLED child made the
            // pre-check demand force=true and then survived the cascade, left alive
            // (mark=1) with parent_id pointing at the just-soft-deleted parent, and
            // with its users' dept_id and its role_dept bindings untouched. Verified
            // against the DB. The old "empty → fall back to self" guard only caught
            // the case where the list was entirely empty, never a partial one.
            java.util.List<String> subtreeIds = deptMapper.findSubtreeIdsAnyStatus(
                    d.getPath(), RequestContext.tenantIdOrDefault());
            if (subtreeIds == null || subtreeIds.isEmpty()) {
                // Defensive: the row itself always matches its own path, so this is
                // unreachable unless the path column drifted.
                subtreeIds = java.util.List.of(id);
            }
            userMapper.update(null,
                    new UpdateWrapper<UserEntity>().in("dept_id", subtreeIds)
                            .set("dept_id", null).set("update_user", "system")
                            // A user form opened before this still holds the deleted department.
                            .set("update_time", OffsetDateTime.now()));
            roleDeptMapper.update(null,
                    new UpdateWrapper<RoleDeptEntity>().in("dept_id", subtreeIds).eq("mark", 1)
                            .set("mark", 0).set("update_user", "system"));
            userRoleDeptMapper.update(null,
                    new UpdateWrapper<UserRoleDeptEntity>().in("dept_id", subtreeIds).eq("mark", 1)
                            .set("mark", 0).set("update_user", "system"));
            deptMapper.update(null,
                    new UpdateWrapper<DeptEntity>().in("id", subtreeIds).eq("mark", 1)
                            .set("mark", 0).set("update_user", "system"));
        } else {
            // No dependencies — simple single-row soft delete + role_dept cascade.
            // 注意：mark は @TableLogic フィールド。BaseMapper.updateById は @TableLogic を
            //   SET 句から自動除外するので、setMark(0)+updateById では mark が変わらない。
            //   明示的に UpdateWrapper で set("mark", 0) する必要がある。
            deptMapper.update(null,
                    new UpdateWrapper<DeptEntity>().eq("id", id).eq("mark", 1)
                            .set("mark", 0).set("update_user", "system"));
            roleDeptMapper.update(null,
                    new UpdateWrapper<RoleDeptEntity>().eq("dept_id", id).eq("mark", 1)
                            .set("mark", 0).set("update_user", "system"));
        }
        cacheService.evictAllDepts();
    }

    private static long countNonNull(Long v) {
        return v == null ? 0L : v;
    }

    private DeptEntity require(String id) {
        DeptEntity d = deptMapper.selectById(id);
        if (d == null || d.getMark() == null || d.getMark() != 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Department not found: " + id);
        }
        return d;
    }

    /**
     * The leader_user_id is non-authorising metadata — see {@code DeptEntity}
     * javadoc. We still validate that the supplied id resolves to an active
     * user so the front-end's dropdown can't smuggle a typo in. Null / blank
     * means "no leader assigned" and is always accepted.
     *
     * <p>Tenant scoping: the MyBatis-Plus tenant interceptor rewrites
     * {@code selectById} to include {@code tenant_id = currentTenant}, so a
     * cross-tenant id is naturally rejected when the interceptor is enabled
     * (dev/prod). In local mode (interceptor off) cross-tenant ids slip
     * through, but local has only the {@code default} tenant anyway.
     */
    private void validateLeaderUserId(String leaderUserId) {
        if (leaderUserId == null || leaderUserId.isBlank()) return;
        UserEntity u = userMapper.selectById(leaderUserId);
        if (u == null || u.getMark() == null || u.getMark() != 1
                || u.getStatus() == null || u.getStatus() != 1) {
            throw new BusinessException(ErrorCode.BUSINESS_ERROR,
                    "Leader user id does not point to an active user: " + leaderUserId);
        }
    }

    /** "No value" in an id column is NULL: CHAR(26) would pad an empty string to 26 blanks. */
    private static String blankToNull(String id) {
        return (id == null || id.isBlank()) ? null : id.trim();
    }
}
