<template>
  <div class="board" :class="{'board--wall': isWall}">
    <header class="board-head">
      <div class="board-title">
        <h1>病区护理大屏</h1>
        <p class="board-sub">{{ deptName }} · {{ wardLabel }} · 数据截至 {{ lastRefresh || '—' }}</p>
      </div>
      <div class="board-tools">
        <el-select
            v-model="deptId"
            class="board-select"
            filterable
            placeholder="选择科室"
            size="small"
            @change="onDeptChange"
        >
          <el-option
              v-for="d in deptOptions"
              :key="d.id"
              :label="d.deptName"
              :value="String(d.id)"
          />
        </el-select>
        <el-select v-model="wardId" class="board-select" placeholder="全部病区" size="small">
          <el-option label="全部病区" value="ALL"/>
          <el-option
              v-for="w in wardOptions"
              :key="w.wardId"
              :label="w.wardName"
              :value="String(w.wardId)"
          />
        </el-select>
        <span class="board-clock">{{ clock }}</span>
      </div>
    </header>

    <main class="board-main">
      <aside class="board-side board-side-left">
        <section class="panel">
          <h3>病区概览</h3>
          <div class="kpi-grid">
            <div v-for="kpi in kpis" :key="kpi.label" class="kpi">
              <span>{{ kpi.label }}</span>
              <b :class="{danger: kpi.danger && kpi.value > 0}">{{ kpi.value }}</b>
            </div>
          </div>
        </section>

        <section class="panel">
          <h3>需关注 <em>{{ attention.length }}</em></h3>
          <ul v-if="attention.length" class="attention-list">
            <li v-for="(item, i) in attention" :key="i" :class="'lv-' + item.level">
              <b>{{ item.bedNo }} 床</b>
              <span>{{ item.text }}</span>
            </li>
          </ul>
          <p v-else class="panel-empty">当前无体征/离床/设备异常</p>
        </section>

        <section class="panel">
          <h3>未处理设备告警 <em>{{ events.length }}</em></h3>
          <ul v-if="events.length" class="event-list">
            <li v-for="ev in events" :key="ev.id">
              <span class="ev-time">{{ shortTime(ev.ts || ev.eventTime || ev.createTime) }}</span>
              <div class="ev-main">
                <span class="ev-text">{{ ev.eventCodeText || ev.eventCode }}</span>
                <span v-if="alarmLocation(ev)" class="ev-loc">{{ alarmLocation(ev) }}</span>
              </div>
            </li>
          </ul>
          <p v-else class="panel-empty">近两小时无未处理告警</p>
        </section>
      </aside>

      <section class="board-wall">
        <p v-if="loadError" class="board-empty">{{ loadError }}</p>
        <p v-else-if="!loading && !occupiedGroups.length" class="board-empty">该病区当前无在院患者</p>

        <template v-else>
          <div v-for="ward in occupiedGroups" :key="ward.key" class="ward-block">
            <div class="ward-head">
              <h2>{{ ward.wardName }}</h2>
              <span class="ward-meta">在院 {{ ward.cards.length }} / {{ ward.bedCount }} 床</span>
            </div>
            <div class="bed-grid">
            <article
                v-for="card in ward.cards"
                :key="card.bedId"
                :class="['bed-card', card.alarmLevel ? 'is-' + card.alarmLevel : '']"
                :title="`查看 ${card.bedNo} 床 ${card.patientName} 的明细`"
                @click="openDetail(card)"
            >
              <div class="bed-top">
                <span class="bed-no">{{ card.bedNo }}</span>
                <span class="bed-tags">
                  <em v-if="card.critical" class="tag tag-danger">危重</em>
                  <em v-if="card.nursingLevelText" class="tag">{{ card.nursingLevelText }}护理</em>
                  <em v-if="card.pumpCount" class="tag tag-pump">泵 {{ card.pumpCount }}</em>
                </span>
              </div>

              <p class="bed-patient">
                <b>{{ card.patientName }}</b>
                <span>{{ card.genderText }}{{ card.age ? ' · ' + card.age + '岁' : '' }}</span>
              </p>
              <p class="bed-sub">
                <template v-if="card.admitDays != null">住院 {{ card.admitDays }} 天 · </template>{{ card.doctorName || '未指定医生' }}
              </p>
              <p v-if="card.allergyHistory" class="bed-allergy">过敏：{{ card.allergyHistory }}</p>

              <div v-if="card.vitals.length" class="vitals">
                <div v-for="v in card.vitals" :key="v.label" class="vital" :class="{bad: v.bad}">
                  <span>{{ v.label }}</span>
                  <b>{{ v.value }}</b>
                </div>
              </div>

              <p v-if="card.deviceText" class="bed-device">{{ card.deviceText }}</p>
            </article>
            </div>
          </div>
        </template>
      </section>
    </main>

    <!-- 下钻：点床位卡进患者明细，弹框只承载「这一床的细节」，不切整页 -->
    <WardBoardDetail
        v-model="detailVisible"
        :card="detailCard"
        :events="detailEvents"
    />
  </div>
