package com.his.inpatient.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.enums.EnableStatusEnum;
import com.his.common.enums.StaffTypeEnum;
import com.his.common.exception.BusinessException;
import com.his.inpatient.dto.BedTeamQueryDTO;
import com.his.inpatient.dto.MedGroupPageQueryDTO;
import com.his.inpatient.dto.MedGroupUpsertDTO;
import com.his.inpatient.dto.NurseBedUpsertDTO;
import com.his.inpatient.entity.SysBed;
import com.his.inpatient.entity.SysMedGroup;
import com.his.inpatient.entity.SysMedGroupBed;
import com.his.inpatient.entity.SysWardNurseBed;
import com.his.inpatient.mapper.BedTeamMapper;
import com.his.inpatient.mapper.SysBedMapper;
import com.his.inpatient.mapper.SysMedGroupBedMapper;
import com.his.inpatient.mapper.BedTeamMedGroupMapper;
import com.his.inpatient.mapper.SysWardNurseBedMapper;
import com.his.inpatient.service.BedTeamService;
import com.his.inpatient.vo.BedTeamDefaultVO;
import com.his.inpatient.vo.BedTeamRowVO;
import com.his.inpatient.vo.MedGroupVO;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.vo.DeptBriefVO;
import com.his.spi.vo.EmployeeBriefVO;
import com.his.spi.vo.WardVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 病区医护包床配置服务实现。
 */
@Service
@RequiredArgsConstructor
public class BedTeamServiceImpl extends ServiceImpl<BedTeamMedGroupMapper, SysMedGroup> implements BedTeamService {

    private final BedTeamMapper bedTeamMapper;
    private final SysMedGroupBedMapper sysMedGroupBedMapper;
    private final SysWardNurseBedMapper sysWardNurseBedMapper;
    private final SysBedMapper sysBedMapper;
    private final SystemFacadeService systemFacadeService;
    private final DeptScopeService deptScopeService;

    @Override
    public IPage<MedGroupVO> groupPage(MedGroupPageQueryDTO query) {
        IPage<MedGroupVO> page = bedTeamMapper.selectGroupPage(
                new Page<>(query.getPageNum(), query.getPageSize()), query);
        for (MedGroupVO vo : page.getRecords()) {
            vo.setStatusText(EnableStatusEnum.getLabel(vo.getStatus()));
        }
        return page;
    }

