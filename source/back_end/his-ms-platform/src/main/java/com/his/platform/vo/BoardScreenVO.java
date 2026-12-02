package com.his.platform.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;

/**
 * 大屏授权矩阵里的一块屏
 */
@Data
public class BoardScreenVO implements Serializable {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String menuName;

    private String path;

    private Integer sortOrder;
}