</template>

<script setup>
/**
 * 病区护理大屏（护士站墙上那台，不是坐在电脑前用的页面）
 *
 * 三条口径：
 *  1. 一屏只服务一个病区：科室/病区从 URL（?deptId=&wardId=）带进来，缺省取本人授权的第一个住院科室；
 *  2. 每一格都有真实来源：床位/患者来自 getBedMap，心率/呼吸/体动/翻身来自床垫最新遥测，
 *     血氧来自床旁监护仪，泵数来自「在用绑定」，告警来自 biz_iot_event 未处理清单；
 *     没有数据源的模块宁可不做，不拿假数字填版面；
 *  3. 30 秒静默刷新，失败保留上一帧（大屏最忌讳每轮弹一次错误把画面盖掉）。
 */
import {computed, onMounted, onUnmounted, ref} from 'vue';
import {useRoute} from 'vue-router';
import WardBoardDetail from './WardBoardDetail.vue';
import {getBedMap} from '@/api/inpatient';
import {iotActiveBinds, iotDeviceSelectList, iotEventListPage, iotLatestList} from '@/api/iot';
import {deviceMatchesBed} from '@/lib/iotBedMatch';
import {genderText, isStale, metricValue, numberValue, shortTime, truthy} from '@/lib/iotTelemetry';
import {flattenDeptTree, loadDeptTreeOptions} from '@/lib/deptOptions';
import {localDateTimeStr, localTimeStr} from '@/lib/utils';

const REFRESH_MS = 30000;
/** 体征阈值与病区患者监护/床位安全同一套，避免同一个人在两屏上判定不同 */
const HR_MIN = 50;
const HR_MAX = 110;
const RR_MIN = 8;
const RR_MAX = 26;
const SPO2_MIN = 93;

const route = useRoute();
/** 墙屏直开（/board/ward，无 Header）与工作区内页（/screens/ward）只差一屏高度 */
const isWall = !!route.meta?.standalone;
const deptOptions = ref([]);
const deptId = ref('');
const wardId = ref('ALL');
const beds = ref([]);
const bedDevices = ref([]);
const bedLatest = ref([]);
const monitorDevices = ref([]);
const monitorLatest = ref([]);
const pumps = ref([]);
const pumpBinds = ref([]);
const events = ref([]);
/* 下钻弹框：点床位卡看这一床的患者明细（体征/设备/本床告警） */
const detailVisible = ref(false);
const detailCard = ref(null);
const detailEvents = computed(() => {
  const bedNo = detailCard.value?.bedNo;
  if (!bedNo) return [];
  // 整屏的告警清单在左栏已经有了，弹框只带「这一床」的
  return events.value.filter(ev => String(ev.bedNo || '') === String(bedNo));
});
const loading = ref(true);
const loadError = ref('');
const lastRefresh = ref('');
const clock = ref('');
let refreshTimer = null;
let clockTimer = null;

