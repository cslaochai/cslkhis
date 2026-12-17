/**
 * 门诊治疗室（G19，/treatment-station）页面与其弹框组件共用的口径小工具。
 * 实现逐字来自 TreatmentStationView 原定义，拆分弹框组件后收口到这里，禁止各处再抄第二份。
 */

export const EXEC = {PENDING: 0, DONE: 1, CANCELLED: 2};
export const CHARGE = {NONE: 0, DONE: 1, FAIL: 2, NA: 3, REVERSED: 4};
/**
 * 门诊治疗室工位类别（OpdStationKindEnum.TREATMENT）。
 * 本页只做治疗室项目：项目下拉与后端开单校验都按这个码值收口，
 * 注射/输液/采血分别归注射室(4)/输液室(3)/采血室(5)。
 */
export const STATION_KIND_TREATMENT = 7;
export const execTag = (s) => (Number(s) === EXEC.DONE ? 'success' : Number(s) === EXEC.CANCELLED ? 'info' : 'warning');
export const chargeTag = (s) => (Number(s) === CHARGE.DONE ? 'success'
    : Number(s) === CHARGE.FAIL ? 'danger' : Number(s) === CHARGE.NA ? 'info' : '');
export const money = (v) => (v === null || v === undefined ? '' : `¥${Number(v).toFixed(2)}`);
export const fmtTime = (t) => (t ? String(t).replace('T', ' ').slice(0, 16) : '');
export const today = (() => {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
})();
