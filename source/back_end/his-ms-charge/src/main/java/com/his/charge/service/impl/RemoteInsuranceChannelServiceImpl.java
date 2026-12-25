package com.his.charge.service.impl;

import com.his.charge.config.InsuranceProperties;
import com.his.charge.service.InsuranceChannelService;
import com.his.charge.service.InsuranceChannelService.FeeItem;
import com.his.charge.vo.YbPrecheckHitVO;
import com.his.charge.support.InsuranceGatewayClient;
import com.his.charge.support.InsuranceGatewayClient.CancelInput;
import com.his.charge.support.InsuranceGatewayClient.DayBillItem;
import com.his.charge.support.InsuranceGatewayClient.InsReply;
import com.his.charge.support.InsuranceGatewayClient.PersonInfoData;
import com.his.charge.support.InsuranceGatewayClient.PersonInfoInput;
import com.his.charge.support.InsuranceGatewayClient.ReceiptData;
import com.his.charge.support.InsuranceGatewayClient.ReplyException;
import com.his.charge.support.InsuranceGatewayClient.SettleData;
import com.his.charge.support.InsuranceGatewayClient.TransportException;
import com.his.charge.support.InsuranceGatewayClient.TreatyData;
import com.his.charge.support.InsuranceGatewayClient.TreatyInput;
import com.his.charge.support.InsuranceGatewayClient.TreatyItem;
import com.his.common.enums.EncounterTypeEnum;
import com.his.common.enums.InsuredPersonStatusEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.DateFormats;
import com.his.common.util.TextUtil;
import com.his.spi.service.RedisSequenceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 医保前置系统出口（HTTP 实现）：HIS → csmig前置(8091/mig) → csmis医保局端(8090/mss)。
 *
 * <p>本类只声明「交易码 ↔ 接口路径 ↔ 出入参报文类型」，再把类型化回执落成领域对象；HTTP 传输、
 * 国密信封（SM2 签名 + SM4 加密 + csssl 证书链）与报文类型绑定收口在 {@link InsuranceGatewayClient}。
 *
 * <p>参保核验的业务判定留在本类：身份证是实名金标准、姓名与参保卡号双向比对、
 * 平台不可用按未参保处理（fail-closed，不因专线抖动放行医保）。
 *
 * <p>与本地 mock 实现二选一，由配置 {@code his.insurance.channel.mode=remote} 激活。
 * 上游契约见 csmig 的 GatewayController（/gateway/{msgType}），csmig 透传到 csmis。
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "his.insurance.channel.mode", havingValue = "remote")
public class RemoteInsuranceChannelServiceImpl implements InsuranceChannelService {

    /**
     * 上送路径配置里的报文类型占位符，发出前替换为具体 msgType
     */
    private static final String MSG_TYPE_PLACEHOLDER = "{msgType}";

    /**
     * 1101 人员基本信息获取的医保接口编号：参保核验唯一权威来源
     */
    private static final String MSG_TYPE_PERSON_INFO = "1101";

    /**
     * 2208 门诊结算撤销的医保接口编号（对方交易码，与院内报盘类型码值无关）
     */
    private static final String MSG_TYPE_CANCEL = "2208";

    /**
     * 本端失败约定码：请求未发出或没拿到有效回执，与对方 infcode 体系（0=医保侧接受）区分
     */
    private static final Integer INFCODE_LOCAL_FAIL = -1;

    private final InsuranceGatewayClient insuranceGatewayClient;
    private final InsuranceProperties.Paths paths;
    /** 交易清单：各交易的前置路径按编号从清单取，路径只配一处 */
    private final InsuranceProperties.Channel channel;
    private final RedisSequenceService redisSequenceService;

    public RemoteInsuranceChannelServiceImpl(InsuranceGatewayClient insuranceGatewayClient,
                                             InsuranceProperties properties,
                                             RedisSequenceService redisSequenceService) {
        this.insuranceGatewayClient = insuranceGatewayClient;
        this.paths = properties.getChannel().getPaths();
        this.channel = properties.getChannel();
        this.redisSequenceService = redisSequenceService;
    }

