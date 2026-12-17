package com.his.patient.support;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * 检查（影像）报告单示意图渲染：按检查项目/组名匹配胸片、心电图、超声、头颅CT，
 * 用 Graphics2D 程序化绘制灰阶示意图（无文字、无外部资源），仅用于报告单版式观感，不代表真实检查影像。
 */
public final class CheckupExamFigureRenderer {

    private static final int W = 560;

    private static final int H = 330;

    private CheckupExamFigureRenderer() {
    }

    /**
     * @param source 检查项目/组名（如「胸部DR正侧位」「常规心电图」「腹部彩超」）
     * @return PNG 字节；未匹配到示意图类型时返回 null
     */
    public static byte[] render(String source) {
        if (source == null || source.isEmpty()) {
            return null;
        }
        try {
            if (source.contains("心电")) {
                return png(drawEcg());
            }
            if (source.contains("超声") || source.contains("彩超")) {
                return png(drawUltrasound());
            }
            if (source.contains("胸")) {
                return png(drawChest());
            }
            if (source.contains("头") || source.contains("颅") || source.contains("脑")) {
                return png(drawSkullCt());
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    // ==================== 胸部正位（轮廓示意） ====================

    private static BufferedImage drawChest() {
        BufferedImage img = newCanvas(Color.WHITE);
        Graphics2D g = img.createGraphics();
        hints(g);

        Path2D body = new Path2D.Double();
        body.moveTo(238, 24);
        body.lineTo(236, 70);
        body.curveTo(210, 78, 152, 84, 122, 112);
        body.curveTo(98, 136, 102, 200, 114, 252);
        body.curveTo(120, 282, 152, 298, 200, 302);
        body.lineTo(360, 302);
        body.curveTo(408, 298, 440, 282, 446, 252);
        body.curveTo(458, 200, 462, 136, 438, 112);
        body.curveTo(408, 84, 350, 78, 324, 70);
        body.lineTo(322, 24);
        body.closePath();
        g.setColor(new Color(243, 246, 249));
        g.fill(body);
        g.setColor(new Color(154, 168, 184));
        g.setStroke(new BasicStroke(2f));
        g.draw(body);

        // 双肺野
        g.setColor(new Color(219, 228, 238));
        g.fill(lungPath(false));
        g.fill(lungPath(true));
        g.setColor(new Color(154, 168, 184));
        g.setStroke(new BasicStroke(1.6f));
        g.draw(lungPath(false));
        g.draw(lungPath(true));

        // 气管与主支气管
        g.setColor(new Color(159, 174, 190));
        g.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(280, 20, 280, 100);
        g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(280, 98, 254, 124);
        g.drawLine(280, 98, 306, 124);

        // 心影（偏患者左侧 = 画面右侧）
        Path2D heart = new Path2D.Double();
        heart.moveTo(272, 152);
        heart.curveTo(300, 140, 334, 156, 346, 190);
        heart.curveTo(354, 216, 340, 248, 312, 260);
        heart.curveTo(294, 268, 276, 262, 268, 248);
        heart.curveTo(262, 220, 264, 178, 272, 152);
        heart.closePath();
        g.setColor(new Color(195, 206, 219));
        g.fill(heart);
        g.setColor(new Color(140, 155, 172));
        g.setStroke(new BasicStroke(1.6f));
        g.draw(heart);

        // 膈面
        g.setColor(new Color(143, 160, 179));
        g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D diaphragm = new Path2D.Double();
        diaphragm.moveTo(136, 274);
        diaphragm.quadTo(200, 246, 268, 276);
        diaphragm.moveTo(292, 276);
        diaphragm.quadTo(360, 246, 424, 274);
        g.draw(diaphragm);

        // 肋骨（裁剪在胸廓轮廓内）
        Shape oldClip = g.getClip();
        g.clip(body);
        g.setColor(new Color(168, 182, 198));
        g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 7; i++) {
            int y = 116 + i * 20;
            Path2D ribLeft = new Path2D.Double();
            ribLeft.moveTo(272, y);
            ribLeft.quadTo(190, y - 14, 146, y + 34);
            g.draw(ribLeft);
            Path2D ribRight = new Path2D.Double();
            ribRight.moveTo(288, y);
            ribRight.quadTo(370, y - 14, 414, y + 34);
            g.draw(ribRight);
        }
        g.setClip(oldClip);

        // 脊柱
        g.setStroke(new BasicStroke(1.4f));
        for (int i = 0; i < 8; i++) {
            int y = 112 + i * 21;
            RoundRectangle2D v = new RoundRectangle2D.Double(272, y, 16, 16, 3, 3);
            g.setColor(new Color(226, 232, 240));
            g.fill(v);
            g.setColor(new Color(154, 168, 184));
            g.draw(v);
        }

        // 锁骨
        g.setColor(new Color(143, 160, 179));
        g.setStroke(new BasicStroke(4.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D clav = new Path2D.Double();
        clav.moveTo(272, 100);
        clav.quadTo(216, 78, 156, 90);
        clav.moveTo(288, 100);
        clav.quadTo(344, 78, 404, 90);
        g.draw(clav);

        drawFrame(g, new Color(203, 213, 225));
        g.dispose();
        return img;
    }

    private static Path2D lungPath(boolean right) {
        Path2D p = new Path2D.Double();
        if (!right) {
            p.moveTo(262, 106);
            p.curveTo(212, 98, 164, 112, 152, 152);
            p.curveTo(142, 194, 150, 240, 194, 268);
            p.curveTo(224, 286, 250, 282, 262, 266);
        } else {
            p.moveTo(298, 106);
            p.curveTo(348, 98, 396, 112, 408, 152);
            p.curveTo(418, 194, 410, 240, 366, 268);
            p.curveTo(336, 286, 310, 282, 298, 266);
        }
        p.closePath();
        return p;
    }

    // ==================== 心电图波形 ====================

    private static BufferedImage drawEcg() {
        BufferedImage img = newCanvas(new Color(255, 250, 250));
        Graphics2D g = img.createGraphics();
        hints(g);

        // 心电图纸网格：小格 10px、大格 50px
        for (int x = 10; x <= W - 10; x += 10) {
            boolean major = (x - 10) % 50 == 0;
            g.setColor(major ? new Color(240, 176, 184) : new Color(250, 222, 226));
            g.setStroke(new BasicStroke(major ? 1.1f : 0.7f));
            g.drawLine(x, 8, x, H - 8);
        }
        for (int y = 18; y <= H - 8; y += 10) {
            boolean major = (y - 18) % 50 == 0;
            g.setColor(major ? new Color(240, 176, 184) : new Color(250, 222, 226));
            g.setStroke(new BasicStroke(major ? 1.1f : 0.7f));
            g.drawLine(8, y, W - 8, y);
        }

        // 心电波形：连续 4 个心动周期（P-QRS-T）
        g.setColor(new Color(30, 41, 59));
        g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D wave = new Path2D.Double();
        int baseline = 196;
        int period = 124;
        boolean started = false;
        for (int x = 22; x <= W - 22; x++) {
            double t = ((x - 22) % period) / (double) period;
            double y = baseline + ecgOffset(t);
            if (!started) {
                wave.moveTo(x, y);
                started = true;
            } else {
                wave.lineTo(x, y);
            }
        }
        g.draw(wave);

        drawFrame(g, new Color(203, 213, 225));
        g.dispose();
        return img;
    }

    private static double ecgOffset(double t) {
        if (t < 0.10) {
            return 0;
        }
        if (t < 0.22) {
            return -11 * Math.sin(Math.PI * (t - 0.10) / 0.12);
        }
        if (t < 0.30) {
            return 0;
        }
        if (t < 0.33) {
            return 9 * ((t - 0.30) / 0.03);
        }
        if (t < 0.36) {
            return 9 - 99 * ((t - 0.33) / 0.03);
        }
        if (t < 0.39) {
            return -90 + 118 * ((t - 0.36) / 0.03);
        }
        if (t < 0.43) {
            return 28 - 28 * ((t - 0.39) / 0.04);
        }
        if (t < 0.55) {
            return 0;
        }
        if (t < 0.78) {
            return -24 * Math.sin(Math.PI * (t - 0.55) / 0.23);
        }
        return 0;
    }

    // ==================== 超声（扇形声窗） ====================

    private static BufferedImage drawUltrasound() {
        BufferedImage img = newCanvas(new Color(8, 13, 24));
        Graphics2D g = img.createGraphics();
        hints(g);

        double apexX = 280;
        double apexY = 40;
        double radius = 262;
        double half = Math.toRadians(58);
        Path2D sector = new Path2D.Double();
        sector.moveTo(apexX, apexY);
        for (double a = -half; a <= half; a += Math.toRadians(2)) {
            sector.lineTo(apexX + radius * Math.sin(a), apexY + radius * Math.cos(a));
        }
        sector.closePath();
        g.setPaint(new GradientPaint(280, 40, new Color(38, 52, 74), 280, 300, new Color(14, 24, 40)));
        g.fill(sector);
        g.setColor(new Color(100, 116, 139));
        g.setStroke(new BasicStroke(1.4f));
        g.draw(sector);

        // 组织回声点（固定种子，保证每次渲染一致）
        Random rnd = new Random(20261217L);
        Shape oldClip = g.getClip();
        g.clip(sector);
        for (int i = 0; i < 520; i++) {
            double a = (rnd.nextDouble() * 2 - 1) * half;
            double r = 40 + rnd.nextDouble() * (radius - 50);
            double px = apexX + r * Math.sin(a);
            double py = apexY + r * Math.cos(a);
            int gray = 120 + rnd.nextInt(120);
            g.setColor(new Color(gray, gray, gray, 40 + rnd.nextInt(70)));
            double sz = 1.5 + rnd.nextDouble() * 3.0;
            g.fill(new Ellipse2D.Double(px, py, sz, sz * 0.7));
        }
        // 脏器轮廓高回声带
        g.setColor(new Color(210, 220, 232, 170));
        g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D band = new Path2D.Double();
        boolean started = false;
        for (double a = -half + 0.12; a <= half - 0.12; a += 0.05) {
            double px = 280 + 150 * Math.sin(a);
            double py = apexY + 150 * Math.cos(a);
            if (!started) {
                band.moveTo(px, py);
                started = true;
            } else {
                band.lineTo(px, py);
            }
        }
        g.draw(band);
        g.setClip(oldClip);

        // 右侧深度标尺
        g.setColor(new Color(148, 163, 184));
        g.setStroke(new BasicStroke(1.4f));
        for (int i = 0; i < 7; i++) {
            int y = 74 + i * 38;
            g.drawLine(514, y, i % 2 == 0 ? 530 : 522, y);
        }

        drawFrame(g, new Color(51, 65, 85));
        g.dispose();
        return img;
    }

    // ==================== 头颅 CT（轴位截面） ====================

    private static BufferedImage drawSkullCt() {
        BufferedImage img = newCanvas(new Color(6, 10, 16));
        Graphics2D g = img.createGraphics();
        hints(g);

        // 头部软组织轮廓
        g.setColor(new Color(31, 41, 55));
        g.fill(new Ellipse2D.Double(84, 26, 392, 286));
        // 颅骨环
        g.setColor(new Color(226, 232, 240));
        g.fill(new Ellipse2D.Double(112, 46, 336, 246));
        g.setColor(new Color(17, 24, 39));
        g.fill(new Ellipse2D.Double(130, 64, 300, 210));
        // 脑实质
        g.setColor(new Color(107, 114, 128));
        g.fill(new Ellipse2D.Double(134, 68, 292, 202));
        // 脑室（对称低密度影）
        g.setColor(new Color(31, 41, 55));
        Path2D ventLeft = new Path2D.Double();
        ventLeft.moveTo(272, 150);
        ventLeft.curveTo(258, 138, 236, 140, 232, 156);
        ventLeft.curveTo(230, 170, 250, 176, 268, 170);
        ventLeft.closePath();
        g.fill(ventLeft);
        Path2D ventRight = new Path2D.Double();
        ventRight.moveTo(288, 150);
        ventRight.curveTo(302, 138, 324, 140, 328, 156);
        ventRight.curveTo(330, 170, 310, 176, 292, 170);
        ventRight.closePath();
        g.fill(ventRight);
        // 大脑镰（中线）
        g.setColor(new Color(209, 213, 219));
        g.setStroke(new BasicStroke(2f));
        g.drawLine(280, 74, 280, 264);
        // 脑沟回纹理
        g.setColor(new Color(156, 163, 175, 120));
        g.setStroke(new BasicStroke(1.2f));
        for (int i = 0; i < 4; i++) {
            int yy = 104 + i * 34;
            g.drawLine(150 + i * 6, yy, 226, yy + 12);
            g.drawLine(410 - i * 6, yy, 334, yy + 12);
        }
        // 颅骨外环描边
        g.setColor(new Color(248, 250, 252));
        g.setStroke(new BasicStroke(2.4f));
        g.draw(new Ellipse2D.Double(112, 46, 336, 246));

        drawFrame(g, new Color(51, 65, 85));
        g.dispose();
        return img;
    }

    // ==================== 公共 ====================

    private static BufferedImage newCanvas(Color bg) {
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(bg);
        g.fillRect(0, 0, W, H);
        g.dispose();
        return img;
    }

    private static void hints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    }

    private static void drawFrame(Graphics2D g, Color color) {
        g.setColor(color);
        g.setStroke(new BasicStroke(1.5f));
        g.draw(new RoundRectangle2D.Double(2, 2, W - 4, H - 4, 10, 10));
    }

    private static byte[] png(BufferedImage img) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }
}