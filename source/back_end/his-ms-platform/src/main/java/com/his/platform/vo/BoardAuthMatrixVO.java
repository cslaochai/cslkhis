package com.his.platform.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 大屏授权矩阵：屏做列、岗位做行
 */
@Data
public class BoardAuthMatrixVO implements Serializable {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long boardRootId;

    private List<BoardScreenVO> screens;

    private List<BoardRoleGrantVO> roles;
}