const deptName = computed(() => deptOptions.value.find(d => String(d.id) === deptId.value)?.deptName || '未选择科室');
const wardOptions = computed(() => {
  const map = new Map();
  for (const bed of beds.value) {
    if (bed.wardId && !map.has(String(bed.wardId)))
      map.set(String(bed.wardId), {wardId: bed.wardId, wardName: bed.wardName || '未命名病区'});
  }
  return [...map.values()];
});
const wardLabel = computed(() => wardId.value === 'ALL'
    ? (wardOptions.value.length > 1 ? '全部病区' : (wardOptions.value[0]?.wardName || '病区'))
    : (wardOptions.value.find(w => String(w.wardId) === wardId.value)?.wardName || '病区'));

/** 最新值按设备编号索引：采样在时序库，台账在 MySQL，两边只靠 device_no 对齐 */
const byDeviceNo = (rows) => {
  const map = new Map();
  for (const row of rows) map.set(row.deviceNo, row);
  return map;
};
const bedLatestMap = computed(() => byDeviceNo(bedLatest.value));
const monitorLatestMap = computed(() => byDeviceNo(monitorLatest.value));
const pumpLatestMap = computed(() => byDeviceNo(pumps.value));
const bindsByAdmission = computed(() => {
  const map = new Map();
  for (const bind of pumpBinds.value) {
    const key = String(bind.admissionId);
    if (!map.has(key)) map.set(key, []);
    map.get(key).push(bind);
  }
  return map;
});

/** 当前床位集覆盖到的病区名：设备台账只写 location，靠它判断设备在不在本屏范围 */
const scopeWardNames = computed(() => new Set(beds.value.map(b => b.wardName).filter(Boolean)));

/**
 * 设备是否属于当前屏范围。科室下拉可以是片区/大科节点（名字不等于设备台账的 dept_name），
 * 因此不能用 deptName 全等卡：① 设备 dept_name 与所选科室同名 → 在；② location 写到当前任一病区名 → 在；
 * ③ 台账两项都没写 → 放行，最终由 deviceMatchesBed（床号 + 病区）决定归属。
 */
const inScope = (dev) => {
  const dept = deptOptions.value.find(d => String(d.id) === deptId.value);
  const loc = String(dev.location || '');
  if (dept && dev.deptName && dev.deptName === dept.deptName) return true;
  for (const name of scopeWardNames.value) {
    if (loc.includes(name)) return true;
  }
  return !dev.deptName && !loc;
};

