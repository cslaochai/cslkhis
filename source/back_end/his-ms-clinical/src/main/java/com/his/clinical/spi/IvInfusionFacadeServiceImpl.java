package com.his.clinical.spi;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.his.clinical.entity.BizPrescription;
import com.his.clinical.entity.BizPrescriptionDetail;
import com.his.clinical.entity.SysTreatmentItem;
import com.his.clinical.mapper.BizPrescriptionDetailMapper;
import com.his.clinical.mapper.BizPrescriptionMapper;
import com.his.clinical.mapper.SysTreatmentItemMapper;
import com.his.spi.service.IvInfusionFacadeService;
import com.his.spi.vo.IvBottleDrugVO;
import com.his.spi.vo.IvBottleVO;
import com.his.spi.vo.IvChargeItemVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 门诊输液来源端口实现（事实宿主：处方）。
 *
 * <p>叶子适配器：只注入本模块 Mapper，不注入处方编排 Service，
 * 免得输液室这条只读边把整张处方服务图拖进来。</p>
 */
@Service
@RequiredArgsConstructor
public class IvInfusionFacadeServiceImpl implements IvInfusionFacadeService {

    /** 静脉类给药途径关键词（与住院静配同一口径） */
    private static final List<String> IV_ROUTE_KEYWORDS = List.of("静脉", "静滴", "静注", "静推", "泵入");

    /** 处方状态：2-已提交 3-已审核 4-已发药（未缴费/已取消/已退药的处方不进输液任务池） */
    private static final List<Integer> IV_PRESCRIPTION_STATUS = List.of(2, 3, 4);

    /** 明细状态：3-已退药，退掉的不再输 */
    private static final Integer DETAIL_RETURNED = 3;

    /** 输液室工位（OpdStationKindEnum：3-输液室） */
    private static final Integer STATION_INFUSION = 3;

    private static final int MAX_LIMIT = 200;

    private final BizPrescriptionMapper prescriptionMapper;
    private final BizPrescriptionDetailMapper prescriptionDetailMapper;
    private final SysTreatmentItemMapper treatmentItemMapper;

