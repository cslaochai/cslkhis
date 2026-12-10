package com.his.inpatient.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.BedCleanStatusEnum;
import com.his.common.enums.DischargeHandoverStatusEnum;
import com.his.common.enums.DischargeHandoverTypeEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.utils.UserUtils;
import com.his.inpatient.dto.DischargeHandoverPageQueryDTO;
import com.his.inpatient.dto.DischargeHandoverSaveDTO;
import com.his.inpatient.entity.BizDischargeHandover;
import com.his.inpatient.mapper.BizDischargeHandoverMapper;
import com.his.inpatient.service.DischargeHandoverService;
import com.his.inpatient.vo.DischargeDocSnapshotVO;
import com.his.inpatient.vo.DischargeHandoverVO;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.RedisSequenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 出院交接单实现。
 * <p>同一入院只保留一张：离院时护士站办理一次，后续更正直接更新同一张。</p>
 */
@Service
@RequiredArgsConstructor
public class DischargeHandoverServiceImpl
        extends ServiceImpl<BizDischargeHandoverMapper, BizDischargeHandover>
        implements DischargeHandoverService {

    private final BizDischargeHandoverMapper handoverMapper;
    private final RedisSequenceService redisSequenceService;
    private final DeptScopeService deptScopeService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DischargeHandoverVO save(DischargeHandoverSaveDTO dto) {
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        DischargeDocSnapshotVO snapshot = handoverMapper.selectAdmissionSnapshot(dto.getAdmissionId());
        if (snapshot == null) {
            throw new BusinessException("入院记录不存在");
        }
        if (snapshot.getDeptId() != null) {
            deptScopeService.assertDeptAccessible(snapshot.getDeptId());
        }
        if (Objects.equals(DischargeHandoverTypeEnum.TRANSFER_HOSPITAL.getCode(), dto.getHandoverType())
                || Objects.equals(DischargeHandoverTypeEnum.TRANSFER_COMMUNITY.getCode(), dto.getHandoverType())) {
            if (!TextUtil.hasText(dto.getDestination())) {
                throw new BusinessException("转院 / 转社区必须填写去向（接收机构）");
            }
        }
        int status = dto.getHandoverStatus() == null
                ? DischargeHandoverStatusEnum.PENDING.getCode() : dto.getHandoverStatus();
        if (Objects.equals(DischargeHandoverStatusEnum.DONE.getCode(), status)) {
            if (!Objects.equals(1, dto.getBelongingsConfirmed())) {
                throw new BusinessException("完成交接前请先确认随身物品已清点");
            }
            if (!TextUtil.hasText(dto.getPatientSign())) {
                throw new BusinessException("完成交接前请录入患者 / 家属签字");
            }
        }

        BizDischargeHandover row = this.getOne(new LambdaQueryWrapper<BizDischargeHandover>()
                .eq(BizDischargeHandover::getAdmissionId, dto.getAdmissionId())
                .last("LIMIT 1"), false);
        boolean create = row == null;
        if (create) {
            row = new BizDischargeHandover();
            row.setHandoverNo(redisSequenceService.generateDischargeHandoverNo());
            row.setAdmissionId(snapshot.getAdmissionId());
            row.setPatientId(snapshot.getPatientId());
            row.setPatientNo(snapshot.getPatientNo());
            row.setPatientName(snapshot.getPatientName());
            row.setAdmissionNo(snapshot.getAdmissionNo());
        }
        row.setDeptId(snapshot.getDeptId());
        row.setDeptName(snapshot.getDeptName());
        row.setWardName(snapshot.getWardName());
        row.setBedNo(snapshot.getBedNo());
        row.setDischargeTime(snapshot.getDischargeTime());
        row.setHandoverType(dto.getHandoverType());
        row.setDestination(dto.getDestination());
        row.setAccompanyName(dto.getAccompanyName());
        row.setAccompanyRelation(dto.getAccompanyRelation());
        row.setAccompanyPhone(dto.getAccompanyPhone());
        row.setBelongings(dto.getBelongings());
        row.setBelongingsConfirmed(dto.getBelongingsConfirmed() == null ? 0 : dto.getBelongingsConfirmed());
        row.setPatientSign(dto.getPatientSign());
        row.setNurseId(user.getEmployeeId());
        row.setNurseName(user.getRealName());
        row.setBedCleanStatus(dto.getBedCleanStatus() == null
                ? BedCleanStatusEnum.NONE.getCode() : dto.getBedCleanStatus());
        row.setHandoverStatus(status);
        row.setHandoverTime(Objects.equals(DischargeHandoverStatusEnum.DONE.getCode(), status)
                ? LocalDateTime.now() : row.getHandoverTime());
        row.setRemark(dto.getRemark());
        if (create) {
            this.save(row);
        } else {
            this.updateById(row);
        }
        return toVo(row);
    }

    @Override
    public DischargeHandoverVO getByAdmission(Long admissionId) {
        Long deptId = handoverMapper.selectAdmissionDeptId(admissionId);
        if (deptId != null) {
            deptScopeService.assertDeptAccessible(deptId);
        }
        BizDischargeHandover row = this.getOne(new LambdaQueryWrapper<BizDischargeHandover>()
                .eq(BizDischargeHandover::getAdmissionId, admissionId)
                .last("LIMIT 1"), false);
        return row == null ? null : toVo(row);
    }

    @Override
    public IPage<DischargeHandoverVO> listPage(DischargeHandoverPageQueryDTO query) {
        IPage<BizDischargeHandover> page = handoverMapper.selectScopedPage(
                new Page<>(query.getPageNum(), query.getPageSize()), query,
                deptScopeService.scopedDeptIds(null));
        return page.convert(this::toVo);
    }

    private DischargeHandoverVO toVo(BizDischargeHandover row) {
        DischargeHandoverVO vo = new DischargeHandoverVO();
        vo.setId(row.getId());
        vo.setHandoverNo(row.getHandoverNo());
        vo.setAdmissionId(row.getAdmissionId());
        vo.setAdmissionNo(row.getAdmissionNo());
        vo.setPatientId(row.getPatientId());
        vo.setPatientNo(row.getPatientNo());
        vo.setPatientName(row.getPatientName());
        vo.setDeptId(row.getDeptId());
        vo.setDeptName(row.getDeptName());
        vo.setWardName(row.getWardName());
        vo.setBedNo(row.getBedNo());
        vo.setDischargeTime(row.getDischargeTime());
        vo.setHandoverType(row.getHandoverType());
        vo.setHandoverTypeText(DischargeHandoverTypeEnum.getLabel(row.getHandoverType()));
        vo.setDestination(row.getDestination());
        vo.setAccompanyName(row.getAccompanyName());
        vo.setAccompanyRelation(row.getAccompanyRelation());
        vo.setAccompanyPhone(row.getAccompanyPhone());
        vo.setBelongings(row.getBelongings());
        vo.setBelongingsConfirmed(row.getBelongingsConfirmed());
        vo.setPatientSign(row.getPatientSign());
        vo.setNurseId(row.getNurseId());
        vo.setNurseName(row.getNurseName());
        vo.setHandoverTime(row.getHandoverTime());
        vo.setBedCleanStatus(row.getBedCleanStatus());
        vo.setBedCleanStatusText(BedCleanStatusEnum.getLabel(row.getBedCleanStatus()));
        vo.setHandoverStatus(row.getHandoverStatus());
        vo.setHandoverStatusText(DischargeHandoverStatusEnum.getLabel(row.getHandoverStatus()));
        vo.setRemark(row.getRemark());
        vo.setCreateTime(row.getCreateTime());
        return vo;
    }
}