    @Override
    public Receipt send(OutboundMessage message) {
        String path = paths.getSend().replace(MSG_TYPE_PLACEHOLDER, message.getMsgType());
        String payload = message.getPayload() == null ? "" : message.getPayload();
        InsReply<ReceiptData> reply;
        try {
            reply = insuranceGatewayClient.post(path, payload, ReceiptData.class);
        } catch (TransportException e) {
            // 平台连不上不抛断业务链路：落一条失败回执，由台账体现，便于重试（与本地 mock 失败语义一致）
            return new Receipt(false, null, null, "医保平台连接失败：" + e.getMessage());
        } catch (ReplyException e) {
            return new Receipt(false, null, e.getRawBody(), "医保平台回执解析失败：" + e.getMessage());
        }
        ReceiptData data = reply.data();
        if (data == null) {
            // 前置机自身报错时回 data=null：失败原因取对方 message，原口径只能报「infcode=-1」把真因吞掉
            return new Receipt(false, null, reply.rawBusiness(),
                    failReason(reply, "医保平台返回失败"));
        }
        if (data.confirmed()) {
            return new Receipt(true, data.receiptNo(), reply.rawData(), null);
        }
        return new Receipt(false, data.receiptNo(), reply.rawData(), dataFailReason(data, "医保平台返回失败"));
    }

    @Override
    public List<RemoteSettlement> queryDayBill(LocalDate billDate) {
        // 逐笔明细走 3202（医药机构费用结算对明细），字段与医保端结算台账一一对应
        InsReply<Map> reply;
        try {
            reply = insuranceGatewayClient.post(channel.pathOf("3202"),
                    Map.of("begn_date", billDate.toString(), "end_date", billDate.toString()), Map.class);
        } catch (TransportException e) {
            // 对账必须让使用方感知平台不可用，不能静默返回空（空会被误判成"本地多出差笔"）
            throw new BusinessException("医保平台对账接口不可用：" + e.getMessage());
        } catch (ReplyException | IllegalArgumentException e) {
            throw new BusinessException("医保平台对账结果解析失败：" + e.getMessage());
        }
        if (!reply.accepted() || reply.data() == null) {
            throw new BusinessException("医保平台对账失败：" + failReason(reply, "3202 无有效回执"));
        }
        return settlementsOf(reply.data());
    }

    @Override
    public RemoteDaySum dayBillSum(LocalDate billDate) {
        // 总账走 3201：一天一行（笔数 + 总额 + 统筹），与 3202 明细合计互为校验
        InsReply<Map> reply;
        try {
            reply = insuranceGatewayClient.post(channel.pathOf("3201"),
                    Map.of("bill_date", billDate.toString()), Map.class);
        } catch (TransportException e) {
            throw new BusinessException("医保平台对总账接口不可用：" + e.getMessage());
        } catch (ReplyException | IllegalArgumentException e) {
            throw new BusinessException("医保平台对总账结果解析失败：" + e.getMessage());
        }
        if (!reply.accepted() || reply.data() == null) {
            throw new BusinessException("医保平台对总账失败：" + failReason(reply, "3201 无有效回执"));
        }
        Object rows = reply.data().get("billlist");
        if (rows instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof Map<?, ?> m) {
            return new RemoteDaySum(intOf(m.get("cnt")), decOf(m.get("total_amount")), decOf(m.get("insurance_pay")));
        }
        return new RemoteDaySum(0, java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO);
    }

    /**
     * 回执 billlist[] → 本地对账行。
     */
    private List<RemoteSettlement> settlementsOf(Map data) {
        Object rows = data.get("billlist");
        List<RemoteSettlement> list = new ArrayList<>();
        if (rows instanceof List<?> billlist) {
            for (Object row : billlist) {
                if (!(row instanceof Map<?, ?> m)) {
                    continue;
                }
                String tradeNo = textOf(m.get("trade_no"));
                String medType = textOf(m.get("med_type"));
                String settleType = textOf(m.get("settle_type"));
                list.add(new RemoteSettlement(tradeNo, textOf(m.get("settlement_no")),
                        decOf(m.get("total_amount")), decOf(m.get("insurance_pay")), textOf(m.get("receipt_no")),
                        textOf(m.get("bill_no")), encounterTypeOf(settleType, medType, tradeNo), medType));
            }
        }
        return list;
    }

    /**
     * 就诊类型：回执 settle_type（OUTP/INP）优先，其次 med_type 首位（1x 门诊 / 2x 住院），
     * 最后按 HIS 交易号后缀（-2207 门诊结算 / -2304 住院结算）兜底。
     * 三类都取不到就返回 null，由对账侧按「类别不明」单独成组，不硬塞进住院。
     */
    private Integer encounterTypeOf(String settleType, String medType, String tradeNo) {
        if ("OUTP".equalsIgnoreCase(settleType)) {
            return EncounterTypeEnum.OUTPATIENT.getCode();
        }
        if ("INP".equalsIgnoreCase(settleType)) {
            return EncounterTypeEnum.INPATIENT.getCode();
        }
        if (TextUtil.hasText(medType)) {
            if (medType.startsWith("2")) {
                return EncounterTypeEnum.INPATIENT.getCode();
            }
            if (medType.startsWith("1")) {
                return EncounterTypeEnum.OUTPATIENT.getCode();
            }
        }
        if (TextUtil.hasText(tradeNo)) {
            if (tradeNo.endsWith("-2207")) {
                return EncounterTypeEnum.OUTPATIENT.getCode();
            }
            if (tradeNo.endsWith("-2304")) {
                return EncounterTypeEnum.INPATIENT.getCode();
            }
        }
        return null;
    }