/** 一床一卡：空床也出卡（护士要看得见哪几床能收人），但不解读任何体征 */
const cardOf = (bed) => {
  const empty = !bed.patientName;
  const bedDev = bedDevices.value.find(dev => inScope(dev) && deviceMatchesBed(dev, bed)) || null;
  const bedTel = bedDev ? bedLatestMap.value.get(bedDev.deviceNo) || null : null;
  const monDev = monitorDevices.value.find(dev => inScope(dev) && deviceMatchesBed(dev, bed)) || null;
  const monTel = monDev ? monitorLatestMap.value.get(monDev.deviceNo) || null : null;
  const bedOnline = !!bedTel && !isStale(bedTel);
  const monOnline = !!monTel && !isStale(monTel);
  const inBed = empty ? false : truthy(metricValue(bedTel, 'inBed'));
  const hr = empty ? null : numberValue(metricValue(bedTel, 'heartRate'));
  const rr = empty ? null : numberValue(metricValue(bedTel, 'respRate'));
  const turns = empty ? null : numberValue(metricValue(bedTel, 'turns'));
  const movement = empty ? null : numberValue(metricValue(bedTel, 'bodyMovement'));
  const spo2 = empty ? null : numberValue(metricValue(monTel, 'spo2'));
  const hrBad = !empty && bedOnline && inBed && hr != null && (hr > HR_MAX || hr < HR_MIN);
  const rrBad = !empty && bedOnline && inBed && rr != null && (rr > RR_MAX || rr < RR_MIN);
  const spo2Bad = !empty && monOnline && spo2 != null && spo2 < SPO2_MIN;
  const out = !empty && bedOnline && !inBed;
  const bedAlarm = !empty && bedOnline && (hrBad || rrBad);
  const monAlarm = !empty && monOnline && spo2Bad;
  const bindList = empty ? [] : bindsByAdmission.value.get(String(bed.admissionId)) || [];
  const pumpAlarm = bindList.some(bind => {
    const tel = pumpLatestMap.value.get(bind.deviceNo);
    return !!tel && metricValue(tel, 'occluded') === '是';
  });
  const alarmLevel = !empty && (bedAlarm || monAlarm || pumpAlarm) ? 'danger'
      : !empty && (out || (bedDev && !bedOnline)) ? 'warning' : '';
  const reasons = [];
  if (!empty && bedDev && !bedOnline) reasons.push('床垫离线');
  if (!empty && hrBad) reasons.push(`心率 ${hr}（正常 ${HR_MIN}~${HR_MAX}）`);
  if (!empty && rrBad) reasons.push(`呼吸 ${rr}（正常 ${RR_MIN}~${RR_MAX}）`);
  if (!empty && monOnline && spo2Bad) reasons.push(`血氧 ${spo2}%`);
  if (!empty && out) reasons.push('当前离床');
  if (pumpAlarm) reasons.push('输液泵阻塞');
  const deviceText = [bedDev ? `床垫 ${bedDev.deviceNo}` : '', monDev ? `监护 ${monDev.deviceNo}` : '']
      .filter(Boolean).join(' · ');
  const bedState = empty ? '' : !bedOnline ? '离线' : inBed ? '在床' : '离床';
  // 没读数的体征直接不出格子：一排「—」既占地方又不像「正常」，护士还要二次判断是不是没接设备
  const vitals = [];
  if (hr != null) vitals.push({label: '心率', value: hr, bad: hrBad});
  if (rr != null) vitals.push({label: '呼吸', value: rr, bad: rrBad});
  if (spo2 != null) vitals.push({label: '血氧', value: spo2, bad: spo2Bad});
  if (bedState) vitals.push({label: '在床', value: bedState, bad: out});
  if (movement != null) vitals.push({label: '体动', value: movement, bad: false});
  if (turns != null) vitals.push({label: '翻身', value: turns, bad: false});
  return {
    bedId: bed.bedId,
    bedNo: bed.bedNo || '—',
    empty,
    patientName: bed.patientName || '',
    genderText: genderText(bed.gender),
    age: bed.age,
    admitDays: bed.admitDays,
    doctorName: bed.doctorName || '',
    allergyHistory: bed.allergyHistory || '',
    nursingLevelText: bed.nursingLevelText || '',
    critical: !!bed.critical,
    bedState,
    vitals,
    hr, rr, spo2, turns, movement,
    hrBad, rrBad, spo2Bad, out,
    pumpCount: bindList.length,
    pumpAlarm,
    alarmLevel,
    reasons,
    deviceText,
    wardId: bed.wardId,
    wardName: bed.wardName || '未命名病区',
  };
};

const wardGroups = computed(() => {
  const map = new Map();
  for (const bed of beds.value) {
    if (wardId.value !== 'ALL' && String(bed.wardId) !== wardId.value) continue;
    const key = String(bed.wardId ?? bed.wardName ?? '');
    if (!map.has(key)) map.set(key, {key, wardName: bed.wardName || '未命名病区', cards: [], bedCount: 0});
    const group = map.get(key);
    group.bedCount += 1;
    const card = cardOf(bed);
    // 空床不上面板：护士站只盯在院患者，bedCount 留着算空床/占用率
    if (!card.empty) group.cards.push(card);
  }
  return [...map.values()].map(group => {
    group.cards.sort((a, b) => String(a.bedNo).localeCompare(String(b.bedNo), 'zh-CN', {numeric: true}));
    return group;
  });
});

/** 只渲染有在院患者的病区，整层空病区不上墙 */
const occupiedGroups = computed(() => wardGroups.value.filter(group => group.cards.length));

/** 需关注：只列有临床含义的几条，按危险级别排，最多 8 条（左栏一屏能读完） */
const attention = computed(() => {
  const list = [];
  for (const group of wardGroups.value) {
    for (const card of group.cards) {
      if (card.empty || !card.reasons.length) continue;
      list.push({
        level: card.alarmLevel === 'danger' ? 'danger' : 'warning',
        bedNo: card.bedNo,
        text: `${card.patientName}：${card.reasons.join('、')}`,
      });
    }
  }
  return list.sort((a, b) => (a.level === 'danger' ? 0 : 1) - (b.level === 'danger' ? 0 : 1)).slice(0, 8);
});

