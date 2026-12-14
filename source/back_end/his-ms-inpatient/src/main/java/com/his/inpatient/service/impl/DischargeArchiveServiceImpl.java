package com.his.inpatient.service.impl;

import com.his.common.config.UploadProperties;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.inpatient.dto.DischargeArchiveDTO;
import com.his.inpatient.entity.BizAdmission;
import com.his.inpatient.mapper.BizAdmissionMapper;
import com.his.inpatient.service.DischargeArchiveService;
import com.his.inpatient.vo.DischargeArchiveVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 出院文书归档实现。
 *
 * <p>真实医院的出院资料要留档：打印出来的每份文书同时落一份 PDF，按「住院号/日期」分目录，
 * 病案室、收费处和患者补打都从这份存档取。PDF 用本机 Edge/Chrome 无头模式从同一份 HTML 渲染，
 * 保证纸面和存档版式完全一致；找不到浏览器时退回保存 HTML，至少不丢内容。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DischargeArchiveServiceImpl implements DischargeArchiveService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    /** 本机可用的 Chromium 内核浏览器；生产 Linux 可配 -Dhis.print.browser-path */
    private static final String[] BROWSER_CANDIDATES = {
            "C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe",
            "C:/Program Files/Microsoft/Edge/Application/msedge.exe",
            "C:/Program Files/Google/Chrome/Application/chrome.exe",
            "C:/Program Files (x86)/Google/Chrome/Application/chrome.exe",
            "/usr/bin/google-chrome",
            "/usr/bin/chromium",
            "/usr/bin/chromium-browser"
    };

    private final BizAdmissionMapper admissionMapper;
    private final UploadProperties uploadProperties;

    @Override
    public DischargeArchiveVO archive(DischargeArchiveDTO dto) {
        BizAdmission admission = admissionMapper.selectById(dto.getAdmissionId());
        if (admission == null) {
            throw new BusinessException("住院记录不存在，无法归档");
        }
        String admissionNo = TextUtil.hasText(admission.getAdmissionNo())
                ? admission.getAdmissionNo() : String.valueOf(dto.getAdmissionId());
        String day = LocalDate.now().format(DAY);
        String relativeDir = "uploads/discharge_archive/" + admissionNo + "/" + day;
        File dir = uploadProperties.mkdirsOf(relativeDir);

        String baseName = safeName(dto.getTitle()) + "_" + LocalDateTime.now().format(STAMP);
        Path htmlPath = new File(dir, baseName + ".html").toPath();
        try {
            Files.writeString(htmlPath, dto.getHtml(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new BusinessException("出院文书归档失败：" + e.getMessage());
        }

        Path pdfPath = new File(dir, baseName + ".pdf").toPath();
        if (renderPdf(htmlPath, pdfPath)) {
            deleteQuietly(htmlPath);
            return vo(true, relativeDir + "/" + pdfPath.getFileName(), pdfPath);
        }
        log.warn("未找到可用的 PDF 渲染浏览器，出院文书仅保留 HTML：{}", htmlPath.toAbsolutePath());
        return vo(false, relativeDir + "/" + htmlPath.getFileName(), htmlPath);
    }

    /**
     * 用 Chromium 内核浏览器把 HTML 打成 PDF；成功返回 true。
     */
    private boolean renderPdf(Path htmlPath, Path pdfPath) {
        String browser = resolveBrowser();
        if (browser == null) {
            return false;
        }
        Path profileDir = null;
        try {
            profileDir = Files.createTempDirectory("his-print-");
            List<String> cmd = new ArrayList<>();
            cmd.add(browser);
            cmd.add("--headless");
            cmd.add("--disable-gpu");
            cmd.add("--no-pdf-header-footer");
            cmd.add("--user-data-dir=" + profileDir.toAbsolutePath());
            cmd.add("--print-to-pdf=" + pdfPath.toAbsolutePath());
            cmd.add(htmlPath.toUri().toString());
            Process process = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            boolean finished = process.waitFor(20, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                return false;
            }
            return Files.exists(pdfPath) && Files.size(pdfPath) > 0;
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            log.warn("出院文书转 PDF 失败：{}", e.getMessage());
            return false;
        } finally {
            deleteTree(profileDir);
        }
    }

    private String resolveBrowser() {
        String configured = System.getProperty("his.print.browser-path");
        if (TextUtil.hasText(configured) && new File(configured).exists()) {
            return configured;
        }
        for (String candidate : BROWSER_CANDIDATES) {
            if (new File(candidate).exists()) {
                return candidate;
            }
        }
        return null;
    }

    private DischargeArchiveVO vo(boolean pdf, String relativePath, Path file) {
        DischargeArchiveVO vo = new DischargeArchiveVO();
        vo.setPdf(pdf);
        vo.setPath(relativePath);
        vo.setAbsolutePath(file.toAbsolutePath().toString());
        return vo;
    }

    /** 文件名只留安全字符，避免患者姓名/文书名里的符号把目录打穿 */
    private String safeName(String title) {
        String safe = TextUtil.hasText(title) ? title.replaceAll("[\\\\/:*?\"<>|\\s]+", "_") : "出院文书";
        safe = safe.replaceAll("_+", "_").replaceAll("^_|_$", "");
        return safe.length() > 40 ? safe.substring(0, 40) : safe;
    }

    private void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // 临时 HTML 删不掉不影响归档结果
        }
    }

    private void deleteTree(Path dir) {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (var stream = Files.walk(dir)) {
            stream.sorted(Comparator.reverseOrder()).forEach(this::deleteQuietly);
        } catch (IOException ignored) {
            // 浏览器临时 profile 清理失败不影响归档
        }
    }
}