package com.his.inpatient.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.enums.BedStatusEnum;
import com.his.common.enums.EnableStatusEnum;
import com.his.common.enums.WardRoomTypeEnum;
import com.his.common.exception.BusinessException;
import com.his.inpatient.dto.WardBedUpsertDTO;
import com.his.inpatient.dto.WardRoomUpsertDTO;
import com.his.inpatient.entity.SysBed;
import com.his.inpatient.entity.SysWardRoom;
import com.his.inpatient.mapper.SysBedMapper;
import com.his.inpatient.mapper.SysWardRoomMapper;
import com.his.inpatient.service.WardRoomService;
import com.his.inpatient.vo.WardBedVO;
import com.his.inpatient.vo.WardRoomVO;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.WardDutyQueryFacadeService;
import com.his.spi.vo.WardPatientDutyVO;
import com.his.spi.vo.WardVO;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 病室与床位维护实现。
 *
 * <p>房间承载「空间 + 门牌责任人」：房间类型不限制床位数量（加床是真实场景，硬拦会挡临床），
 * 床位数由 sys_bed 实时统计，不在房间上冗余存储；责任医师/责任护士是慢变展示口径，
 * 患者级管床关系与排班照旧各自表达快变的那一层。
 */
@Service
@RequiredArgsConstructor
public class WardRoomServiceImpl extends ServiceImpl<SysWardRoomMapper, SysWardRoom>
        implements WardRoomService {

    /**
     * 单房间床号上限：超过这个数量说明房间号编错了，不是加床
     */
    private static final int ROOM_BED_LIMIT = 99;

    private final SysBedMapper sysBedMapper;
    private final DeptScopeService deptScopeService;
    private final WardDutyQueryFacadeService wardDutyQueryFacadeService;

    @Override
    public List<WardRoomVO> listByWard(Long wardId) {
        List<WardRoomVO> rooms = baseMapper.selectRoomList(wardId);
        List<WardBedVO> beds = baseMapper.selectBedList(wardId);
        Map<Long, WardRoomVO> roomById = new HashMap<>();
        for (WardRoomVO room : rooms) {
            room.setRoomTypeText(WardRoomTypeEnum.getLabel(room.getRoomType(), "—"));
            room.setStatusText(EnableStatusEnum.getLabel(room.getStatus()));
            roomById.put(room.getId(), room);
        }
        for (WardBedVO bed : beds) {
            bed.setBedStatusText(BedStatusEnum.getLabel(bed.getBedStatus()));
            WardRoomVO room = roomById.get(bed.getRoomId());
            if (room != null) {
                room.getBeds().add(bed);
            }
        }
        // 门牌责任人：房间内在院患者的患者级归属汇总（责任跟患者走，房间不存人）
        Map<Long, WardPatientDutyVO> dutyByPatient = new HashMap<>();
        for (WardPatientDutyVO duty : wardDutyQueryFacadeService.currentDutyByWard(wardId)) {
            dutyByPatient.put(duty.getPatientId(), duty);
        }
        for (WardRoomVO room : rooms) {
            Set<String> doctors = new LinkedHashSet<>();
            Set<String> nurses = new LinkedHashSet<>();
            for (WardBedVO bed : room.getBeds()) {
                if (bed.getPatientId() == null) {
                    continue;
                }
                WardPatientDutyVO duty = dutyByPatient.get(bed.getPatientId());
                if (duty == null) {
                    continue;
                }
                doctors.addAll(duty.getDoctorNames());
                nurses.addAll(duty.getNurseNames());
            }
            room.setDutyDoctorNames(new ArrayList<>(doctors));
            room.setDutyDoctorText(doctors.isEmpty() ? null : String.join("、", doctors));
            room.setDutyNurseNames(new ArrayList<>(nurses));
            room.setDutyNurseText(nurses.isEmpty() ? null : String.join("、", nurses));
        }
        return rooms;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long upsertRoom(WardRoomUpsertDTO dto) {
        WardVO ward = requireWard(dto.getWardId());
        deptScopeService.assertDeptAccessible(ward.getDeptId());

        String roomNo = dto.getRoomNo().trim();
        Long dup = count(new LambdaQueryWrapper<SysWardRoom>()
                .eq(SysWardRoom::getWardId, dto.getWardId())
                .eq(SysWardRoom::getRoomNo, roomNo)
                .ne(dto.getId() != null, SysWardRoom::getId, dto.getId()));
        if (dup != null && dup > 0) {
            throw new BusinessException(400, "房间号「" + roomNo + "」在本科室病区内已存在");
        }

        SysWardRoom room;
        if (dto.getId() == null) {
            room = new SysWardRoom();
            fillRoom(room, dto, ward, roomNo);
            if (room.getSortNo() == null) {
                room.setSortNo(baseMapper.nextSortNo(dto.getWardId()));
            }
            save(room);
        } else {
            room = getById(dto.getId());
            if (room == null) {
                throw new BusinessException(400, "房间不存在或已删除");
            }
            // 换病区会让房间下的床位失去归属，有床位时只允许在本病区内改
            if (!Objects.equals(room.getWardId(), dto.getWardId()) && countBeds(room.getId()) > 0) {
                throw new BusinessException(400, "房间下还有床位，不能改所属病区");
            }
            fillRoom(room, dto, ward, roomNo);
            updateById(room);
        }
        return room.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRoom(Long id) {
        SysWardRoom room = getById(id);
        if (room == null) {
            throw new BusinessException(400, "房间不存在或已删除");
        }
        deptScopeService.assertDeptAccessible(requireWard(room.getWardId()).getDeptId());
        long beds = countBeds(id);
        if (beds > 0) {
            throw new BusinessException(400, "房间下还有 " + beds + " 张床位，请先删除或移到其他房间");
        }
        // 唯一键 uk_ward_room_no 不含 del_flag → 物理删，软删会占着房间号
        baseMapper.purgeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long upsertBed(WardBedUpsertDTO dto) {
        WardVO ward = requireWard(dto.getWardId());
        deptScopeService.assertDeptAccessible(ward.getDeptId());
        SysWardRoom room = baseMapper.selectById(dto.getRoomId());
        if (room == null || !Objects.equals(room.getWardId(), dto.getWardId())) {
            throw new BusinessException(400, "所选房间不属于该病区");
        }

        SysBed bed;
        if (dto.getBedId() == null) {
            bed = new SysBed();
            bed.setWardId(dto.getWardId());
            bed.setDeptId(ward.getDeptId());
            bed.setRoomId(room.getId());
            bed.setBedType(StringUtils.isBlank(dto.getBedType()) ? "normal" : dto.getBedType());
            bed.setBedStatus(dto.getBedStatus() == null ? BedStatusEnum.FREE.getCode() : dto.getBedStatus());
            bed.setRemark(dto.getRemark());
            String bedNo = StringUtils.isBlank(dto.getBedNo())
                    ? nextBedNo(room, dto.getWardId()) : dto.getBedNo().trim();
            assertBedNoFree(bedNo, dto.getWardId(), null);
            bed.setBedNo(bedNo);
            sysBedMapper.insert(bed);
            return bed.getBedId();
        }

        bed = sysBedMapper.selectById(dto.getBedId());
        if (bed == null) {
            throw new BusinessException(400, "床位不存在或已删除");
        }
        // 占用是业务事实（入院分床产生），手工把它设成占用等于绕过分床
        Integer targetStatus = dto.getBedStatus();
        if (Objects.equals(BedStatusEnum.OCCUPIED.getCode(), targetStatus)
                && !Objects.equals(BedStatusEnum.OCCUPIED.getCode(), bed.getBedStatus())) {
            throw new BusinessException(400, "「占用」由入院分床产生，不能手工改成占用");
        }

        boolean roomChanged = !Objects.equals(bed.getRoomId(), room.getId());
        bed.setWardId(dto.getWardId());
        bed.setDeptId(ward.getDeptId());
        bed.setRoomId(room.getId());
        if (StringUtils.isNotBlank(dto.getBedType())) {
            bed.setBedType(dto.getBedType());
        }
        if (targetStatus != null) {
            bed.setBedStatus(targetStatus);
        }
        bed.setRemark(dto.getRemark());

        String bedNo = StringUtils.isNotBlank(dto.getBedNo())
                ? dto.getBedNo().trim()
                : (roomChanged ? nextBedNo(room, dto.getWardId()) : bed.getBedNo());
        if (!Objects.equals(bedNo, bed.getBedNo())) {
            assertBedNoFree(bedNo, dto.getWardId(), bed.getBedId());
            bed.setBedNo(bedNo);
        }
        sysBedMapper.updateById(bed);
        return bed.getBedId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteBed(Long bedId) {
        SysBed bed = sysBedMapper.selectById(bedId);
        if (bed == null) {
            throw new BusinessException(400, "床位不存在或已删除");
        }
        deptScopeService.assertDeptAccessible(requireWard(bed.getWardId()).getDeptId());
        if (Objects.equals(BedStatusEnum.OCCUPIED.getCode(), bed.getBedStatus()) || bed.getPatientId() != null) {
            throw new BusinessException(400, "床位「" + bed.getBedNo() + "」已占用，请先办理转床或出院");
        }
        // 唯一键 uk_bed_no 不含 del_flag → 物理删，软删会占着床号
        sysBedMapper.purgeById(bedId);
    }

    /**
     * 房间内下一个可用床号：房间号-床序，跳过已占用的床号（删除留下的空号会先被补上）
     */
    private String nextBedNo(SysWardRoom room, Long wardId) {
        for (int seq = 1; seq <= ROOM_BED_LIMIT; seq++) {
            String candidate = room.getRoomNo() + "-" + seq;
            Long dup = sysBedMapper.selectCount(new LambdaQueryWrapper<SysBed>()
                    .eq(SysBed::getWardId, wardId)
                    .eq(SysBed::getBedNo, candidate));
            if (dup == null || dup == 0) {
                return candidate;
            }
        }
        throw new BusinessException(400, "房间「" + room.getRoomNo() + "」床号已排满（上限 "
                + ROOM_BED_LIMIT + " 张），请检查房间号是否编错");
    }

    private void assertBedNoFree(String bedNo, Long wardId, Long excludeBedId) {
        Long dup = sysBedMapper.selectCount(new LambdaQueryWrapper<SysBed>()
                .eq(SysBed::getWardId, wardId)
                .eq(SysBed::getBedNo, bedNo)
                .ne(excludeBedId != null, SysBed::getBedId, excludeBedId));
        if (dup != null && dup > 0) {
            throw new BusinessException(400, "床位号「" + bedNo + "」在本科室病区内已存在");
        }
    }

    private long countBeds(Long roomId) {
        Long count = sysBedMapper.selectCount(new LambdaQueryWrapper<SysBed>()
                .eq(SysBed::getRoomId, roomId));
        return count == null ? 0L : count;
    }

    private WardVO requireWard(Long wardId) {
        WardVO ward = sysBedMapper.selectWardById(wardId);
        if (ward == null) {
            throw new BusinessException(400, "病区不存在或已停用");
        }
        return ward;
    }

    private void fillRoom(SysWardRoom room, WardRoomUpsertDTO dto, WardVO ward, String roomNo) {
        room.setWardId(dto.getWardId());
        room.setDeptId(ward.getDeptId());
        room.setRoomNo(roomNo);
        room.setRoomName(StringUtils.defaultString(dto.getRoomName()));
        room.setRoomType(dto.getRoomType());
        if (dto.getSortNo() != null) {
            room.setSortNo(dto.getSortNo());
        }
        room.setStatus(dto.getStatus() == null ? EnableStatusEnum.ENABLED.getCode() : dto.getStatus());
        room.setRemark(dto.getRemark());
    }
}