/** 告警定位头：病区/床号优先，设备号退括号；没绑床位时回落档案位置，再退设备号 */
const alarmLocation = (ev) => {
  const loc = [ev.wardName, ev.bedNo ? `${ev.bedNo} 床` : ''].filter(Boolean).join(' / ');
  const base = loc || ev.location || '';
  return base ? `${base}${ev.deviceNo ? `（${ev.deviceNo}）` : ''}` : (ev.deviceNo || '');
};

const kpis = computed(() => {
  const bedTotal = wardGroups.value.reduce((sum, group) => sum + group.bedCount, 0);
  const all = wardGroups.value.flatMap(group => group.cards);
  const occupied = all.length;
  const severe = all.filter(card => card.critical).length;
  const highLevel = all.filter(card => card.nursingLevelText === '特级' || card.nursingLevelText === '一级').length;
  const pumping = all.reduce((sum, card) => sum + card.pumpCount, 0);
  return [
    {label: '在院', value: occupied},
    {label: '空床', value: bedTotal - occupied},
    {label: '占用率', value: bedTotal ? Math.round((occupied / bedTotal) * 100) + '%' : null},
    {label: '危重', value: severe, danger: true},
    {label: '特级/一级护理', value: highLevel},
    {label: '输液泵在用', value: pumping},
  ].filter(kpi => kpi.value != null);
});

async function load({silent = false} = {}) {
  if (!deptId.value) {
    loading.value = false;
    return;
  }
  if (!silent) {
    loading.value = true;
    loadError.value = '';
  }
  try {
    const [bedRes, bedDevRes, bedLatestRes, monDevRes, monLatestRes, pumpRes, bindRes, evRes] = await Promise.all([
      getBedMap({deptId: deptId.value}),
      iotDeviceSelectList({deviceType: 'bed'}),
      iotLatestList({deviceType: 'bed'}),
      iotDeviceSelectList({deviceType: 'monitor'}),
      iotLatestList({deviceType: 'monitor'}),
      iotLatestList({deviceType: 'infusion'}),
      iotActiveBinds({deviceType: 'infusion'}),
      iotEventListPage({pageNum: 1, pageSize: 10, handledFlag: 0, deptId: deptId.value, minLevel: 2}),
    ]);
    beds.value = bedRes.data?.beds || [];
    bedDevices.value = bedDevRes.data || [];
    bedLatest.value = bedLatestRes.data || [];
    monitorDevices.value = monDevRes.data || [];
    monitorLatest.value = monLatestRes.data || [];
    pumps.value = pumpRes.data || [];
    pumpBinds.value = bindRes.data || [];
    events.value = evRes.data?.records || evRes.data?.list || [];
    loadError.value = beds.value.length ? '' : '该科室暂无床位';
    lastRefresh.value = localTimeStr();
  } catch (e) {
    console.error('病区护理大屏取数失败', e);
    // 大屏静默刷新失败不弹层、不清屏：保留上一帧，等下一轮自愈
    if (!silent) loadError.value = e?.response?.data?.message || e?.message || '接口调用失败';
  } finally {
    loading.value = false;
  }
}

function onDeptChange() {
  wardId.value = 'ALL';
  load();
}

/** 下钻入口：床位卡 → 该床患者明细弹框（空床不在墙上渲染，这里再兜一层） */
function openDetail(card) {
  if (!card || card.empty) return;
  detailCard.value = card;
  detailVisible.value = true;
}