    private Integer intOf(Object v) {
        if (v == null) {
            return 0;
        }
        try {
            return Integer.valueOf(String.valueOf(v).split("\\.")[0]);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private String textOf(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    private java.math.BigDecimal decOf(Object v) {
        if (v == null) {
            return null;
        }
        try {
            return new java.math.BigDecimal(String.valueOf(v));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public InsuredStatus checkInsured(String insuranceNo, String idCard, String name) {
        // 实名核验口径：主档有身份证 → 身份证是金标准，按身份证查参保（查无即未参保）；
        // 主档无身份证 → 退按医保卡号查参保，命中后比姓名防冒用他人卡号
        boolean byIdCard = TextUtil.hasText(idCard);
        InsReply<PersonInfoData> reply;
        try {
            reply = insuranceGatewayClient.post(channel.pathOf(MSG_TYPE_PERSON_INFO),
                    new PersonInfoInput(nextQueryTradeNo(), byIdCard ? idCard : null,
                            byIdCard ? null : insuranceNo, null),
                    PersonInfoData.class);
        } catch (TransportException e) {
            // 参保状态不可知，按「不可用」返回，结算侧据此拒医保
            return new InsuredStatus(false, false, null, null, "医保平台连接失败：" + e.getMessage());
        } catch (ReplyException e) {
            return new InsuredStatus(false, false, null, null, "医保平台参保查询结果解析失败：" + e.getMessage());
        } catch (IllegalArgumentException e) {
            return new InsuredStatus(false, false, null, null, "医保平台参保查询请求构造失败：" + e.getMessage());
        }
        if (!reply.accepted()) {
            return new InsuredStatus(false, false, null, null, failReason(reply, "医保平台参保查询失败"));
        }
        PersonInfoData data = reply.data();
        if (data == null || !data.accepted()) {
            // 平台原文常把入参回显成「（certno=…，psn_no=…）」，含身份证号且对操作员没意义：
            // 去掉报文参数只留业务结论；查无此人一律收敛成「未参保登记」
            String err = data == null ? null : cleanPlatformMsg(data.errMsg());
            return new InsuredStatus(false, false, null, null, err != null ? err : "未参保登记");
        }
        // 按卡号查询时做姓名比对，防止冒用他人医保卡号
        if (!byIdCard && TextUtil.hasText(name) && !name.equals(data.psnName())) {
            return new InsuredStatus(false, false, null, null,
                    "参保人身份与患者档案不符（姓名不一致），请核对医保卡号或改按自费结算");
        }
        // 按身份证查到参保人后，再比对其参保卡号与患者主档卡号：不一致 = 卡号填错/冒用他人卡号
        String insuredNo = data.psnNo();
        if (byIdCard && TextUtil.hasText(insuredNo) && !insuredNo.equals(insuranceNo)) {
            return new InsuredStatus(false, false, null, null,
                    "医保卡号与参保人身份不符（按身份证查到的参保卡号为 " + insuredNo + "），"
                            + "可能填错或冒用他人卡号，请核对后改按自费结算");
        }
        boolean active = InsuredPersonStatusEnum.isNormal(data.psnStatus());
        InsuredStatus st = new InsuredStatus(true, active, data.insutype(), data.psnName(),
                active ? null : "参保状态为停保（" + (TextUtil.hasText(insuredNo) ? insuredNo : insuranceNo) + "）");
        st.setInsuredArea(data.insuplcName());
        st.setInsuredAdmdvs(data.insuplcAdmdvs());
        st.setOutArea(data.outAreaFlag() != null && data.outAreaFlag() == 1);
        return st;
    }

    @Override
    public TreatyStatus checkTreaty(String insuranceNo, String idCard, String medType, String diseCode) {
        boolean byIdCard = TextUtil.hasText(idCard);
        TreatyStatus st = new TreatyStatus();
        st.setMedType(medType);
        InsReply<TreatyData> reply;
        try {
            reply = insuranceGatewayClient.post(channel.pathOf("2001"),
                    new TreatyInput(nextQueryTradeNo(), byIdCard ? idCard : null,
                            byIdCard ? null : insuranceNo, null, medType, diseCode),
                    TreatyData.class);
        } catch (TransportException e) {
            st.setPlatformUnavailable(true);
            st.setReason("医保平台连接失败：" + e.getMessage());
            return st;
        } catch (ReplyException e) {
            st.setPlatformUnavailable(true);
            st.setReason("医保平台待遇检查结果解析失败：" + e.getMessage());
            return st;
        } catch (IllegalArgumentException e) {
            st.setPlatformUnavailable(true);
            st.setReason("医保平台待遇检查请求构造失败：" + e.getMessage());
            return st;
        }
        if (!reply.accepted()) {
            st.setPlatformUnavailable(true);
            st.setReason(failReason(reply, "医保平台待遇检查失败"));
            return st;
        }
        TreatyData d = reply.data();
        if (d == null || !d.accepted()) {
            st.setPlatformUnavailable(true);
            st.setReason(d == null || !TextUtil.hasText(d.errMsg())
                    ? "医保平台未返回待遇检查结果" : d.errMsg());
            return st;
        }
        st.setOutArea(d.outAreaFlag() != null && d.outAreaFlag() == 1);
        st.setEntitled(d.entitled());
        st.setReason(d.entitled() ? null
                : (TextUtil.hasText(d.trtChkRslt()) ? d.trtChkRslt() : "医保侧返回不享受待遇（未给出原因）"));
        List<TreatyItem> items = d.trtinfo();
        if (items != null && !items.isEmpty()) {
            TreatyItem item = items.get(0);
            st.setFilingType(item.filingType());
            st.setFilingArea(item.filingArea());
            st.setFilingBegin(item.filingBegndate());
            st.setFilingEnd(item.filingEnddate());
            st.setChronicCode(item.chronicCode());
            st.setChronicName(item.chronicName());
            st.setChronicEnd(item.chronicEnddate());
        }
        return st;
    }

    @Override
    public SettleSplit preSettle(SettleRequest request) {
        // 门诊走 2206，住院走 2303；同一套 splits 语义，分开是为了让医保端台账按医疗类别归集
        return callSettle(isInpatient(request) ? channel.pathOf("2303") : channel.pathOf("2206"), request);
    }

    @Override
    public SettleSplit formalSettle(SettleRequest request) {
        return callSettle(isInpatient(request) ? channel.pathOf("2304") : channel.pathOf("2207"), request);
    }

    @Override
    public RegistResult outpatientRegist(RegistRequest request) {
        // 2201 门诊挂号：登记本次门诊就诊，把医保端下发的 mdtrt_id 交给后续 2204/2206/2207 关联
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tradeNo", TextUtil.hasText(request.getTradeNo())
                ? request.getTradeNo()
                : "REG-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")));
        payload.put("regist_no", request.getRegistNo());
        payload.put("certno", request.getIdCard());
        payload.put("psn_no", request.getInsuranceNo());
        payload.put("psn_name", request.getPsnName());
        payload.put("med_type", TextUtil.hasText(request.getMedType()) ? request.getMedType() : "11");
        payload.put("adm_time", request.getVisitTime() == null ? null : request.getVisitTime().format(DateFormats.DATETIME));
        payload.put("dept_name", request.getDeptName());
        payload.put("dr_name", request.getDrName());
        try {
            InsReply<Map> reply = insuranceGatewayClient.post(channel.pathOf("2201"), payload, Map.class);
            Map data = reply.data();
            if (!reply.accepted() || data == null || !Objects.equals(0, num(data.get("infcode")))) {
                String err = data == null ? failReason(reply, "门诊挂号失败") : String.valueOf(data.get("errMsg"));
                return new RegistResult(false, null, null, err);
            }
            Object mdtrtId = data.get("mdtrt_id");
            String id = mdtrtId == null ? null : mdtrtId.toString().trim();
            boolean valid = TextUtil.hasText(id) && !"-".equals(id);
            return new RegistResult(valid, valid ? id : null,
                    data.get("psn_no") == null ? null : String.valueOf(data.get("psn_no")),
                    valid ? null : "医保端未返回就医登记号");
        } catch (Exception e) {
            return new RegistResult(false, null, null, "门诊挂号失败：" + e.getMessage());
        }
    }

    @Override
    public Receipt cancelRegist(String mdtrtId, String certno, String tradeNo, String reason) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tradeNo", TextUtil.hasText(tradeNo) ? tradeNo : "CXREG-" + mdtrtId);
        payload.put("mdtrt_id", mdtrtId);
        payload.put("certno", certno);
        payload.put("reason", reason);
        return postReceipt(channel.pathOf("2202"), payload, "挂号撤销");
    }

    @Override
    public Receipt cancelDetail(String medType, String mdtrtId, String tradeNo, String reason) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tradeNo", TextUtil.hasText(tradeNo) ? tradeNo : "CXDTL-" + mdtrtId);
        payload.put("mdtrt_id", mdtrtId);
        payload.put("reason", reason);
        String code = "21".equals(medType) ? "2302" : "2205";
        return postReceipt(channel.pathOf(code), payload, "明细撤销");
    }

