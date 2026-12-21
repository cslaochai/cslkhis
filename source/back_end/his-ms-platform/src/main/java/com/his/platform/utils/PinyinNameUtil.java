package com.his.platform.utils;

import net.sourceforge.pinyin4j.PinyinHelper;
import net.sourceforge.pinyin4j.format.HanyuPinyinCaseType;
import net.sourceforge.pinyin4j.format.HanyuPinyinOutputFormat;
import net.sourceforge.pinyin4j.format.HanyuPinyinToneType;
import net.sourceforge.pinyin4j.format.HanyuPinyinVCharType;

/**
 * 登录名生成：姓名全拼（小写，无分隔）。
 *
 * <p>口径来自人事：账号就是「姓名全拼」，重名再加数字后缀，人在登录框一眼能对上是谁。
 * 中文逐字转拼音、多音字取第一读音（姓名场景够用，且转换结果一旦落库就不再变），
 * 英文与数字原样保留小写，其余字符（空格、点号、括号）一律丢掉 ——
 * 登录名只允许 [a-z0-9]，否则 URL、日志、Excel 导出里各有一套转义。
 *
 * <p>只负责「姓 → 拼音串」，重名后缀在 {@code SysUserServiceImpl#uniqueUserName} 里按库查重追加。
 */
public final class PinyinNameUtil {

    private static final HanyuPinyinOutputFormat FORMAT = new HanyuPinyinOutputFormat();

    static {
        FORMAT.setCaseType(HanyuPinyinCaseType.LOWERCASE);
        FORMAT.setToneType(HanyuPinyinToneType.WITHOUT_TONE);
        // ü 走 lv/nv：与现有账号（吕 → lv）一致，键盘直接能敲出来
        FORMAT.setVCharType(HanyuPinyinVCharType.WITH_V);
    }

    private PinyinNameUtil() {
    }

    /**
     * 姓氏多音字定点纠正：pinyin4j 按「第一读音」给，姓氏场合会读错。
     *
     * <p>只收医院里真会遇到的姓（曾/单/解/仇/区/查/朴/覃/缪/尉……），
     * 姓氏只在第一个字生效 —— 名字里的同字按常规读音（「单田芳」的「单」是姓，「单」在名里读 dan）。
     */
    private static final java.util.Map<Character, String> SURNAME_OVERRIDE = buildSurnameOverride();

    private static java.util.Map<Character, String> buildSurnameOverride() {
        java.util.Map<Character, String> m = new java.util.HashMap<>();
        m.put('曾', "zeng");
        m.put('单', "shan");
        m.put('解', "xie");
        m.put('仇', "qiu");
        m.put('区', "ou");
        m.put('查', "zha");
        m.put('朴', "piao");
        m.put('覃', "qin");
        m.put('缪', "miao");
        m.put('尉', "yu");
        m.put('种', "chong");
        m.put('繁', "po");
        m.put('员', "yun");
        m.put('能', "nai");
        m.put('句', "gou");
        return java.util.Map.copyOf(m);
    }

    /**
     * 名字多音字定点纠正（不限位置）：pinyin4j 第一读音与院内习惯读法不一致的常用字。
     *
     * <p>与 {@link #SURNAME_OVERRIDE} 的区别：姓氏表只在首字生效，本表在任何位置生效。
     * 取舍口径 = 库里已有账号的实际拼法（瞿 qu、柏 bai、晟 cheng），改这里等于改「新员工」的账号口径，
     * 老账号不会跟着变，所以加字前先全库比对一遍。
     */
    private static final java.util.Map<Character, String> CHAR_OVERRIDE = buildCharOverride();

    private static java.util.Map<Character, String> buildCharOverride() {
        java.util.Map<Character, String> m = new java.util.HashMap<>();
        m.put('瞿', "qu");
        m.put('柏', "bai");
        m.put('晟', "cheng");
        return java.util.Map.copyOf(m);
    }

    /**
     * 姓名 → 全拼登录名基串。
     *
     * @return 只含 [a-z0-9] 的拼音串；姓名为空或一个可转换字符都没有时返回空串（由调用方决定报错还是兜底）
     */
    public static String toUserNameBase(String realName) {
        if (realName == null || realName.isBlank()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (char ch : realName.trim().toCharArray()) {
            if (ch >= 'a' && ch <= 'z') {
                sb.append(ch);
                first = false;
                continue;
            }
            if (ch >= 'A' && ch <= 'Z') {
                sb.append(Character.toLowerCase(ch));
                first = false;
                continue;
            }
            if (ch >= '0' && ch <= '9') {
                sb.append(ch);
                first = false;
                continue;
            }
            String override = first ? SURNAME_OVERRIDE.get(ch) : null;
            if (override == null) {
                override = CHAR_OVERRIDE.get(ch);
            }
            String[] pinyin = toPinyin(ch);
            if (override != null) {
                sb.append(override);
                first = false;
            } else if (pinyin.length > 0 && pinyin[0] != null && !pinyin[0].isBlank()) {
                sb.append(pinyin[0].toLowerCase());
                first = false;
            }
        }
        return sb.toString();
    }

    private static String[] toPinyin(char ch) {
        try {
            String[] arr = PinyinHelper.toHanyuPinyinStringArray(ch, FORMAT);
            return arr == null ? new String[0] : arr;
        } catch (Exception e) {
            // 非汉字（生僻符号等）pinyin4j 直接抛 BadHanyuPinyinOutputFormatCombination，按「无读音」处理
            return new String[0];
        }
    }
}
