package com.his.outpatient.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.his.common.base.PageResult;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.DentalDentitionEnum;
import com.his.common.enums.DentalExamStatusEnum;
import com.his.common.enums.DentalToothStatusEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.utils.UserUtils;
import com.his.outpatient.dto.DentalExamPageQueryDTO;
import com.his.outpatient.dto.DentalExamUpsertDTO;
import com.his.outpatient.dto.DentalToothDTO;
import com.his.outpatient.entity.BizDentalExam;
import com.his.outpatient.mapper.BizDentalExamMapper;
import com.his.outpatient.service.DentalExamService;
import com.his.outpatient.vo.DentalExamDetailVO;
import com.his.outpatient.vo.DentalExamListVO;
import com.his.outpatient.vo.DentalToothVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 口腔牙位检查单实现。
 *
 * <p>牙位明细以 JSON 存在 {@code teeth_json}，出参再反序列化成 {@link DentalToothVO} 列表：
 * 前端拿到的始终是有字段名可以引用的数组，不用自己 parse 字符串。
 */
@Service
@RequiredArgsConstructor
public class DentalExamServiceImpl extends ServiceImpl<BizDentalExamMapper, BizDentalExam>
        implements DentalExamService {

    private static final ObjectMapper JSON = new ObjectMapper();

    /**
     * 备注列宽 {@code varchar(500)}：写库前截断，不靠入参校验（粘贴长文不该变成请求失败）
     */
    private static final int REMARK_MAX_LEN = 500;

    private static final DateTimeFormatter NO_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    @Override
    public PageResult<DentalExamListVO> listPage(DentalExamPageQueryDTO pageQueryDTO) {
        LambdaQueryWrapper<BizDentalExam> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(TextUtil.hasText(pageQueryDTO.getPatientName()),
                        BizDentalExam::getPatientName, pageQueryDTO.getPatientName())
                .like(TextUtil.hasText(pageQueryDTO.getExamNo()),
                        BizDentalExam::getExamNo, pageQueryDTO.getExamNo())
                .eq(Objects.nonNull(pageQueryDTO.getPatientId()),
                        BizDentalExam::getPatientId, pageQueryDTO.getPatientId())
                .eq(Objects.nonNull(pageQueryDTO.getDeptId()),
                        BizDentalExam::getDeptId, pageQueryDTO.getDeptId())
                .eq(Objects.nonNull(pageQueryDTO.getStatus()),
                        BizDentalExam::getStatus, pageQueryDTO.getStatus());

        // 按日过滤必须补到当天最后一秒：exam_time 是 datetime，只写 'yyyy-MM-dd' 会滤掉当天全部时点
        if (TextUtil.hasText(pageQueryDTO.getStartDate())) {
            wrapper.ge(BizDentalExam::getExamTime, pageQueryDTO.getStartDate() + " 00:00:00");
        }
        if (TextUtil.hasText(pageQueryDTO.getEndDate())) {
            wrapper.le(BizDentalExam::getExamTime, pageQueryDTO.getEndDate() + " 23:59:59");
        }
        wrapper.orderByDesc(BizDentalExam::getExamTime).orderByDesc(BizDentalExam::getId);

        Page<BizDentalExam> page = page(new Page<>(pageQueryDTO.getPageNum(), pageQueryDTO.getPageSize()), wrapper);
        List<DentalExamListVO> voList = page.getRecords().stream().map(this::toListVO).toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), voList);
    }

    @Override
    public DentalExamDetailVO getDetailById(Long id) {
        BizDentalExam exam = getById(id);
        if (Objects.isNull(exam)) {
            throw new BusinessException("检查单不存在");
        }
        DentalExamDetailVO vo = new DentalExamDetailVO();
        BeanUtils.copyProperties(toListVO(exam), vo);
        vo.setVisitId(exam.getVisitId());
        vo.setDeptId(exam.getDeptId());
        vo.setDoctorId(exam.getDoctorId());
        vo.setTeeth(parseTeeth(exam.getTeethJson()));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long upsert(DentalExamUpsertDTO upsertDTO) {
        List<DentalToothDTO> teeth = Objects.isNull(upsertDTO.getTeeth())
                ? List.of() : upsertDTO.getTeeth();

        BizDentalExam exam;
        if (Objects.isNull(upsertDTO.getId())) {
            exam = new BizDentalExam();
            exam.setExamNo(genExamNo());
            exam.setStatus(Objects.isNull(upsertDTO.getStatus())
                    ? DentalExamStatusEnum.DRAFT.getCode() : upsertDTO.getStatus());
            fillOperator(exam);
        } else {
            exam = getById(upsertDTO.getId());
            if (Objects.isNull(exam)) {
                throw new BusinessException("检查单不存在");
            }
            // 业务规则（非单字段校验）：已确认是本次检查的定稿，要改先退回草稿；400 让前端当校验提示，不报成服务端错误
            if (DentalExamStatusEnum.CONFIRMED.getCode() == exam.getStatus()) {
                throw new BusinessException(400, "该检查单已确认，不能修改");
            }
            exam.setStatus(Objects.isNull(upsertDTO.getStatus())
                    ? exam.getStatus() : upsertDTO.getStatus());
        }

        exam.setPatientId(upsertDTO.getPatientId());
        if (TextUtil.hasText(upsertDTO.getPatientNo())) {
            exam.setPatientNo(upsertDTO.getPatientNo());
        }
        if (TextUtil.hasText(upsertDTO.getPatientName())) {
            exam.setPatientName(upsertDTO.getPatientName());
        }
        exam.setVisitId(upsertDTO.getVisitId());
        if (Objects.nonNull(upsertDTO.getDeptId())) {
            exam.setDeptId(upsertDTO.getDeptId());
        }
        if (TextUtil.hasText(upsertDTO.getDeptName())) {
            exam.setDeptName(upsertDTO.getDeptName());
        }
        exam.setDentition(upsertDTO.getDentition());
        exam.setExamTime(Objects.isNull(upsertDTO.getExamTime()) ? LocalDateTime.now() : upsertDTO.getExamTime());
        exam.setTeethJson(writeTeeth(teeth));
        exam.setAbnormalCount(countAbnormal(teeth));
        if (Objects.nonNull(upsertDTO.getDoctorId())) {
            exam.setDoctorId(upsertDTO.getDoctorId());
        }
        if (TextUtil.hasText(upsertDTO.getDoctorName())) {
            exam.setDoctorName(upsertDTO.getDoctorName());
        }
        exam.setRemark(truncate(upsertDTO.getRemark(), REMARK_MAX_LEN));

        saveOrUpdate(exam);
        return exam.getId();
    }

    @Override
    public void deleteById(Long id) {
        BizDentalExam exam = getById(id);
        if (Objects.isNull(exam)) {
            throw new BusinessException("检查单不存在");
        }
        removeById(id);
    }

    /**
     * 首诊科室与检查医师取当前登录人（前端不填就按登录人记），避免列表一片空白
     */
    private void fillOperator(BizDentalExam exam) {
        CurrentUser user = UserUtils.getCurrentUser();
        if (Objects.isNull(user)) {
            return;
        }
        if (Objects.isNull(exam.getDeptId())) {
            exam.setDeptId(user.getDeptId());
        }
        if (!TextUtil.hasText(exam.getDeptName())) {
            exam.setDeptName(user.getDeptName());
        }
        if (Objects.isNull(exam.getDoctorId())) {
            exam.setDoctorId(user.getEmployeeId());
        }
        if (!TextUtil.hasText(exam.getDoctorName())) {
            exam.setDoctorName(TextUtil.hasText(user.getEmployeeName())
                    ? user.getEmployeeName() : user.getRealName());
        }
    }

    private DentalExamListVO toListVO(BizDentalExam exam) {
        DentalExamListVO vo = new DentalExamListVO();
        BeanUtils.copyProperties(exam, vo);
        vo.setDentitionLabel(DentalDentitionEnum.getLabel(exam.getDentition()));
        vo.setStatusLabel(DentalExamStatusEnum.getLabel(exam.getStatus()));
        return vo;
    }

    private String writeTeeth(List<DentalToothDTO> teeth) {
        try {
            return JSON.writeValueAsString(teeth);
        } catch (Exception e) {
            throw new BusinessException("牙位明细保存失败");
        }
    }

    private List<DentalToothVO> parseTeeth(String teethJson) {
        if (!TextUtil.hasText(teethJson)) {
            return new ArrayList<>();
        }
        try {
            List<DentalToothDTO> list = JSON.readValue(teethJson, new TypeReference<List<DentalToothDTO>>() {
            });
            return list.stream()
                    .map(item -> {
                        DentalToothVO vo = new DentalToothVO();
                        vo.setToothCode(item.getToothCode());
                        vo.setStatus(item.getStatus());
                        vo.setStatusLabel(DentalToothStatusEnum.getLabel(item.getStatus()));
                        vo.setNote(item.getNote());
                        return vo;
                    })
                    // FDI 编码升序：牙位图从 11 排到 48，出参顺序与图一致
                    .sorted(Comparator.comparing(DentalToothVO::getToothCode))
                    .toList();
        } catch (Exception e) {
            throw new BusinessException("牙位明细解析失败");
        }
    }

    private int countAbnormal(List<DentalToothDTO> teeth) {
        int count = 0;
        for (DentalToothDTO tooth : teeth) {
            DentalToothStatusEnum status = DentalToothStatusEnum.fromCode(tooth.getStatus());
            if (status != null && status.isAbnormal()) {
                count++;
            }
        }
        return count;
    }

    private String genExamNo() {
        return "DT" + LocalDate.now().format(NO_DATE)
                + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }

    private String truncate(String text, int maxLen) {
        if (!TextUtil.hasText(text)) {
            return text;
        }
        return text.length() <= maxLen ? text : text.substring(0, maxLen);
    }
}
