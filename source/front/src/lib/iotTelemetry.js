/**
 * 物联网遥测取值口径（病区监护、病区护理大屏、床位安全共用一份）
 *
 * 最新值来自 TDengine，一条设备一行，指标在 metrics 数组里（{key, value}）；
 * 「离线」的判断全仓统一按 60 秒——模拟器 1 秒一条，真机也远快于这个阈值，
 * 超过 60 秒没有新采样就是设备掉线，不能再把旧值当当前体征展示或告警。
 */

/** 取某设备某个指标的原始值，取不到为 null（0 也是合法值，不能和 null 混） */
export const metricValue = (device, key) => {
  const m = (device?.metrics || []).find((x) => x.key === key)
  return m ? m.value : null
}

/** 数值化：空串/非数字一律 null，避免 0 参与越界判断 */
export const numberValue = (v) => {
  const n = Number(v)
  return v == null || v === '' || !Number.isFinite(n) ? null : n
}

/** 布尔类指标落地口径：true / 'true' / '是' / 1 / '1' 都算真 */
export const truthy = (v) => v === true || v === 'true' || v === '是' || v === 1 || v === '1'

/** 超过 60 秒没有新采样视为离线 */
export const isStale = (d) => {
  if (!d?.ts) return true
  const t = new Date(String(d.ts).replace(' ', 'T')).getTime()
  return !Number.isFinite(t) || Date.now() - t > 60000
}

/** 'yyyy-MM-dd HH:mm:ss' → 'HH:mm:ss' */
export const shortTime = (ts) => (ts ? String(ts).slice(11, 19) : '')

/** 性别码值以 HIS 主系统为准：1-男 2-女 9-未知 */
export const genderText = (g) => (g === 1 ? '男' : g === 2 ? '女' : '')
