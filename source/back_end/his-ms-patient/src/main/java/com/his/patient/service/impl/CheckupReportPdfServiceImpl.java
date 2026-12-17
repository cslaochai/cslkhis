package com.his.patient.service.impl;

import com.his.common.config.UploadProperties;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.CheckupAbnormalFlagEnum;
import com.his.common.enums.SysGenderEnum;
import com.his.common.util.DateFormats;
import com.his.common.util.SealImageLoader;
import com.his.common.util.TextUtil;
import com.his.common.utils.UserUtils;
import com.his.patient.entity.BizCheckupReport;
import com.his.patient.entity.BizCheckupResult;
import com.his.patient.service.CheckupReportPdfService;
import com.his.patient.support.CheckupExamFigureRenderer;
import com.his.spi.service.SignCertFacadeService;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.vo.EmployeeBriefVO;
import com.his.spi.vo.ReportPdfFileVO;
import com.his.spi.vo.SignCertBriefVO;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;
import javax.imageio.ImageIO;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 体检报告 PDF 实现：openpdf + simsun，按「报告单分册」排版。
 *
 * <p>册页顺序（与院内纸质报告一致）：封面 → 总检结论页（含公章）→ 临床检查记录 →
 * 检验报告单一类一页 → 检查（影像）报告单一组一页。</p>
 *
 * <p>文件签名沿用医技报告的软签口径（当前登录人证书 + PIN），元数据落 biz_checkup_report。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CheckupReportPdfServiceImpl implements CheckupReportPdfService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /** 项目类别：检验 / 检查 / 一般（临床科室） */
    private static final int TYPE_LAB = 1;

    private static final int TYPE_EXAM = 2;

    private final SignCertFacadeService signCertFacadeService;

    private final UploadProperties uploadProperties;

    private final SystemFacadeService systemFacadeService;

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public ReportPdfFileVO generate(BizCheckupReport report, List<BizCheckupResult> results, String pin) {
        if (report == null || !TextUtil.hasText(report.getReportNo())) {
            return null;
        }
        try {
            byte[] pdfBytes = buildPdf(report, results == null ? List.of() : results);
            return signAndStore(report.getReportNo(), pdfBytes, pin);
        } catch (Exception e) {
            log.error("体检报告 PDF 生成失败 reportNo={}", report.getReportNo(), e);
            return null;
        }
    }

    // ==================== 渲染 ====================

    /**
     * 两遍渲染：第一遍只为拿到总页数（页脚要写「第 n 页 / 共 N 页」），第二遍正式落字节。
     */
    private byte[] buildPdf(BizCheckupReport report, List<BizCheckupResult> results) throws Exception {
        int totalPages = renderDocument(report, results, null, 0);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        renderDocument(report, results, out, totalPages);
        return out.toByteArray();
    }

    private int renderDocument(BizCheckupReport report, List<BizCheckupResult> results,
                               ByteArrayOutputStream target, int totalPages) throws Exception {
        ByteArrayOutputStream sink = target == null ? new ByteArrayOutputStream() : target;
        Document document = new Document(PageSize.A4, 46, 46, 44, 54);
        PdfWriter writer = PdfWriter.getInstance(document, sink);
        writer.setPageEvent(new PageFooterEvent(baseFont(), totalPages,
                "长沙市麓康医院体检中心 · 报告编号 " + TextUtil.trimToEmpty(report.getReportNo())));
        document.open();

        coverPage(document, report);
        document.newPage();
        conclusionPage(document, writer, report);
        if (hasClinicalItems(results)) {
            document.newPage();
            clinicalPage(document, report, results);
        }

        for (Map.Entry<String, List<BizCheckupResult>> entry : groupOf(results, TYPE_LAB).entrySet()) {
            document.newPage();
            labPage(document, report, entry.getKey(), entry.getValue());
        }
        for (Map.Entry<String, List<BizCheckupResult>> entry : groupOf(results, TYPE_EXAM).entrySet()) {
            document.newPage();
            examPage(document, report, entry.getKey(), entry.getValue());
        }

        // getPageNumber 在 close() 之后会多算 1（尾页收口再 +1），总页数必须在关闭前取
        int pages = writer.getPageNumber();
        document.close();
        return pages;
    }

    /**
     * 封面：院名 + 报告名 + 体检者与套餐要素，纸质报告第一页的观感。
     */
    private void coverPage(Document document, BizCheckupReport report) throws Exception {
        Paragraph hospital = new Paragraph("长沙市麓康医院", new Font(baseFont(), 17, Font.BOLD));
        hospital.setAlignment(Element.ALIGN_CENTER);
        hospital.setSpacingBefore(72);
        document.add(hospital);

        Paragraph name = new Paragraph("健 康 体 检 报 告", new Font(baseFont(), 26, Font.BOLD));
        name.setAlignment(Element.ALIGN_CENTER);
        name.setSpacingBefore(26);
        name.setSpacingAfter(8);
        document.add(name);

        Paragraph no = new Paragraph("报告编号：" + TextUtil.trimToEmpty(report.getReportNo()), smallFont());
        no.setAlignment(Element.ALIGN_CENTER);
        no.setSpacingAfter(46);
        document.add(no);

        PdfPTable info = new PdfPTable(new float[]{1.4f, 2.4f, 1.4f, 2.4f});
        info.setWidthPercentage(74);
        addInfoCell(info, "姓名", report.getPatientName());
        addInfoCell(info, "性别", SysGenderEnum.getLabelOrUnknown(report.getGender()));
        addInfoCell(info, "年龄", report.getAge() == null ? "" : report.getAge() + " 岁");
        addInfoCell(info, "体检日期", report.getCheckupDate() == null ? "" : report.getCheckupDate().format(DATE_FMT));
        addInfoCell(info, "体检编号", report.getRecordNo());
        addInfoCell(info, "体检套餐", report.getPackageName());
        document.add(info);

        Paragraph tip = new Paragraph("本报告依据本次体检结果出具，含总检结论、临床检查记录、检验报告单与检查报告单，"
                + "请连同本册完整保存。", smallFont());
        tip.setAlignment(Element.ALIGN_CENTER);
        tip.setSpacingBefore(80);
        document.add(tip);
    }

    /**
     * 总检结论页：异常汇总 + 结论建议 + 总检/终审落款 + 医院公章（压在签发时间上）。
     * 患者基本信息只在封面展示，本页不再重复。
     */
    private void conclusionPage(Document document, PdfWriter writer, BizCheckupReport report) throws Exception {
        document.add(pageTitle("总检结论"));

        document.add(section("异常提示", report.getAbnormalSummary()));
        if (TextUtil.hasText(report.getInfectiousSummary())) {
            document.add(section("防疫/传染病提示", report.getInfectiousSummary()));
        }
        document.add(section("总检结论", report.getConclusion()));
        document.add(section("健康建议", report.getSuggestion()));

        addSignArea(document, normalFont(),
                "总检医师", TextUtil.trimToEmpty(report.getWriteBy()),
                systemFacadeService.getEmployeeSignImage(report.getWriteById()),
                "终审医生", TextUtil.trimToEmpty(report.getAuditBy()),
                systemFacadeService.getEmployeeSignImage(report.getAuditById()));
        Paragraph time = new Paragraph("签发时间："
                + (report.getIssueTime() == null ? "" : report.getIssueTime().format(DATE_FMT))
                + "        报告编号：" + TextUtil.trimToEmpty(report.getReportNo()), normalFont());
        // 公章必须盖在签发时间这一行上：签发时间先落版，再按落版位置套章
        time.setSpacingBefore(56);
        document.add(time);
        addSealOverIssueTime(document, writer, "checkup");
    }

    /**
     * 临床检查记录页：一般检查、内科、外科、眼科、口腔等「科室一句话所见」，不单独分单。
     * 仅在存在临床科室项目时才生成该页（{@link #hasClinicalItems} 判定）。
     */
    private void clinicalPage(Document document, BizCheckupReport report, List<BizCheckupResult> results) throws Exception {
        document.add(pageTitle("临床检查记录"));
        PdfPTable table = new PdfPTable(new float[]{1.5f, 2.3f, 2.4f, 2.2f});
        table.setWidthPercentage(100);
        headerCell(table, "科室");
        headerCell(table, "检查项目");
        headerCell(table, "检查所见");
        headerCell(table, "结论与建议");
        for (BizCheckupResult r : results) {
            if (!isClinicalItem(r)) {
                continue;
            }
            bodyCell(table, TextUtil.hasText(r.getGroupName()) ? r.getGroupName() : groupLabel(r.getItemType()));
            bodyCell(table, r.getItemName());
            bodyCell(table, r.getResultValue());
            bodyCell(table, TextUtil.hasText(r.getSummaryText()) ? r.getSummaryText() : "无");
        }
        document.add(table);
        Paragraph tip = new Paragraph();
        tip.setSpacingBefore(12);
        tip.add(new Phrase("检查医师：", smallFont()));
        tip.add(new Phrase(TextUtil.trimToEmpty(report.getWriteBy()), smallFont()));
        appendSignImage(tip, employeeSignImage(report.getWriteBy(), report.getWriteById()), 40, 11);
        tip.add(new Phrase("        体检日期：" + (report.getCheckupDate() == null ? "" : report.getCheckupDate().format(DATE_FMT)),
                smallFont()));
        document.add(tip);
    }

    /** 是否存在临床科室检查行（项目类别 3-一般 / 0-空值兜底）。 */
    private boolean hasClinicalItems(List<BizCheckupResult> results) {
        for (BizCheckupResult r : results) {
            if (isClinicalItem(r)) {
                return true;
            }
        }
        return false;
    }

    private boolean isClinicalItem(BizCheckupResult r) {
        return Objects.equals(itemTypeOf(r), 3) || Objects.equals(itemTypeOf(r), 0);
    }

    /**
     * 检验报告单：一类检验一页（血常规、尿常规、生化、免疫…），页脚印检验者与审核者。
     */
    private void labPage(Document document, BizCheckupReport report, String groupName, List<BizCheckupResult> rows)
            throws Exception {
        sheetHeader(document, "检验报告单", groupName);
        document.add(sheetInfo(report));

        PdfPTable table = new PdfPTable(new float[]{3.2f, 1.6f, 1f, 2f, 0.9f});
        table.setWidthPercentage(100);
        headerCell(table, "项目");
        headerCell(table, "结果");
        headerCell(table, "单位");
        headerCell(table, "参考范围");
        headerCell(table, "提示");
        for (BizCheckupResult r : rows) {
            bodyCell(table, r.getItemName());
            PdfPCell value = new PdfPCell(new Phrase(TextUtil.trimToEmpty(r.getResultValue()), flagFont(r.getAbnormalFlag())));
            value.setPadding(3);
            table.addCell(value);
            bodyCell(table, r.getUnit());
            bodyCell(table, r.getRefStandard());
            PdfPCell flag = new PdfPCell(new Phrase(flagText(r.getAbnormalFlag()), flagFont(r.getAbnormalFlag())));
            flag.setPadding(3);
            flag.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(flag);
        }
        document.add(table);
        document.add(sheetFooter(rows, report, "检查医师", "审核医师"));
    }

    /**
     * 检查（影像/功能）报告单：顺序为 检查项目 → 影像示意图 → 检查所见 → 诊断意见，
     * 空项统一落「无」；页脚报告医师 / 审核医师。
     */
    private void examPage(Document document, BizCheckupReport report, String groupName, List<BizCheckupResult> rows)
            throws Exception {
        sheetHeader(document, "检查报告单", groupName);
        document.add(sheetInfo(report));

        StringBuilder finding = new StringBuilder();
        StringBuilder opinion = new StringBuilder();
        for (BizCheckupResult r : rows) {
            if (TextUtil.hasText(r.getResultValue())) {
                if (finding.length() > 0) {
                    finding.append('\n');
                }
                finding.append(TextUtil.trimToEmpty(r.getResultValue()));
                if (Objects.equals(r.getAbnormalFlag(), CheckupAbnormalFlagEnum.ABNORMAL.getCode())) {
                    finding.append("（异常）");
                }
            }
            if (TextUtil.hasText(r.getSummaryText())) {
                if (opinion.length() > 0) {
                    opinion.append('\n');
                }
                opinion.append(TextUtil.trimToEmpty(r.getSummaryText()));
            }
        }
        document.add(labelledBlock("检查项目", groupName));
        addExamFigure(document, groupName);
        document.add(labelledBlock("检查所见", finding.length() == 0 ? "无" : finding.toString()));
        document.add(labelledBlock("诊断意见", opinion.length() == 0 ? "无" : opinion.toString()));
        document.add(sheetFooter(rows, report, "报告医师", "审核医师"));
    }

    /**
     * 检查报告单影像示意图：按组名匹配胸片 / 心电图 / 超声 / 头颅CT，未匹配到类型则不插图。
     */
    private void addExamFigure(Document document, String groupName) throws Exception {
        byte[] png = CheckupExamFigureRenderer.render(groupName);
        if (png == null) {
            return;
        }
        com.lowagie.text.Image fig = com.lowagie.text.Image.getInstance(png);
        fig.scaleToFit(300, 176);
        Paragraph imgLine = new Paragraph();
        imgLine.setAlignment(Element.ALIGN_CENTER);
        imgLine.setSpacingBefore(10);
        imgLine.add(new com.lowagie.text.Chunk(fig, 0, 0));
        document.add(imgLine);
        Paragraph caption = new Paragraph("（影像示意图）",
                new Font(baseFont(), 7.5f, Font.NORMAL, new Color(120, 130, 140)));
        caption.setAlignment(Element.ALIGN_CENTER);
        caption.setSpacingAfter(4);
        document.add(caption);
    }

    /**
     * 单册页眉：院名 + 报告单名 + 组名。
     */
    private void sheetHeader(Document document, String sheetName, String groupName) throws Exception {
        Paragraph hospital = new Paragraph("长沙市麓康医院", new Font(baseFont(), 13, Font.BOLD));
        hospital.setAlignment(Element.ALIGN_CENTER);
        hospital.setSpacingAfter(2);
        document.add(hospital);

        Paragraph title = new Paragraph(sheetName + (TextUtil.hasText(groupName) ? "（" + groupName + "）" : ""),
                new Font(baseFont(), 15, Font.BOLD));
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingAfter(8);
        document.add(title);
    }

    /**
     * 单册患者信息行：姓名 / 性别 / 年龄 / 体检编号 / 体检日期。
     */
    private Paragraph sheetInfo(BizCheckupReport report) throws Exception {
        String text = "姓名：" + TextUtil.trimToEmpty(report.getPatientName())
                + "    性别：" + SysGenderEnum.getLabelOrUnknown(report.getGender())
                + "    年龄：" + (report.getAge() == null ? "—" : report.getAge() + " 岁")
                + "    体检编号：" + TextUtil.trimToEmpty(report.getRecordNo())
                + "    体检日期：" + (report.getCheckupDate() == null ? "" : report.getCheckupDate().format(DATE_FMT));
        Paragraph p = new Paragraph(text, smallFont());
        p.setSpacingAfter(6);
        return p;
    }

    /**
     * 单册页脚：检查/报告医师 + 审核医师（均带手写笔迹）+ 报告时间（仅年月日）。
     */
    private Paragraph sheetFooter(List<BizCheckupResult> rows, BizCheckupReport report,
                                  String reporterLabel, String auditorLabel) throws Exception {
        String reporter = "";
        LocalDateTime reportTime = null;
        for (BizCheckupResult r : rows) {
            if (!TextUtil.hasText(reporter) && TextUtil.hasText(r.getCheckerName())) {
                reporter = r.getCheckerName();
            }
            if (r.getResultTime() != null && (reportTime == null || r.getResultTime().isAfter(reportTime))) {
                reportTime = r.getResultTime();
            }
        }
        String auditor = TextUtil.trimToEmpty(report.getWriteBy());
        Paragraph p = new Paragraph();
        p.setSpacingBefore(14);
        p.add(new Phrase(reporterLabel + "：", smallFont()));
        p.add(new Phrase(TextUtil.hasText(reporter) ? reporter : "—", smallFont()));
        appendSignImage(p, signImageByName(reporter), 40, 11);
        p.add(new Phrase("        " + auditorLabel + "：", smallFont()));
        p.add(new Phrase(TextUtil.hasText(auditor) ? auditor : "—", smallFont()));
        appendSignImage(p, employeeSignImage(report.getWriteBy(), report.getWriteById()), 40, 11);
        p.add(new Phrase("        报告时间：" + (reportTime == null ? "—" : reportTime.format(DATE_FMT)), smallFont()));
        return p;
    }

    /** 姓名落款后紧跟手写笔迹（笔迹缺失时只留打印姓名）。 */
    private void appendSignImage(Paragraph p, String image, int width, int height) {
        if (!TextUtil.hasText(image)) {
            return;
        }
        try {
            com.lowagie.text.Image signImg = imageOf(image, width, height);
            p.add(new com.lowagie.text.Chunk(signImg, 4, -1));
        } catch (Exception e) {
            log.warn("医师笔迹渲染失败，退回仅打印姓名", e);
        }
    }

    /**
     * 按员工ID取档案笔迹；ID 缺失或未维护时按姓名回捞（医技回传的检查医师只落了姓名快照）。
     */
    private String employeeSignImage(String empName, Long employeeId) {
        if (employeeId != null) {
            try {
                String image = systemFacadeService.getEmployeeSignImage(employeeId);
                if (TextUtil.hasText(image)) {
                    return image;
                }
            } catch (Exception e) {
                log.warn("按员工ID {} 取档案笔迹失败", employeeId, e);
            }
        }
        return signImageByName(empName);
    }

    private String signImageByName(String empName) {
        if (!TextUtil.hasText(empName)) {
            return null;
        }
        try {
            List<EmployeeBriefVO> employees = systemFacadeService.listEmployeesByName(empName.trim());
            if (employees == null || employees.isEmpty()) {
                return null;
            }
            return systemFacadeService.getEmployeeSignImage(employees.get(0).getId());
        } catch (Exception e) {
            log.warn("按姓名 {} 取档案笔迹失败", empName, e);
            return null;
        }
    }

    /**
     * 「标签 + 正文」的自定义段块，用于影像所见与诊断意见。
     */
    private Paragraph labelledBlock(String label, String content) throws Exception {
        Paragraph p = new Paragraph();
        p.add(new Phrase(label + "：", boldFont()));
        p.add(new Phrase(content, normalFont()));
        p.setSpacingBefore(8);
        p.setLeading(15f);
        return p;
    }

    private Paragraph pageTitle(String text) throws Exception {
        Paragraph p = new Paragraph(text, new Font(baseFont(), 14, Font.BOLD));
        p.setAlignment(Element.ALIGN_CENTER);
        p.setSpacingAfter(10);
        return p;
    }

    /**
     * 按项目类别分组：组名保序，同组内保持录入顺序。
     */
    private Map<String, List<BizCheckupResult>> groupOf(List<BizCheckupResult> results, int itemType) {
        Map<String, List<BizCheckupResult>> map = new LinkedHashMap<>();
        for (BizCheckupResult r : results) {
            if (!Objects.equals(itemTypeOf(r), itemType)) {
                continue;
            }
            String key = TextUtil.hasText(r.getGroupName()) ? r.getGroupName() : groupLabel(r.getItemType());
            map.computeIfAbsent(key, k -> new ArrayList<>()).add(r);
        }
        return map;
    }

    /**
     * 项目类别归一：空值按「一般检查」处理，避免历史数据漏排。
     */
    private Integer itemTypeOf(BizCheckupResult r) {
        return r.getItemType() == null ? 3 : r.getItemType();
    }

    /**
     * 页脚：报告编号 + 第 n 页 / 共 N 页；每页都排（封面同样计入）。
     */
    private static final class PageFooterEvent extends PdfPageEventHelper {

        private final BaseFont font;

        private final int totalPages;

        private final String left;

        private PageFooterEvent(BaseFont font, int totalPages, String left) {
            this.font = font;
            this.totalPages = totalPages;
            this.left = left;
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            String text = left + "        第 " + writer.getPageNumber() + " 页"
                    + (totalPages > 0 ? " / 共 " + totalPages + " 页" : "");
            ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_CENTER,
                    new Phrase(text, new Font(font, 8f)),
                    (document.left() + document.right()) / 2, document.bottom() - 22, 0);
        }
    }

    /**
     * 在「签发时间」一行上套盖医院公章：按该行落版后的垂直位置绝对定位，章心对准签发时间文字，
     * 透明背景让文字透出；公章缺失或渲染失败时静默降级。
     */
    private void addSealOverIssueTime(Document document, PdfWriter writer, String sealKey) {
        byte[] sealBytes = SealImageLoader.getSealBytes(sealKey);
        if (sealBytes == null) {
            log.warn("印章资源缺失，本次 PDF 未加盖公章 sealKey={}", sealKey);
            return;
        }
        try {
            float size = 96f;
            com.lowagie.text.Image seal = com.lowagie.text.Image.getInstance(sealBytes);
            seal.scaleAbsolute(size, size);
            // 签发时间段落刚落下：verticalPosition 是行底，章心抬到行中线
            float lineBottom = writer.getVerticalPosition(true);
            float centerX = document.left() + 52f;
            float centerY = lineBottom + 5f;
            seal.setAbsolutePosition(centerX - size / 2f, centerY - size / 2f);
            writer.getDirectContent().addImage(seal);
        } catch (Exception e) {
            log.warn("公章渲染失败，仅保留文字落款", e);
        }
    }

    /**
     * 落款签名区：左右两列，总检医师 / 终审医生。有笔迹图就只落笔迹，没有才打印姓名。
     */
    private void addSignArea(Document document, com.lowagie.text.Font normalFont,
                             String reporterLabel, String reporterName, String reporterImage,
                             String auditorLabel, String auditorName, String auditorImage) throws Exception {
        com.lowagie.text.pdf.PdfPTable table = new com.lowagie.text.pdf.PdfPTable(2);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{5.0f, 5.0f});
        com.lowagie.text.pdf.PdfPCell reporterCell = new com.lowagie.text.pdf.PdfPCell();
        fillSignCell(reporterCell, reporterLabel, reporterName, reporterImage, normalFont);
        com.lowagie.text.pdf.PdfPCell auditorCell = new com.lowagie.text.pdf.PdfPCell();
        fillSignCell(auditorCell, auditorLabel, auditorName, auditorImage, normalFont);
        table.addCell(reporterCell);
        table.addCell(auditorCell);
        document.add(table);
    }

    private void fillSignCell(com.lowagie.text.pdf.PdfPCell cell, String label, String name,
                              String image, com.lowagie.text.Font normalFont) throws Exception {
        cell.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        cell.setPadding(6);
        com.lowagie.text.Paragraph p = new com.lowagie.text.Paragraph();
        p.add(new com.lowagie.text.Phrase(label + "：", normalFont));
        p.add(new com.lowagie.text.Phrase(TextUtil.trimToEmpty(name), normalFont));
        // 打印姓名后紧跟手写笔迹（与医技报告落款同口径）
        appendSignImage(p, image, 38, 11);
        cell.addElement(p);
    }

    /**
     * 把 base64 图片（dataURL 或纯 base64）转成 openpdf Image，按宽高缩小适配。
     */
    private com.lowagie.text.Image imageOf(String dataUrl, int width, int height) throws Exception {
        String base64 = dataUrl;
        int idx = dataUrl.indexOf("base64,");
        if (idx >= 0) {
            base64 = dataUrl.substring(idx + "base64,".length());
        }
        byte[] bytes = flattenToWhite(java.util.Base64.getDecoder().decode(base64));
        com.lowagie.text.Image image = com.lowagie.text.Image.getInstance(bytes);
        image.scaleToFit(width, height);
        return image;
    }

    /** 笔迹 PNG 可能带透明底，合成到白底后再进 PDF，避免透明区透出页面底色发虚。 */
    private byte[] flattenToWhite(byte[] pngBytes) throws Exception {
        BufferedImage src = ImageIO.read(new ByteArrayInputStream(pngBytes));
        if (src == null) {
            return pngBytes;
        }
        BufferedImage white = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = white.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, white.getWidth(), white.getHeight());
        g.drawImage(src, 0, 0, null);
        g.dispose();
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        ImageIO.write(white, "png", bos);
        return bos.toByteArray();
    }

    private Paragraph section(String title, String content) throws Exception {
        Paragraph p = new Paragraph();
        p.add(new Phrase(title + "：", boldFont()));
        p.add(new Phrase(TextUtil.hasText(content) ? content : "无", normalFont()));
        p.setSpacingBefore(8);
        p.setLeading(15f);
        return p;
    }

    private String groupLabel(Integer itemType) {
        if (itemType == null) {
            return "体检项目";
        }
        switch (itemType) {
            case 1:
                return "检验";
            case 2:
                return "检查";
            default:
                return "一般检查";
        }
    }

    private String flagText(Integer flag) {
        if (Objects.equals(flag, CheckupAbnormalFlagEnum.ABNORMAL.getCode())) {
            return "↑↓";
        }
        if (Objects.equals(flag, CheckupAbnormalFlagEnum.PENDING.getCode())) {
            return "待查";
        }
        return "";
    }

    private void addInfoCell(PdfPTable table, String label, String value) throws Exception {
        PdfPCell labelCell = new PdfPCell(new Phrase(label, boldFont()));
        labelCell.setPadding(4);
        labelCell.setBackgroundColor(new java.awt.Color(246, 248, 250));
        table.addCell(labelCell);
        PdfPCell valueCell = new PdfPCell(new Phrase(TextUtil.trimToEmpty(value), normalFont()));
        valueCell.setPadding(4);
        table.addCell(valueCell);
    }

    private void headerCell(PdfPTable table, String text) throws Exception {
        PdfPCell cell = new PdfPCell(new Phrase(text, boldFont()));
        cell.setPadding(4);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setBackgroundColor(new java.awt.Color(232, 238, 244));
        table.addCell(cell);
    }

    private void bodyCell(PdfPTable table, String text) throws Exception {
        PdfPCell cell = new PdfPCell(new Phrase(TextUtil.trimToEmpty(text), normalFont()));
        cell.setPadding(3);
        table.addCell(cell);
    }

    // ==================== 签名落盘 ====================

    private ReportPdfFileVO signAndStore(String reportNo, byte[] pdfBytes, String pin) throws Exception {
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null || user.getEmployeeId() == null) {
            throw new com.his.common.exception.BusinessException("体检报告签名失败：取不到当前登录用户");
        }
        SignCertBriefVO cert = signCertFacadeService.ensureActiveCert(
                user.getEmployeeId(), user.getRealName(), user.getDeptId(), user.getDeptName());

        String hash = sha256Hex(pdfBytes);
        String signValue = signCertFacadeService.signWithCert(cert.getId(), "SHA-256:" + hash, pin);

        String dateDir = LocalDate.now().format(DateFormats.COMPACT_DATE);
        String fileName = reportNo + ".pdf";
        String relativePath = "uploads/checkup_pdf/" + dateDir + "/" + fileName;
        File dir = uploadProperties.mkdirsOf("uploads/checkup_pdf/" + dateDir);
        Files.write(new File(dir, fileName).toPath(), pdfBytes);
        signCertFacadeService.markCertUsed(cert.getId(), LocalDateTime.now());

        ReportPdfFileVO vo = new ReportPdfFileVO();
        vo.setRelativePath(relativePath);
        vo.setFileHash(hash);
        vo.setSignValue(signValue);
        vo.setCertId(cert.getId());
        vo.setSignedTime(LocalDateTime.now());
        return vo;
    }

    private String sha256Hex(byte[] bytes) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hashed = digest.digest(bytes);
        StringBuilder sb = new StringBuilder(hashed.length * 2);
        for (byte b : hashed) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }

    // ==================== 字体 ====================

    private Font boldFont() throws Exception {
        return new Font(baseFont(), 9.5f, Font.BOLD);
    }

    private Font normalFont() throws Exception {
        return new Font(baseFont(), 9.5f, Font.NORMAL);
    }

    private Font smallFont() throws Exception {
        return new Font(baseFont(), 8.5f, Font.NORMAL);
    }

    private Font flagFont(Integer flag) throws Exception {
        if (Objects.equals(flag, CheckupAbnormalFlagEnum.ABNORMAL.getCode())) {
            return new Font(baseFont(), 9.5f, Font.BOLD, java.awt.Color.RED);
        }
        return normalFont();
    }

    private BaseFont baseFont() throws Exception {
        return BaseFont.createFont("C:/Windows/Fonts/simsun.ttc,0", "Identity-H", BaseFont.EMBEDDED);
    }
}