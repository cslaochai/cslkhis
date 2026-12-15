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
import com.his.spi.service.SignCertFacadeService;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.vo.ReportPdfFileVO;
import com.his.spi.vo.SignCertBriefVO;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

/**
 * 体检报告 PDF 实现：openpdf + simsun，A4 三线表风格的体检结论页。
 * 文件签名沿用医技报告的软签口径（当前登录人证书 + PIN），元数据落 biz_checkup_report。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CheckupReportPdfServiceImpl implements CheckupReportPdfService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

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

    private byte[] buildPdf(BizCheckupReport report, List<BizCheckupResult> results) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 46, 46, 42, 46);
        PdfWriter.getInstance(document, out);
        document.open();

        Paragraph title = new Paragraph("健康体检报告", titleFont());
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingAfter(6);
        document.add(title);

        Paragraph no = new Paragraph("报告编号：" + report.getReportNo()
                + "    版本：V" + (report.getVersion() == null ? 1 : report.getVersion()), smallFont());
        no.setAlignment(Element.ALIGN_CENTER);
        no.setSpacingAfter(12);
        document.add(no);

        // 基本信息
        PdfPTable info = new PdfPTable(new float[]{1.2f, 2.2f, 1.2f, 2.2f});
        info.setWidthPercentage(100);
        addInfoCell(info, "姓名", report.getPatientName());
        addInfoCell(info, "性别", SysGenderEnum.getLabelOrUnknown(report.getGender()));
        addInfoCell(info, "年龄", report.getAge() == null ? "" : report.getAge() + " 岁");
        addInfoCell(info, "体检日期", report.getCheckupDate() == null ? "" : report.getCheckupDate().format(DATE_FMT));
        addInfoCell(info, "体检编号", report.getRecordNo());
        addInfoCell(info, "体检套餐", report.getPackageName());
        document.add(info);
        document.add(new Paragraph(" ", smallFont()));

        // 结果明细
        PdfPTable table = new PdfPTable(new float[]{3.2f, 1.6f, 1f, 2f, 0.9f});
        table.setWidthPercentage(100);
        headerCell(table, "项目");
        headerCell(table, "结果");
        headerCell(table, "单位");
        headerCell(table, "参考范围");
        headerCell(table, "提示");
        String group = null;
        for (BizCheckupResult r : results) {
            String g = TextUtil.hasText(r.getGroupName()) ? r.getGroupName() : groupLabel(r.getItemType());
            if (!Objects.equals(g, group)) {
                group = g;
                PdfPCell span = new PdfPCell(new Phrase(g, boldFont()));
                span.setColspan(5);
                span.setPadding(4);
                span.setBackgroundColor(new java.awt.Color(240, 244, 248));
                table.addCell(span);
            }
            bodyCell(table, r.getItemName());
            bodyCell(table, r.getResultValue());
            bodyCell(table, r.getUnit());
            bodyCell(table, r.getRefStandard());
            PdfPCell flag = new PdfPCell(new Phrase(flagText(r.getAbnormalFlag()), flagFont(r.getAbnormalFlag())));
            flag.setPadding(3);
            flag.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(flag);
        }
        document.add(table);
        document.add(new Paragraph(" ", smallFont()));

        document.add(section("异常汇总", report.getAbnormalSummary()));
        if (TextUtil.hasText(report.getInfectiousSummary())) {
            document.add(section("防疫/传染病提示", report.getInfectiousSummary()));
        }
        document.add(section("总检结论", report.getConclusion()));
        document.add(section("健康建议", report.getSuggestion()));
        if (TextUtil.hasText(report.getAuditOpinion())) {
            document.add(section("终审意见", report.getAuditOpinion()));
        }

        addSignArea(document, normalFont(),
                "总检医师", TextUtil.trimToEmpty(report.getWriteBy()),
                systemFacadeService.getEmployeeSignImage(report.getWriteById()),
                "终审医生", TextUtil.trimToEmpty(report.getAuditBy()),
                systemFacadeService.getEmployeeSignImage(report.getAuditById()));
        Paragraph time = new Paragraph("签发时间："
                + (report.getIssueTime() == null ? "" : report.getIssueTime().format(DATE_FMT))
                + "        报告编号：" + report.getReportNo(), normalFont());
        time.setSpacingBefore(10);
        document.add(time);
        addSeal(document, "checkup");
        Paragraph tip = new Paragraph("本报告依据本次体检结果出具，如有异常请携带本报告至相应专科复查。", smallFont());
        tip.setSpacingBefore(10);
        document.add(tip);

        document.close();
        return out.toByteArray();
    }

    /**
     * 落款右侧加盖医院公章：负向上偏移压在签发时间行上；公章缺失或渲染失败时静默降级。
     */
    private void addSeal(Document document, String sealKey) {
        byte[] sealBytes = SealImageLoader.getSealBytes(sealKey);
        if (sealBytes == null) {
            return;
        }
        try {
            com.lowagie.text.Image seal = com.lowagie.text.Image.getInstance(sealBytes);
            seal.scaleToFit(110, 110);
            Paragraph p = new Paragraph();
            p.setAlignment(Element.ALIGN_RIGHT);
            p.setSpacingBefore(-30);
            p.add(new com.lowagie.text.Chunk(seal, 0, -24));
            document.add(p);
        } catch (Exception e) {
            log.warn("公章渲染失败，仅保留医师落款", e);
        }
    }

    /**
     * 落款签名区：左右两列，总检医师 / 终检医师。姓名在前，手写笔迹缩小紧跟其后；未维护笔迹仅打印姓名。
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
        // 有笔迹图就只落笔迹（笔迹本身已含姓名，再打一遍姓名会出现「薛秀蓉 薛秀蓉」）；没有笔迹才打印姓名
        if (TextUtil.hasText(image)) {
            try {
                com.lowagie.text.Image signImg = imageOf(image, 44, 13);
                p.add(new com.lowagie.text.Chunk(signImg, 6, -2));
                cell.addElement(p);
                return;
            } catch (Exception e) {
                log.warn("医师笔迹渲染失败，退回仅打印姓名", e);
            }
        }
        p.add(new com.lowagie.text.Phrase(TextUtil.trimToEmpty(name), normalFont));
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
        byte[] bytes = java.util.Base64.getDecoder().decode(base64);
        com.lowagie.text.Image image = com.lowagie.text.Image.getInstance(bytes);
        image.scaleToFit(width, height);
        return image;
    }

    private Paragraph section(String title, String content) throws Exception {
        Paragraph p = new Paragraph(title + "：" + (TextUtil.hasText(content) ? content : "—"), normalFont());
        p.setSpacingBefore(6);
        p.setSpacingAfter(2);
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

    private Font titleFont() throws Exception {
        return new Font(baseFont(), 18, Font.BOLD);
    }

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