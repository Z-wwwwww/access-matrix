package com.platform.system.rbac.controller.admin;

import com.platform.system.rbac.dto.DeptAdminDto;
import com.platform.system.rbac.dto.DeptNode;
import com.platform.system.rbac.service.DeptAdminService;
import com.platform.system.rbac.service.DeptQueryService;
import com.platform.core.common.audit.OpLog;
import com.platform.core.common.context.RequestContext;
import com.platform.core.common.result.JsonResult;
import com.platform.core.common.security.RequiresPermission;
import com.platform.system.security.SystemPermissions;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/admin/dept")
public class DeptAdminController {

    private final DeptAdminService service;
    private final DeptQueryService queryService;

    public DeptAdminController(DeptAdminService service, DeptQueryService queryService) {
        this.service = service;
        this.queryService = queryService;
    }

    /** Management view: disabled departments included. Pickers use {@code GET /dept/tree} (enabled only). */
    @GetMapping("/tree")
    @RequiresPermission(SystemPermissions.DEPT_READ)
    public JsonResult<List<DeptNode>> tree() {
        return JsonResult.ok(queryService.loadTreeAnyStatus(RequestContext.tenantIdOrDefault()));
    }

    @PostMapping
    @RequiresPermission(SystemPermissions.DEPT_CREATE)
    @OpLog(module = "system", action = "dept.create", targetType = "dept")
    public JsonResult<String> create(@Valid @RequestBody DeptAdminDto.CreateRequest req) {
        return JsonResult.ok(service.create(req));
    }

    @PutMapping("/{id}")
    @RequiresPermission(SystemPermissions.DEPT_UPDATE)
    @OpLog(module = "system", action = "dept.update", targetType = "dept")
    public JsonResult<Void> update(@PathVariable String id,
                                   @Valid @RequestBody DeptAdminDto.UpdateRequest req,
                                   @RequestParam(defaultValue = "false") boolean force) {
        service.update(id, req, force);
        return JsonResult.ok();
    }

    @DeleteMapping("/{id}")
    @RequiresPermission(SystemPermissions.DEPT_DELETE)
    @OpLog(module = "system", action = "dept.delete", targetType = "dept")
    public JsonResult<Void> delete(@PathVariable String id,
                                   @RequestParam(defaultValue = "false") boolean force) {
        service.delete(id, force);
        return JsonResult.ok();
    }
}