    /**
     * 2203 门诊就诊信息上传：接诊即补诊断/科室/医生，医保端按 mdtrt_id 更新就诊记录。
     */
    @Override
    public Receipt uploadVisit(String mdtrtId, String certno, String deptName, String drName,
                               String diagCode, String diagName, String tradeNo) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tradeNo", TextUtil.hasText(tradeNo) ? tradeNo : "VISIT-" + mdtrtId);
        payload.put("mdtrt_id", mdtrtId);
        payload.put("certno", certno);
        payload.put("med_type", "11");
        payload.put("dept_name", deptName);
        payload.put("dr_name", drName);
        payload.put("diag_code", diagCode);
        payload.put("diag_name", diagName);
        payload.put("adm_time", LocalDateTime.now().format(DateFormats.DATETIME));
        return postReceipt(channel.pathOf("2203"), payload, "就诊信息上传");
    }

    /**
     * 3101 明细审核事前分析：把待结算明细送局端规则库，回命中条数与首条提示。
     */
    @Override
    public Receipt precheck(String medType, String mdtrtId, String certno, String patientName, List<FeeItem> items) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tradeNo", "AUD" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS")));
        payload.put("mdtrt_id", mdtrtId);
        payload.put("med_type", TextUtil.hasText(medType) ? medType : "11");
        payload.put("certno", certno);
        payload.put("psn_name", patientName);
        List<Map<String, Object>> feedetail = new ArrayList<>();
        if (items != null) {
            for (FeeItem item : items) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("med_list_codg", item.getYbCode());
                row.put("med_list_name", item.getName());
                row.put("price", item.getPrice());
                row.put("qty", item.getQty() == null ? 1 : item.getQty());
                feedetail.add(row);
            }
        }
        payload.put("feedetail", feedetail);
        try {
            InsReply<Map> reply = insuranceGatewayClient.post(channel.pathOf("3101"), payload, Map.class);
            Map data = reply.data();
            boolean ok = reply.accepted() && data != null && Objects.equals(0, num(data.get("infcode")));
            if (!ok) {
                return new Receipt(false, null, null,
                        data == null ? failReason(reply, "事前审核失败") : String.valueOf(data.get("errMsg")), null);
            }
            Object cnt = data.get("vola_cnt");
            int hits = cnt == null ? 0 : Integer.parseInt(String.valueOf(cnt));
            // 逐条解 volainfo：只取条数的时代，窗口只看到「命中 3 条」，看不到是哪三个项目、
            // 各涉及多少钱，整改无从下手。明细同时回给调用方落库，事后与局端扣款按 rule_code 对账。
            List<YbPrecheckHitVO> detail = parseViolations(data);
            String warn = hits == 0 ? null
                    : "事前审核命中 " + hits + " 条：" + (detail.isEmpty() ? firstViolation(data) : detail.get(0).getPromptText());
            Receipt receipt = new Receipt(true, null, reply.rawBusiness(), null, warn);
            receipt.setHits(detail);
            return receipt;
        } catch (Exception e) {
            return new Receipt(false, null, null, "事前审核失败：" + e.getMessage(), null);
        }
    }

    /**
     * 解析 3101 volainfo 明细。局端字段名与国标一致（蛇形），本端投影成界面字段。
     * 缺字段的行跳过，不编造占位行——「命中 N 条」与明细条数不一致时以 vola_cnt 为准由调用方提示。
     */
    private List<YbPrecheckHitVO> parseViolations(Map data) {
        Object info = data.get("volainfo");
        if (!(info instanceof List<?> list) || list.isEmpty()) {
            return new ArrayList<>();
        }
        List<YbPrecheckHitVO> rows = new ArrayList<>();
        for (Object row : list) {
            if (!(row instanceof Map<?, ?> m)) {
                continue;
            }
            YbPrecheckHitVO vo = new YbPrecheckHitVO();
            vo.setRuleCode(textOf(m.get("rule_code")));
            vo.setRuleName(textOf(m.get("rule_name")));
            vo.setItemCode(textOf(m.get("med_list_codg")));
            vo.setItemName(textOf(m.get("med_list_name")));
            vo.setPromptText(textOf(m.get("prompt_text")));
            Object amt = m.get("vola_amt");
            if (amt != null && TextUtil.hasText(String.valueOf(amt))) {
                vo.setInvolveAmount(new java.math.BigDecimal(String.valueOf(amt)));
            }
            rows.add(vo);
        }
        return rows;
    }

    /**
     * 5301 人员慢特病备案查询：门诊结算前确认待遇类别（门特 / 普通门诊）。
     * 局端只返已认定、在有效期内的备案，回执里拼成「慢特病备案 N 条：病种、病种」放 warnMsg。
     */
    @Override
    public Receipt queryChronic(String certno, String insuranceNo, String psnName) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tradeNo", "CHR" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS")));
        payload.put("certno", certno);
        payload.put("psn_no", insuranceNo);
        payload.put("psn_name", psnName);
        try {
            InsReply<Map> reply = insuranceGatewayClient.post(channel.pathOf("5301"), payload, Map.class);
            Map data = reply.data();
            boolean ok = reply.accepted() && data != null && Objects.equals(0, num(data.get("infcode")));
            if (!ok) {
                return new Receipt(false, null, null,
                        data == null ? failReason(reply, "慢特病备案查询失败") : String.valueOf(data.get("errMsg")), null);
            }
            List<?> rows = data.get("chronicList") instanceof List<?> list ? list : List.of();
            StringBuilder names = new StringBuilder();
            for (Object row : rows) {
                if (row instanceof Map<?, ?> m) {
                    String name = textOf(m.get("dise_name"));
                    if (TextUtil.hasText(name)) {
                        names.append(names.length() > 0 ? "、" : "").append(name);
                    }
                }
            }
            String warn = rows.isEmpty() ? null : "慢特病备案 " + rows.size() + " 条：" + names;
            return new Receipt(true, null, reply.rawBusiness(), null, warn);
        } catch (Exception e) {
            return new Receipt(false, null, null, "慢特病备案查询失败：" + e.getMessage(), null);
        }
    }

    /**
     * 取首条违规提示（volainfo[0].prompt_text），没有就回命中条数。
     */
    private String firstViolation(Map data) {
        Object info = data.get("volainfo");
        if (info instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof Map<?, ?> first) {
            Object text = first.get("prompt_text");
            if (text == null) {
                text = first.get("rule_name");
            }
            if (text != null) {
                return String.valueOf(text);
            }
        }
        return String.valueOf(data.get("vola_cnt"));
    }

    /**
     * 过程类撤销报文（2202/2205/2302）统一发送：医保端只回 infcode，不涉及资金。
     */
    private Receipt postReceipt(String path, Map<String, Object> payload, String action) {
        try {
            InsReply<Map> reply = insuranceGatewayClient.post(path, payload, Map.class);
            Map data = reply.data();
            boolean ok = reply.accepted() && data != null && Objects.equals(0, num(data.get("infcode")));
            String receiptNo = data == null ? null : String.valueOf(data.getOrDefault("mdtrt_id", payload.get("mdtrt_id")));
            String err = ok ? null : (data == null ? failReason(reply, action + "失败")
                    : String.valueOf(data.get("errMsg")));
            if (!ok) {
                log.warn("[{}] {} 失败 mdtrt_id={} err={}", action, path, payload.get("mdtrt_id"), err);
            }
            Receipt receipt = new Receipt();
            receipt.setSuccess(ok);
            receipt.setReceiptNo(receiptNo);
            receipt.setErrMsg(err);
            return receipt;
        } catch (Exception e) {
            log.warn("[{}] {} 异常 mdtrt_id={} err={}", action, path, payload.get("mdtrt_id"), e.getMessage());
            Receipt receipt = new Receipt();
            receipt.setSuccess(false);
            receipt.setErrMsg(action + "失败：" + e.getMessage());
            return receipt;
        }
    }

    @Override
    public AdmissionResult admInpatient(String insuranceNo, String idCard, String psnName,
                                        LocalDateTime admTime, String deptName, String bedNo,
                                        String drName, String diagCode) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tradeNo", "ADM-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")));
        payload.put("certno", idCard);
        payload.put("psn_no", insuranceNo);
        payload.put("psn_name", psnName);
        payload.put("adm_time", admTime == null ? null : admTime.format(DateFormats.DATETIME));
        payload.put("dept_name", deptName);
        payload.put("bed_no", bedNo);
        payload.put("dr_name", drName);
        payload.put("diag_code", diagCode);
        payload.put("med_type", "21");
        return postAdmission(channel.pathOf("2401"), payload, "入院办理");
    }

    @Override
    public AdmissionResult dchgInpatient(String mdtrtId, String idCard, LocalDateTime dchgTime) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tradeNo", "DCHG-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")));
        payload.put("mdtrt_id", mdtrtId);
        payload.put("certno", idCard);
        payload.put("dchg_time", dchgTime == null ? null : dchgTime.format(DateFormats.DATETIME));
        return postAdmission(channel.pathOf("2402"), payload, "出院办理");
    }

    @Override
    public boolean uploadDetail(String medType, String mdtrtId, String idCard, List<FeeItem> items) {
        String path = "21".equals(medType) ? channel.pathOf("2301") : channel.pathOf("2204");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tradeNo", "DTL-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")));
        payload.put("mdtrt_id", mdtrtId);
        payload.put("certno", idCard);
        payload.put("med_type", medType);
        List<Map<String, Object>> rows = new ArrayList<>();
        if (items != null) {
            for (FeeItem it : items) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("ybCode", it.getYbCode());
                m.put("name", it.getName());
                m.put("payClass", it.getPayClass());
                m.put("selfRatio", it.getSelfRatio());
                m.put("price", it.getPrice());
                m.put("qty", it.getQty());
                rows.add(m);
            }
        }
        payload.put("items", rows);
        try {
            InsReply<Map> reply = insuranceGatewayClient.post(path, payload, Map.class);
            return reply.accepted() && reply.data() != null
                    && Objects.equals(0, num(reply.data().get("infcode")));
        } catch (Exception e) {
            log.warn("[明细上传] {} 失败（不阻断结算）：{}", path, e.getMessage());
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    private AdmissionResult postAdmission(String path, Map<String, Object> payload, String action) {
        try {
            InsReply<Map> reply = insuranceGatewayClient.post(path, payload, Map.class);
            Map data = reply.data();
            if (!reply.accepted() || data == null || !Objects.equals(0, num(data.get("infcode")))) {
                String err = data == null ? failReason(reply, action + "失败") : String.valueOf(data.get("errMsg"));
                return new AdmissionResult(false, null, err);
            }
            Object mdtrtId = data.get("mdtrt_id");
            String id = mdtrtId == null ? null : mdtrtId.toString().trim();
            // 前置对「没有登记号」会回 "-"（与 psn_no=- 同口径），这不是真号，不落库
            return new AdmissionResult(true, TextUtil.hasText(id) && !"-".equals(id) ? id : null, null);
        } catch (Exception e) {
            return new AdmissionResult(false, null, action + "失败：" + e.getMessage());
        }
    }

    private Integer num(Object v) {
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return v == null ? null : Integer.valueOf(v.toString());
        } catch (Exception e) {
            return null;
        }
    }

    private boolean isInpatient(SettleRequest request) {
        return request != null && "2".equals(request.getEncounterType());
    }

    /**
     * 实时结算（2206 预结算 / 2207 正式结算共用）：SettleRequest 交客户端加签加密上送，
     * 回执按 SettleData 绑定后转成费用拆分。平台连不上/返回非 200 时，返回 infcode=-1 且带 errMsg，
     * 由调用方降级为「自费收」。
     */
    private SettleSplit callSettle(String path, SettleRequest request) {
        InsReply<SettleData> reply;
        try {
            reply = insuranceGatewayClient.post(path, request, SettleData.class);
        } catch (TransportException e) {
            boolean uncertain = e.isUncertain();
            SettleSplit err = settleError(request, uncertain
                    ? "医保平台响应超时/连接中断（结果不确定，须先冲正确认再降级）：" + e.getMessage()
                    : "医保平台连接失败：" + e.getMessage());
            err.setUncertain(uncertain);
            return err;
        } catch (ReplyException e) {
            return settleError(request, "医保平台响应解析失败");
        } catch (IllegalArgumentException e) {
            return settleError(request, "医保结算请求序列化失败：" + e.getMessage());
        }
        SettleData d = reply.data();
        if (!reply.accepted() || d == null) {
            return settleError(request, failReason(reply, "医保平台返回失败"));
        }
        SettleSplit split = new SettleSplit();
        split.setInfcode(d.infcode());
        split.setTradeNo(d.tradeNo());
        split.setReceiptNo(d.receiptNo());
        split.setInsuranceType(d.insuranceType());
        split.setName(d.name());
        split.setTotal(d.total());
        split.setInsurancePay(d.insurancePay());
        split.setPersonalAccount(d.personalAccount());
        split.setCashPay(d.cashPay());
        split.setSelfPay(d.selfPay());
        split.setDeductible(d.deductible());
        split.setAccountBalanceAfter(d.accountBalanceAfter());
        split.setWarnMsg(d.warnMsg());
        split.setErrMsg(d.errMsg());
        return split;
    }

    @Override
    public Receipt cancelRealtimeSettle(String origTradeNo, String tradeNo, String reason) {
        return cancelSettleByCode("2208", origTradeNo, tradeNo, reason);
    }

    @Override
    public Receipt cancelInpatientSettle(String origTradeNo, String tradeNo, String reason) {
        return cancelSettleByCode("2305", origTradeNo, tradeNo, reason);
    }

    /**
     * 结算撤销（门诊 2208 / 住院 2305）共用一套收发：报文结构相同，只有交易码不同。
     */
    private Receipt cancelSettleByCode(String msgType, String origTradeNo, String tradeNo, String reason) {
        CancelInput input = new CancelInput(msgType, tradeNo, origTradeNo,
                reason == null ? "HIS 不确定态自动冲正" : reason,
                LocalDateTime.now().format(DateFormats.DATETIME));
        InsReply<ReceiptData> reply;
        try {
            reply = insuranceGatewayClient.post(channel.pathOf(msgType), input, ReceiptData.class);
        } catch (TransportException e) {
            return new Receipt(false, null, null, "医保平台连接失败：" + e.getMessage());
        } catch (ReplyException | IllegalArgumentException e) {
            return new Receipt(false, null, null, "医保平台冲正回执解析失败：" + e.getMessage());
        }
        ReceiptData data = reply.data();
        boolean confirmed = reply.accepted() && data != null && data.confirmed();
        if (confirmed) {
            return new Receipt(true, data.receiptNo(), reply.rawBusiness(), null);
        }
        String errMsg = data == null || data.errMsg() == null ? reply.message() : data.errMsg();
        return new Receipt(false, data == null ? null : data.receiptNo(), reply.rawBusiness(),
                TextUtil.hasText(errMsg) ? errMsg
                        : "医保平台冲正失败（infcode=" + (data == null ? INFCODE_LOCAL_FAIL : data.infcode()) + "）");
    }

    /** 医保查询流水号：YBQ + yyyyMMdd + 4 位序号（1101/2001 只读查询，独立号段，不进结算幂等与对账） */
    private String nextQueryTradeNo() {
        String prefix = "YBQ" + LocalDate.now().format(DateFormats.COMPACT_DATE);
        long seq = redisSequenceService.next("YB_Q");
        return prefix + String.format("%04d", seq);
    }

    /** 本端未拿到有效回执时的失败结果：infcode 置约定码，tradeNo 回填供调用方对账 */
    private SettleSplit settleError(SettleRequest request, String errMsg) {
        SettleSplit err = new SettleSplit();
        err.setInfcode(INFCODE_LOCAL_FAIL);
        err.setTradeNo(request.getTradeNo());
        err.setErrMsg(errMsg);
        return err;
    }

    /**
     * 平台错误文案去技术细节：删掉「（certno=…，psn_no=…）」这类报文参数段（含身份证号，不能落库也不能弹给窗口），
     * 只留业务结论；「查无此人 / 无参保」收敛成「未参保登记」；去完为空返回 null。
     */
    private String cleanPlatformMsg(String msg) {
        if (!TextUtil.hasText(msg)) {
            return null;
        }
        String s = msg.replaceAll("[（(][^（）()]*[=:：][^（）()]*[）)]", "")
                .replaceAll("[，,]{2,}", "，")
                .replaceAll("^[，,、\\s]+|[，,、\\s]+$", "");
        if (!TextUtil.hasText(s)) {
            return null;
        }
        return s.contains("查无此人") || s.contains("无参保") ? "未参保登记" : s;
    }

    /** 通道层失败原因：优先用对方 message，缺失时退回本端缺省文案（带 code 便于排查） */
    private String failReason(InsReply<?> reply, String defaultMsg) {
        return TextUtil.hasText(reply.message())
                ? reply.message() : defaultMsg + "（code=" + reply.code() + "）";
    }

    /** 业务层失败原因：data 段的 errMsg 优先，没有就带出 infcode（0 才是医保侧接受） */
    private String dataFailReason(ReceiptData data, String defaultMsg) {
        return TextUtil.hasText(data.errMsg())
                ? data.errMsg() : defaultMsg + "（infcode=" + data.infcode() + "）";
    }
}
