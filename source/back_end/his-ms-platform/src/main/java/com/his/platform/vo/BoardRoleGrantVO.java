package com.his.platform.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 大屏授权矩阵里的一行：一个角色当前勾了哪几块屏
 */
@Data
public class BoardRoleGrantVO implements Serializable {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long roleId;

    private String roleCode;

    private String roleName;

    /** 管理员固定全选，前端把这一行的勾选框禁用 */
    private Boolean fixedAll;

    @JsonSerialize(contentUsing = ToStringSerializer.class)
    private List<Long> menuIds;
}
