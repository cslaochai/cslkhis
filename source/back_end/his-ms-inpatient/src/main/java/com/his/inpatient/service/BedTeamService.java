package com.his.inpatient.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.inpatient.dto.BedTeamQueryDTO;
import com.his.inpatient.dto.MedGroupPageQueryDTO;
import com.his.inpatient.dto.MedGroupUpsertDTO;
import com.his.inpatient.dto.NurseBedUpsertDTO;
import com.his.inpatient.vo.BedTeamDefaultVO;
import com.his.inpatient.vo.BedTeamRowVO;
import com.his.inpatient.vo.MedGroupVO;

import java.util.List;

/**
 * 病区医护包床配置服务。
 *
 * <p>只维护「配置层」：床位 → 医疗组 / 责任护士。患者级的实际归属仍在
 * biz_attending_relation / biz_charge_nurse_relation，由分床与换床时按本层自动带出。
 */
public interface BedTeamService {

    /**
     * 医疗组分页
     */
    IPage<MedGroupVO> groupPage(MedGroupPageQueryDTO query);

    /**
     * 医疗组详情（编辑回显，带包干床位ID）
     */
    MedGroupVO groupDetail(Long id);

    /**
     * 新增/修改医疗组（同一次提交整体替换包干床位）
     */
    Long upsertGroup(MedGroupUpsertDTO dto);

    /**
     * 删除医疗组（连带物理删除其包床关系）
     */
    void deleteGroup(Long id);

    /**
     * 病区包床对照（每行一张床）
     */
    List<BedTeamRowVO> teamRows(BedTeamQueryDTO query);

    /**
     * 给若干床位指定责任护士（同一班次）
     */
    void upsertNurseBed(NurseBedUpsertDTO dto);

    /**
     * 解除某张床某个班次的责任护士
     */
    void clearNurseBed(Long wardId, Long bedId, Integer shift);

    /**
     * 解析某张床的默认医护（入院/换床自动带出用）
     */
    BedTeamDefaultVO resolveDefaultTeam(Long bedId);
}