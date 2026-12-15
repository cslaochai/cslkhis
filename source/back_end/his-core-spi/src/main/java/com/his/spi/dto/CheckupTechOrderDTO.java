package com.his.spi.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 体检登记时向医技域下执行单的入参。
 *
 * <p>体检套餐里的检验/检查项目不应该在体检模块里再手工录一遍——同一项目两边各出一份结果，
 * 口径必然对不上。这里把套餐项目直接落成医技执行单（来源=体检），结果审核后回填体检结果。</p>
 *
 * <p>不生成申请单、不走收费：体检费用已在套餐里收过，医技侧只承担执行与报告。</p>
 */
@Data
public class CheckupTechOrderDTO {

    /** 体检登记ID（回写医技记录的 source_id） */
    private Long checkupRecordId;

    private Long patientId;

    private String patientNo;

    private String patientName;

    /** 1-男 2-女 9-未知（体检口径，由医技侧映射） */
    private Integer gender;

    private Integer age;

    private LocalDate checkupDate;

    /** 开单科室名称（固定“体检中心”，用于医技工作站识别来源） */
    private String applyDeptName;

    /** 开单医生姓名（体检登记操作人） */
    private String applyDoctorName;

    private List<Item> items;

    @Data
    public static class Item {
        /** 1-检验项目 2-检查项目（一般检查不下医技单） */
        private Integer itemSource;
        /** 目录项目ID */
        private Long itemId;
        /** 目录项目编码（快照兜底，服务端仍以目录为准） */
        private String itemCode;
        /** 目录项目名称（快照兜底） */
        private String itemName;
        /** 项目金额（套餐原价快照） */
        private BigDecimal price;
    }
}