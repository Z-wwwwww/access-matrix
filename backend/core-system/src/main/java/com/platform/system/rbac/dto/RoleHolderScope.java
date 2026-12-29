package com.platform.system.rbac.dto;

import lombok.Data;

/** One distinct way a role is held: the per-user scope override (null = inherit) and the holder's department. */
@Data
public class RoleHolderScope {
    private Integer dataScope;
    private String deptId;
}