    @Override
    public List<IvBottleVO> listPendingBottles(String keyword, int limit) {
        int size = Math.min(Math.max(limit, 1), MAX_LIMIT);
        // 一次赋值即定稿：下游多个 lambda 捕获，二次赋值会让它不再是 effectively final（编译不过）
        String kw = (keyword == null || keyword.trim().isEmpty()) ? null : keyword.trim();

        // 先按缴费处方收窄患者范围（处方是本表宿主，条件都能落到 SQL）
        // 按缴费时间倒序：输液站是「刚缴完药费的人马上来打」，护士台必须最新缴费的在最前面。
        // 正序会把历史已缴未接单的旧处方顶到头部，占满 LIMIT 窗口，今天刚开的处方连队列都进不去
        // —— 现象就是「患者明明交了钱，输液站却查不到这个人」。
        var headQuery = Wrappers.lambdaQuery(BizPrescription.class)
                .eq(BizPrescription::getPaymentStatus, 1)
                .in(BizPrescription::getPrescriptionStatus, IV_PRESCRIPTION_STATUS)
                .ge(BizPrescription::getVisitDate, LocalDate.now().minusDays(1))
                .orderByDesc(BizPrescription::getPayTime)
                .last("LIMIT " + (size * 3));
        if (kw != null) {
            headQuery.and(w -> w.like(BizPrescription::getPatientName, kw)
                    .or().like(BizPrescription::getPrescriptionNo, kw)
                    .or().like(BizPrescription::getPatientNo, kw));
        }
        List<BizPrescription> heads = prescriptionMapper.selectList(headQuery);
        if (heads.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, BizPrescription> headMap = heads.stream()
                .collect(Collectors.toMap(BizPrescription::getId, h -> h, (a, b) -> a));

        List<BizPrescriptionDetail> details = prescriptionDetailMapper.selectList(
                Wrappers.lambdaQuery(BizPrescriptionDetail.class)
                        .in(BizPrescriptionDetail::getPrescriptionId, headMap.keySet())
                        .and(w -> w.ne(BizPrescriptionDetail::getDetailStatus, DETAIL_RETURNED)
                                .or().isNull(BizPrescriptionDetail::getDetailStatus))
                        .and(w -> {
                            for (int i = 0; i < IV_ROUTE_KEYWORDS.size(); i++) {
                                if (i == 0) {
                                    w.like(BizPrescriptionDetail::getRoute, IV_ROUTE_KEYWORDS.get(i));
                                } else {
                                    w.or().like(BizPrescriptionDetail::getRoute, IV_ROUTE_KEYWORDS.get(i));
                                }
                            }
                        })
                        .orderByAsc(BizPrescriptionDetail::getId));

        List<IvBottleVO> bottles = groupBottles(details, headMap);
        return bottles.size() > size ? new ArrayList<>(bottles.subList(0, size)) : bottles;
    }

    @Override
    public IvBottleVO getBottle(Long prescriptionId, Integer comboGroup) {
        if (prescriptionId == null) {
            return null;
        }
        BizPrescription head = prescriptionMapper.selectById(prescriptionId);
        if (head == null || !Integer.valueOf(1).equals(head.getPaymentStatus())
                || !IV_PRESCRIPTION_STATUS.contains(head.getPrescriptionStatus())) {
            return null;
        }
        List<BizPrescriptionDetail> details = prescriptionDetailMapper.selectList(
                Wrappers.lambdaQuery(BizPrescriptionDetail.class)
                        .eq(BizPrescriptionDetail::getPrescriptionId, prescriptionId)
                        .and(w -> w.ne(BizPrescriptionDetail::getDetailStatus, DETAIL_RETURNED)
                                .or().isNull(BizPrescriptionDetail::getDetailStatus))
                        .orderByAsc(BizPrescriptionDetail::getId));
        List<IvBottleVO> all = groupBottles(details, Map.of(prescriptionId, head));
        Integer group = normalizeGroup(comboGroup);
        return all.stream()
                .filter(b -> normalizeGroup(b.getComboGroup()).equals(group))
                .findFirst()
                .orElse(null);
    }

    @Override
    public IvChargeItemVO intravenousChargeItem() {
        SysTreatmentItem item = treatmentItemMapper.selectOne(
                Wrappers.lambdaQuery(SysTreatmentItem.class)
                        .eq(SysTreatmentItem::getStationKind, STATION_INFUSION)
                        .like(SysTreatmentItem::getItemName, "静脉输液")
                        .eq(SysTreatmentItem::getStatus, 1)
                        .orderByAsc(SysTreatmentItem::getItemCode)
                        .last("LIMIT 1"));
        if (item == null) {
            return null;
        }
        IvChargeItemVO vo = new IvChargeItemVO();
        vo.setItemId(item.getId());
        vo.setItemCode(item.getItemCode());
        vo.setItemName(item.getItemName());
        vo.setPrice(item.getPrice() == null ? BigDecimal.ZERO : item.getPrice());
        return vo;
    }

    /**
     * 明细 → 瓶：按 (处方ID, 组合组号) 聚合，组内只保留静脉途径的药。
     */
    private List<IvBottleVO> groupBottles(List<BizPrescriptionDetail> details, Map<Long, BizPrescription> headMap) {
        Map<String, List<BizPrescriptionDetail>> grouped = new LinkedHashMap<>();
        for (BizPrescriptionDetail d : details) {
            if (!headMap.containsKey(d.getPrescriptionId()) || !isIntravenous(d.getRoute())) {
                continue;
            }
            String key = d.getPrescriptionId() + "#" + normalizeGroup(d.getComboGroup());
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(d);
        }

        List<IvBottleVO> result = new ArrayList<>();
        for (Map.Entry<String, List<BizPrescriptionDetail>> entry : grouped.entrySet()) {
            List<BizPrescriptionDetail> rows = entry.getValue();
            BizPrescriptionDetail first = rows.get(0);
            BizPrescription head = headMap.get(first.getPrescriptionId());

            IvBottleVO vo = new IvBottleVO();
            vo.setPrescriptionId(head.getId());
            vo.setPrescriptionNo(head.getPrescriptionNo());
            vo.setComboGroup(normalizeGroup(first.getComboGroup()));
            vo.setPatientId(head.getPatientId());
            vo.setPatientNo(head.getPatientNo());
            vo.setPatientName(head.getPatientName());
            vo.setGender(head.getGender());
            vo.setAge(head.getAge());
            vo.setRegistId(head.getRegistId());
            vo.setDeptId(head.getDeptId());
            vo.setDeptName(head.getDeptName());
            vo.setDoctorName(head.getDoctorName());
            vo.setPayTime(head.getPayTime());

            List<IvBottleDrugVO> drugs = new ArrayList<>();
            boolean needSkinTest = false;
            List<String> names = new ArrayList<>();
            for (BizPrescriptionDetail row : rows) {
                IvBottleDrugVO drug = new IvBottleDrugVO();
                drug.setDetailId(row.getId());
                drug.setDrugId(row.getDrugId());
                drug.setDrugName(row.getDrugName());
                drug.setSpecification(row.getSpecification());
                drug.setSingleDosage(row.getSingleDosage());
                drug.setQuantity(row.getQuantity());
                drug.setUnit(row.getUnit());
                drug.setFrequency(row.getFrequency());
                drug.setRoute(row.getRoute());
                drugs.add(drug);
                names.add(row.getDrugName());
                if (Integer.valueOf(1).equals(row.getIsSkinTest())) {
                    needSkinTest = true;
                }
            }
            vo.setDrugs(drugs);
            vo.setDrugSummary(String.join(" + ", names));
            vo.setNeedSkinTest(needSkinTest ? 1 : 0);
            result.add(vo);
        }
        return result;
    }

    private boolean isIntravenous(String route) {
        if (route == null) {
            return false;
        }
        return IV_ROUTE_KEYWORDS.stream().anyMatch(route::contains);
    }

    private Integer normalizeGroup(Integer comboGroup) {
        return comboGroup == null ? 0 : comboGroup;
    }
}