onMounted(async () => {
  const tick = () => {
    clock.value = localDateTimeStr();
  };
  tick();
  clockTimer = setInterval(tick, 1000);
  try {
    const tree = await loadDeptTreeOptions({mode: 'LEAF'});
    deptOptions.value = flattenDeptTree(tree).filter(d => d.id != null);
  } catch (e) {
    console.error('科室下拉加载失败', e);
  }
  // 大屏开机即用：URL 带 deptId 就认它，否则取第一个住院科室
  const fromUrl = String(route.query.deptId || '');
  const matched = deptOptions.value.find(d => String(d.id) === fromUrl);
  const fallback = deptOptions.value.find(d => d.deptType === 4) || deptOptions.value[0];
  deptId.value = matched ? fromUrl : (fallback ? String(fallback.id) : '');
  const wardFromUrl = String(route.query.wardId || '');
  wardId.value = wardFromUrl && wardFromUrl !== 'undefined' ? wardFromUrl : 'ALL';
  await load();
  refreshTimer = setInterval(() => load({silent: true}), REFRESH_MS);
});

onUnmounted(() => {
  clearInterval(refreshTimer);
  clearInterval(clockTimer);
});
</script>

<style scoped>
/* 深色大屏皮肤：墙上那台离人 3~5 米，白底在走廊灯下会糊成一片。
   底色只用一层极缓的上下渐变（顶部 #0E2337 → 底部 #091623），
   面板统一 #FFFFFF —— 靠「同一蓝族里的亮度差」分层，不再用径向光晕，
   否则嵌进弹框后会出现头亮、中亮、底黑的拼接感。 */
.board {
  display: flex;
  flex-direction: column;
  /* 工作区内（/screens/ward）按页面可视高度铺满；墙屏直开（/board/ward）在下面再改回整屏 */
  min-height: calc(100vh - var(--his-header-h) - 24px);
  padding: 18px 22px 22px;
  color: #1F2937;
  background: #F1F5F9;
}

.board.board--wall {
  min-height: 100vh;
}

.board-head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 14px;
  border-bottom: 1px solid #D1D5DB;
}

.board-title h1 {
  font-size: 26px;
  font-weight: 700;
  letter-spacing: 2px;
  color: #0F172A;
}

.board-sub {
  margin-top: 4px;
  font-size: 13px;
  color: #64748B;
}

.board-tools {
  display: flex;
  align-items: center;
  gap: 10px;
}

.board-select {
  width: 150px;
}

.board-select :deep(.el-select__wrapper) {
  background: #FFFFFF;
  box-shadow: 0 0 0 1px #D1D5DB inset;
}

.board-select :deep(.el-select__selected-item),
.board-select :deep(.el-select__placeholder) {
  color: #475569;
}

.board-clock {
  font-size: 20px;
  font-variant-numeric: tabular-nums;
  color: #1269B5;
}

.board-main {
  display: grid;
  flex: 1;
  grid-template-columns: 272px minmax(0, 1fr);
  gap: 14px;
  margin-top: 16px;
  min-height: 0;
}

.board-wall {
  min-width: 0;
  overflow: auto;
}

.ward-block + .ward-block {
  margin-top: 18px;
}

.ward-head {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 10px;
}

.ward-head h2 {
  font-size: 16px;
  font-weight: 600;
  color: #475569;
}

.ward-meta {
  font-size: 12px;
  color: #94A3B8;
}

/* 床位卡墙：一行 4 张，1080p 下 6 张会挤掉体征数字 */
.bed-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 12px;
}

.bed-card {
  padding: 12px 14px;
  background: #FFFFFF;
  border: 1px solid #CBD5E1;
  border-radius: 10px;
  box-shadow: 0 1px 2px rgba(15, 23, 42, .05);
  cursor: pointer;
  transition: border-color .15s ease, box-shadow .15s ease;
}

.bed-card:hover {
  border-color: #1269B5;
  box-shadow: 0 2px 8px rgba(18, 105, 181, .18);
}

.bed-card.is-danger {
  border-color: #DC2626;
  box-shadow: 0 0 0 1px #FCA5A5 inset;
  background: #FEF2F2;
}

.bed-card.is-warning {
  border-color: #D97706;
  background: #FFFBEB;
}

.bed-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.bed-no {
  font-size: 18px;
  font-weight: 700;
  color: #0F172A;
}

.bed-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.tag {
  padding: 1px 6px;
  font-size: 11px;
  font-style: normal;
  color: #475569;
  background: #E2E8F0;
  border-radius: 4px;
}

.tag-danger {
  color: #B91C1C;
  background: #FEE2E2;
}