    @Override
    public MedGroupVO groupDetail(Long id) {
        MedGroupVO vo = bedTeamMapper.selectGroupDetail(id);
        if (vo == null) {
            throw new BusinessException(400, "医疗组不存在或已删除");
        }
        deptScopeService.assertDeptAccessible(vo.getDeptId());
        vo.setStatusText(EnableStatusEnum.getLabel(vo.getStatus()));
        vo.setBedIds(bedTeamMapper.selectBedIdsByGroup(id));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long upsertGroup(MedGroupUpsertDTO dto) {
        DeptBriefVO dept = systemFacadeService.findDepartment(dto.getDeptId());
        if (dept == null) {
            throw new BusinessException(400, "科室不存在或已删除");
        }
        deptScopeService.assertDeptAccessible(dto.getDeptId());
        EmployeeBriefVO doctor = systemFacadeService.findEmployee(dto.getChiefDoctorId());
        if (doctor == null) {
            throw new BusinessException(400, "所选主诊医师不存在或已删除");
        }
        // 主诊医师必须是医生岗：把护士/收费员挂成主诊医师，病历签发与三级查房的口径就全错了
        if (!systemFacadeService.hasStaffType(doctor.getId(), StaffTypeEnum.DOCTOR.getCode())) {
            throw new BusinessException(400, "主诊医师只能选医生（该员工当前没有医生岗位）");
        }

        Long wardId = dto.getWardId() == null ? 0L : dto.getWardId();
        String wardName = "";
        if (wardId != 0L) {
            WardVO ward = sysBedMapper.selectWardById(wardId);
            if (ward == null) {
                throw new BusinessException(400, "病区不存在或已删除");
            }
            wardName = ward.getWardName();
        }

        Long dup = count(new LambdaQueryWrapper<SysMedGroup>()
                .eq(SysMedGroup::getGroupCode, dto.getGroupCode())
                .ne(dto.getId() != null, SysMedGroup::getId, dto.getId()));
        if (dup != null && dup > 0) {
            throw new BusinessException(400, "医疗组编码已存在");
        }

        SysMedGroup group;
        if (dto.getId() == null) {
            group = new SysMedGroup();
            fillGroup(group, dto, dept, doctor, wardId, wardName);
            save(group);
        } else {
            group = getById(dto.getId());
            if (group == null) {
                throw new BusinessException(400, "医疗组不存在或已删除");
            }
            fillGroup(group, dto, dept, doctor, wardId, wardName);
            updateById(group);
        }

        // 包床整体替换：null = 不动；[] = 显式清空
        if (dto.getBedIds() != null) {
            sysMedGroupBedMapper.purgeByGroupId(group.getId());
            for (Long bedId : dto.getBedIds()) {
                SysBed bed = sysBedMapper.selectById(bedId);
                if (bed == null) {
                    throw new BusinessException(400, "床位不存在或已删除：" + bedId);
                }
                // 指定了病区的组只能包本病区的床；wardId=0 的跨病区组不受限
                if (wardId != 0L && !Objects.equals(wardId, bed.getWardId())) {
                    throw new BusinessException(400, "床位「" + bed.getBedNo() + "」不属于该医疗组所在病区");
                }
                // 一张床同一时刻只归一个组：先清掉可能被别组占用的关系（唯一键 uk_med_group_bed）
                sysMedGroupBedMapper.purgeByBed(bed.getWardId(), bedId);
                SysMedGroupBed gb = new SysMedGroupBed();
                gb.setGroupId(group.getId());
                gb.setWardId(bed.getWardId());
                gb.setBedId(bedId);
                gb.setBedNo(bed.getBedNo());
                gb.setStatus(EnableStatusEnum.ENABLED.getCode());
                gb.setEffectiveTime(LocalDateTime.now());
                sysMedGroupBedMapper.insert(gb);
            }
        }
        return group.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteGroup(Long id) {
        SysMedGroup group = getById(id);
        if (group == null) {
            throw new BusinessException(400, "医疗组不存在或已删除");
        }
        deptScopeService.assertDeptAccessible(group.getDeptId());
        // 唯一键不含 del_flag → 物理删，软删的行会继续占着编码键位与床位键位
        sysMedGroupBedMapper.purgeByGroupId(id);
        baseMapper.purgeById(id);
    }

    @Override
    public List<BedTeamRowVO> teamRows(BedTeamQueryDTO query) {
        return bedTeamMapper.selectTeamRows(query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void upsertNurseBed(NurseBedUpsertDTO dto) {
        WardVO ward = sysBedMapper.selectWardById(dto.getWardId());
        if (ward == null) {
            throw new BusinessException(400, "病区不存在或已删除");
        }
        EmployeeBriefVO nurse = systemFacadeService.findEmployee(dto.getNurseId());
        if (nurse == null) {
            throw new BusinessException(400, "所选责任护士不存在或已删除");
        }
        if (!systemFacadeService.hasStaffType(nurse.getId(), StaffTypeEnum.NURSE.getCode())) {
            throw new BusinessException(400, "责任护士只能选护理岗（该员工当前没有护理岗位）");
        }
        int shift = dto.getShift() == null ? 0 : dto.getShift();

        List<Long> bedIds = new ArrayList<>(dto.getBedIds());
        for (Long bedId : bedIds) {
            SysBed bed = sysBedMapper.selectById(bedId);
            if (bed == null) {
                throw new BusinessException(400, "床位不存在或已删除：" + bedId);
            }
            if (!Objects.equals(dto.getWardId(), bed.getWardId())) {
                throw new BusinessException(400, "床位「" + bed.getBedNo() + "」不属于所选病区");
            }
            // 同一张床同一班次只留一个责任护士：先清后插（唯一键 uk_nurse_bed_shift 不含 del_flag）
            sysWardNurseBedMapper.purgeByBedShift(dto.getWardId(), bedId, shift);
            SysWardNurseBed nb = new SysWardNurseBed();
            nb.setWardId(dto.getWardId());
            nb.setBedId(bedId);
            nb.setBedNo(bed.getBedNo());
            nb.setNurseId(nurse.getId());
            nb.setNurseName(nurse.getEmpName());
            nb.setShift(shift);
            nb.setStatus(EnableStatusEnum.ENABLED.getCode());
            nb.setEffectiveTime(LocalDateTime.now());
            nb.setRemark(dto.getRemark());
            sysWardNurseBedMapper.insert(nb);
        }
    }

    @Override
    public void clearNurseBed(Long wardId, Long bedId, Integer shift) {
        sysWardNurseBedMapper.purgeByBedShift(wardId, bedId, shift == null ? 0 : shift);
    }

    @Override
    public BedTeamDefaultVO resolveDefaultTeam(Long bedId) {
        if (bedId == null || bedId == 0L) {
            return null;
        }
        BedTeamDefaultVO doctor = bedTeamMapper.selectDefaultDoctor(bedId);
        BedTeamDefaultVO nurse = bedTeamMapper.selectDefaultNurse(bedId);
        if (doctor == null && nurse == null) {
            return null;
        }
        BedTeamDefaultVO vo = new BedTeamDefaultVO();
        if (doctor != null) {
            vo.setDoctorId(doctor.getDoctorId());
            vo.setDoctorName(doctor.getDoctorName());
            vo.setGroupId(doctor.getGroupId());
            vo.setGroupName(doctor.getGroupName());
        }
        if (nurse != null) {
            vo.setNurseId(nurse.getNurseId());
            vo.setNurseName(nurse.getNurseName());
        }
        return vo;
    }

    private void fillGroup(SysMedGroup group, MedGroupUpsertDTO dto, DeptBriefVO dept,
                           EmployeeBriefVO doctor, Long wardId, String wardName) {
        group.setGroupCode(dto.getGroupCode());
        group.setGroupName(dto.getGroupName());
        group.setDeptId(dto.getDeptId());
        group.setDeptName(dept.getDeptName());
        group.setWardId(wardId);
        group.setWardName(wardName);
        group.setLeaderId(doctor.getId());
        group.setLeaderName(doctor.getEmpName());
        group.setStatus(dto.getStatus() == null ? EnableStatusEnum.ENABLED.getCode() : dto.getStatus());
        group.setRemark(dto.getRemark());
    }
}