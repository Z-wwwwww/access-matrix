package com.platform.system.rbac.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.platform.core.infrastructure.persistence.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/** One department of a per-assignment CUSTOM data scope (see {@link UserRoleEntity#getDataScope()}). */
@Getter
@Setter
@TableName("core_rbac_user_role_dept")
public class UserRoleDeptEntity extends BaseEntity {

    @TableField("user_id")
    private String userId;

    @TableField("role_id")
    private String roleId;

    @TableField("dept_id")
    private String deptId;
}