.tag-pump {
  color: #0F766E;
  background: #0F766E;
}

.bed-patient {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-top: 8px;
}

.bed-patient b {
  font-size: 17px;
  color: #111827;
}

.bed-patient span,
.bed-sub {
  font-size: 12px;
  color: #64748B;
}

.bed-sub {
  margin-top: 2px;
}

.bed-allergy {
  margin-top: 4px;
  font-size: 12px;
  color: #B91C1C;
}

.vitals {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px dashed #CBD5E1;
  text-align: center;
}

.vital span {
  display: block;
  font-size: 11px;
  color: #64748B;
}

.vital b {
  font-size: 19px;
  font-variant-numeric: tabular-nums;
  color: #1F2937;
}

.vital.bad b {
  color: #DC2626;
}

.bed-device {
  margin-top: 8px;
  font-size: 11px;
  color: #94A3B8;
}

.board-side {
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-height: 0;
  overflow: auto;
}

.panel {
  padding: 14px 16px;
  background: #FFFFFF;
  border: 1px solid #CBD5E1;
  border-radius: 10px;
}

.panel h3 {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
  font-size: 14px;
  font-weight: 600;
  color: #475569;
}

.panel h3 em {
  font-size: 18px;
  font-style: normal;
  color: #1269B5;
}

.attention-list,
.event-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  max-height: 260px;
  overflow: auto;
}

.board-side-left .attention-list {
  max-height: 300px;
}

.board-side-left .event-list {
  max-height: 240px;
}

.attention-list li {
  padding: 6px 8px;
  font-size: 12px;
  line-height: 1.5;
  color: #1F2937;
  border-left: 3px solid #D97706;
  background: #FEF3C7;
  border-radius: 4px;
}

.attention-list li.lv-danger {
  border-left-color: #DC2626;
  background: #FEF2F2;
}

.attention-list li b {
  margin-right: 6px;
  color: #0F172A;
}

.event-list li {
  display: flex;
  gap: 8px;
  font-size: 12px;
  color: #475569;
}

.ev-main {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.ev-time {
  flex-shrink: 0;
  color: #94A3B8;
  font-variant-numeric: tabular-nums;
}

.ev-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ev-loc {
  margin-top: 1px;
  font-size: 11px;
  color: #94A3B8;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.panel-empty,
.board-empty {
  font-size: 13px;
  color: #94A3B8;
}

.board-empty {
  padding: 40px 0;
  text-align: center;
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}

.kpi {
  padding: 8px 10px;
  text-align: center;
  background: #F8FAFC;
  border-radius: 6px;
}

.kpi span {
  display: block;
  font-size: 11px;
  color: #64748B;
}

.kpi b {
  font-size: 20px;
  font-variant-numeric: tabular-nums;
  color: #1F2937;
}

.kpi b.danger {
  color: #DC2626;
}

/* 左栏概览：竖排一行一项，标签在左、数字在右，护士站墙上远处也能先抓住总数 */
.board-side-left {
  min-width: 0;
}

.board-side-left .kpi-grid {
  grid-template-columns: minmax(0, 1fr);
  gap: 0;
}

.board-side-left .kpi {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding: 7px 2px;
  text-align: left;
  background: none;
  border-bottom: 1px dashed #CBD5E1;
  border-radius: 0;
}

.board-side-left .kpi:last-child {
  border-bottom: 0;
}

.board-side-left .kpi span {
  font-size: 13px;
  color: #64748B;
}

.board-side-left .kpi b {
  font-size: 24px;
  font-weight: 700;
  color: #1269B5;
}

.board-side-left .kpi b.danger {
  color: #DC2626;
}

@media (max-width: 1279px) {
  .board-main {
    grid-template-columns: minmax(0, 1fr);
  }

  .board-side-left .kpi-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 8px;
  }

  .board-side-left .kpi {
    display: block;
    padding: 8px 10px;
    text-align: center;
    background: #F8FAFC;
    border-bottom: 0;
    border-radius: 6px;
  }

  .board-side-left .kpi b {
    font-size: 20px;
    color: #1F2937;
  }
}
</style>