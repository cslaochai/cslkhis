package com.his.platform.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 大屏授权保存入参：一个岗位（角色）看哪几块屏。
 *
 * <p>menuIds 只放大屏目录下的屏菜单 id；空列表 = 该岗位一块屏都看不到（目录也会一并撤掉）。
 */
@Data
public class BoardAuthSaveDTO implements Serializable {

    @NotNull(message = "角色不能为空")
    private Long roleId;

    /** 勾选的屏菜单 id，可不传（等同清空） */
    private List<Long> menuIds;
}
