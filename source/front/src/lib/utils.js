import { clsx } from 'clsx';
import { twMerge } from 'tailwind-merge';
export function cn(...inputs) {
    return twMerge(clsx(inputs));
}

/**
 * 本地日期字符串 yyyy-MM-dd。
 * 禁止用 new Date().toISOString().slice(0,10) —— 那是 UTC，UTC+8 上午 8 点前会取到昨天。
 */
export function localDateStr(date = new Date()) {
    const y = date.getFullYear();
    const m = String(date.getMonth() + 1).padStart(2, '0');
    const d = String(date.getDate()).padStart(2, '0');
    return `${y}-${m}-${d}`;
}

/**
 * 本地时间字符串 HH:mm:ss。
 * 不用 toLocaleTimeString：部分院内浏览器/旧引擎会忽略 Intl 选项，回落成「下午4:21:23」。
 */
export function localTimeStr(date = new Date()) {
    const h = String(date.getHours()).padStart(2, '0');
    const mi = String(date.getMinutes()).padStart(2, '0');
    const s = String(date.getSeconds()).padStart(2, '0');
    return `${h}:${mi}:${s}`;
}

/**
 * 本地日期时间字符串 yyyy-MM-dd HH:mm:ss（墙屏时钟、刷新时间统一口径）。
 */
export function localDateTimeStr(date = new Date()) {
    return `${localDateStr(date)} ${localTimeStr(date)}`;
}

/**
 * 把后端日期串归一到 yyyy-MM-dd：兼容 2026-12-03T09:00、2026-12-03 09:00、2026/12/3。
 * 墙屏「显示 X 排台 / 最近门诊日」拿它兜底，斜杠和不补零的日期一律不上屏。
 */
export function dateOnlyStr(text) {
    const s = String(text ?? '');
    const m = /^(\d{4})[/-](\d{1,2})[/-](\d{1,2})/.exec(s);
    return m ? `${m[1]}-${m[2].padStart(2, '0')}-${m[3].padStart(2, '0')}` : s;
}

/**
 * 金额展示：后端 BigDecimal 可能序列化成 number 也可能成 string，统一两位小数。
 * 空值给「—」，不要给 ¥0.00 —— 那会把"没这行数据"洗成"金额为零"。
 */
export function formatMoney(value) {
    if (value === null || value === undefined || value === '') return '';
    const num = Number(value);
    return Number.isNaN(num) ? String(value) : num.toFixed(2);
}

/**
 * 叫号展示短号：急诊存量队列 queue_no 曾是整张业务单号（JZ2026092600035，15 字符），
 * 叫号大屏 38px 大字下会把患者姓名挤出可视区，队列行/患者条徽章里也最长。
 * 写入侧已改短号「急00035」，这里把存量长号同口径折算 —— 全量急诊号仍在
 * biz_emergency.emergency_no / 挂号单上展示，不丢信息。
 */
export function shortQueueNo(queueNo) {
    const m = /^JZ\d{8}(\d{3,5})$/.exec(queueNo || '');
    return m ? '急' + m[1] : (queueNo || '');
}

/**
 * 时段展示拆成两行：起止都带完整日期「yyyy-MM-dd HH:mm」，止点行前缀箭头。
 * 不用一整串「yyyy-MM-dd HH:mm:ss ~ yyyy-MM-dd HH:mm:ss」—— 41 个字符放进
 * 台账 200px 的列只会被列宽切掉，读者看到的就是"被隐藏的时间"。
 * 止点也保留年月日：跨日（前夜班 16:00–00:00、后夜班 00:00–08:00）时
 * 只留时分会让「→ 00:00」分不清是哪一天的交出。
 */
export function periodEnds(begin, end) {
    const b = String(begin ?? '').slice(0, 16);
    const e = String(end ?? '').slice(0, 16);
    if (!b && !e) return {begin: '—', end: ''};
    if (!b) return {begin: '', end: e};
    if (!e) return {begin: b, end: ''};
    return {begin: b, end: e};
}

/**
 * 字典码值 → 文案（兼容 dictValue/value、dictLabel/label 两种形状）。
 * 命中不了就渲染「未知(n)」，**不回落成第一个选项或任何看似合法的值** ——
 * 回落会把"码值没录对"洗成"某个正常状态"（patient_type / emp_type 都踩过这个坑）。
 */
export function dictLabelText(options, value) {
    if (value === null || value === undefined || value === '') return '';
    const list = Array.isArray(options) ? options : [];
    const hit = list.find(o => String(o.dictValue) === String(value) || String(o.value) === String(value));
    if (!hit) return `未知(${value})`;
    return hit.dictLabel ?? hit.label ?? `未知(${value})`;
}
