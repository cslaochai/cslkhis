<template>
  <div class="board" :class="{'board--wall': isWall}">
    <header class="board-head">
      <div class="board-title">
        <h1>{{ deptLabel }} 候诊屏</h1>
        <p class="board-sub">
          门诊候诊与叫号 · {{ fallbackDate ? '今日暂无叫号，显示最近门诊日 ' + fallbackDate : '数据截至 ' + (lastRefresh || '—') }}
        </p>
      </div>
      <div class="board-tools">
        <el-select
            v-model="deptId"
            class="board-select"
            filterable
            placeholder="选择科室"
            size="small"
            @change="load()"
        >
          <el-option
              v-for="d in deptOptions"
              :key="d.id"
              :label="d.deptName"
              :value="String(d.id)"
          />
        </el-select>
        <!-- 时钟只给墙屏直开用：工作区内开（/screens/opd）顶栏已有秒级时钟，再来一个是两个时间 -->
        <span v-if="isWall" class="board-clock">{{ clock }}</span>
      </div>
    </header>

    <main class="board-main">
      <section class="board-left">
        <section class="call-zone">
          <p class="call-label">正在就诊 / 请下一位准备</p>
          <div v-if="consulting.length" class="call-grid">
            <div v-for="row in consulting" :key="row.id" class="call-card">
              <span class="call-no">{{ row.queueNo }}</span>
              <span class="call-name">{{ row.patientName }}</span>
              <span class="call-meta">{{ row.doctorName || '' }} · {{ row.roomName || '未分诊室' }}</span>
            </div>
          </div>
          <p v-else class="call-empty">当前无正在就诊患者</p>
        </section>

        <section class="panel">
          <h3>候诊队列 <em>{{ waiting.length }}</em></h3>
          <p v-if="loadError" class="panel-empty">{{ loadError }}</p>
          <p v-else-if="!waiting.length" class="panel-empty">当前无候诊患者</p>
          <ul v-else class="queue-list">
            <li v-for="row in waiting" :key="row.id" :class="{bad: row.isOverdue, critical: row.triageLevel <= 2}">
              <span class="q-no">{{ row.queueNo }}</span>
              <span class="q-name">{{ row.patientName }}</span>
              <span class="q-sub">{{ genderText(row.gender) }}{{ row.age ? ' · ' + row.age + '岁' : '' }}</span>
              <span class="q-doctor">{{ row.doctorName || '未指定医生' }}</span>
              <span class="q-wait">{{ row.waitDuration != null ? (row.isOverdue ? '过号' : '已等 ' + row.waitDuration + ' 分') : '' }}</span>
            </li>
          </ul>
        </section>
      </section>

      <aside class="board-side">
        <section class="panel">
          <h3>今日门诊</h3>
          <div class="kpi-grid">
            <div v-for="kpi in kpis" :key="kpi.label" class="kpi">
              <span>{{ kpi.label }}</span>
              <b :class="{danger: kpi.danger && kpi.value > 0}">{{ kpi.value }}</b>
            </div>
          </div>
        </section>

        <section class="panel">
          <h3>队列提示</h3>
          <ul class="signal-list">
            <li :class="{bad: num(effectiveStats.criticalWaiting) > 0}">
              <span>危重待接诊</span><b>{{ num(effectiveStats.criticalWaiting) }}</b>
            </li>
            <li :class="{bad: num(effectiveStats.timeout) > 0}">
              <span>候诊超 30 分钟</span><b>{{ num(effectiveStats.timeout) }}</b>
            </li>
            <li :class="{bad: num(effectiveStats.unchecked) > 0}">
              <span>待签到</span><b>{{ num(effectiveStats.unchecked) }}</b>
            </li>
            <li :class="{bad: num(effectiveStats.unTriage) > 0}">
              <span>未核验分级</span><b>{{ num(effectiveStats.unTriage) }}</b>
            </li>
          </ul>
        </section>

        <section class="panel">
          <h3>值班医生 <em>{{ doctors.length }}</em></h3>
          <ul v-if="doctors.length" class="doctor-list">
            <li v-for="doc in doctors" :key="doc.name">
              <span>{{ doc.name }}</span>
              <em>{{ doc.count }} 人候诊</em>
            </li>
          </ul>
          <p v-else class="panel-empty">当前队列未分配医生</p>
        </section>
      </aside>
    </main>
  </div>
</template>

<script setup>
/**
 * 门诊候诊屏（诊区走廊/候诊区那块屏，不是护士坐席用的界面）
 *
 * 三个口径：
 *  1. 叫号区只显示「正在就诊」的人（queueStatus=3），候诊区只显示还在等的人（2）；
 *  2. 医生候诊数由当前队列按 doctorName 聚合，不另查一套统计接口——两套口径必然对不上；
 *  3. 科室下拉用 LEAF（末级科室）：诊区屏没有「全院/片区」这种粒度。
 */
import {computed, onMounted, onUnmounted, ref} from 'vue';
import {useRoute} from 'vue-router';
import {getBoardOpdList, getBoardOpdStats} from '@/api/board';
import {flattenDeptTree, loadDeptTreeOptions} from '@/lib/deptOptions';
import {dateOnlyStr, localDateStr, localDateTimeStr, localTimeStr} from '@/lib/utils';

const REFRESH_MS = 30000;

const route = useRoute();
/** 墙屏直开（/board/opd）与工作区内页（/screens/opd）只差一屏高度 */
const isWall = !!route.meta?.standalone;
const deptOptions = ref([]);
const deptId = ref('');
const stats = ref({});
const localStats = ref({});
const fallbackDate = ref('');
const queues = ref([]);
const loadError = ref('');
const lastRefresh = ref('');
const clock = ref('');
let refreshTimer = null;
let clockTimer = null;

const num = (v) => (v == null || v === '' ? 0 : Number(v));
const genderText = (g) => (g === 1 ? '男' : g === 2 ? '女' : '');

const deptLabel = computed(() => {
  const d = deptOptions.value.find(item => String(item.id) === deptId.value);
  return d ? d.deptName : '门诊';
});

const consulting = computed(() => queues.value.filter(row => row.queueStatus === 3));
const waiting = computed(() => queues.value
    .filter(row => row.queueStatus === 2)
    .sort((a, b) => num(a.sequenceNo) - num(b.sequenceNo)));

const effectiveStats = computed(() => (fallbackDate.value ? localStats.value : stats.value));

const kpis = computed(() => [
  {label: '挂号人次', value: num(effectiveStats.value.total)},
  {label: '候诊中', value: num(effectiveStats.value.waiting)},
  {label: '就诊中', value: num(effectiveStats.value.consulting)},
  {label: '已完成', value: num(effectiveStats.value.completed)},
  {label: '已过号', value: num(effectiveStats.value.overdue), danger: true},
  {label: '候诊超时', value: num(effectiveStats.value.timeout), danger: true},
]);

/** 医生候诊数：同一屏上的数字必须同源，所以从候诊行聚合，不另拉接口 */
const doctors = computed(() => {
  const map = new Map();
  for (const row of waiting.value) {
    const name = row.doctorName || '未指定医生';
    map.set(name, (map.get(name) || 0) + 1);
  }
  return [...map.entries()]
      .map(([name, count]) => ({name, count}))
      .sort((a, b) => b.count - a.count)
      .slice(0, 8);
});

// 墙屏时钟/日期一律手写格式化：Intl 的 toLocaleString('zh-CN', …) 在院内旧浏览器上会忽略
// month/day 选项，回落成「2026/12/3」；'sv-SE' 同样不可靠。
const today = () => localDateStr();

async function load({silent = false} = {}) {
  if (!deptId.value) {
    return;
  }
  if (!silent) {
    loadError.value = '';
  }
  try {
    const [statRes, listRes] = await Promise.all([
      getBoardOpdStats({deptId: deptId.value}),
      getBoardOpdList({deptId: deptId.value, date: today(), pageNum: 1, pageSize: 60}),
    ]);
    stats.value = statRes.data || {};
    let rows = listRes.data?.records || listRes.data?.list || [];
    fallbackDate.value = '';
    // 演示/空档库常见：今天还没叫号。此时按「最近一个门诊日」回放，但标题必须写明是哪一天，
    // 不能把昨天的队列当成今天的挂出去。
    if (!rows.length && num(stats.value.total) === 0) {
      const recent = await getBoardOpdList({deptId: deptId.value, pageNum: 1, pageSize: 60});
      const recentRows = recent.data?.records || [];
      const dates = [...new Set(recentRows.map(row => dateOnlyStr(row.visitDate)).filter(Boolean))].sort();
      const latest = dates[dates.length - 1];
      if (latest) {
        rows = recentRows.filter(row => dateOnlyStr(row.visitDate) === latest);
        fallbackDate.value = latest;
        const waitingRows = rows.filter(row => row.queueStatus === 2);
        localStats.value = {
          total: rows.length,
          waiting: waitingRows.length,
          consulting: rows.filter(row => row.queueStatus === 3).length,
          completed: rows.filter(row => row.queueStatus === 4).length,
          overdue: rows.filter(row => row.isOverdue).length,
          timeout: waitingRows.filter(row => num(row.waitDuration) > 30).length,
          unchecked: rows.filter(row => row.queueStatus !== 2 && row.queueStatus !== 3 && row.queueStatus !== 4).length,
          unTriage: 0,
          criticalWaiting: waitingRows.filter(row => num(row.triageLevel) > 0 && num(row.triageLevel) <= 2).length,
        };
      }
    }
    queues.value = rows;
    lastRefresh.value = localTimeStr();
    loadError.value = '';
  } catch (e) {
    console.error('门诊候诊屏取数失败', e);
    if (!silent) loadError.value = e?.response?.data?.message || e?.message || '接口调用失败';
  }
}

onMounted(async () => {
  // 墙屏直开才需要板上时钟；工作区有顶栏时钟，不重复跑秒
  if (isWall) {
    const tick = () => {
      clock.value = localDateTimeStr();
    };
    tick();
    clockTimer = setInterval(tick, 1000);
  }
  try {
    const tree = await loadDeptTreeOptions({mode: 'LEAF', scope: 'ALL'});
    deptOptions.value = flattenDeptTree(tree).filter(d => d.id != null);
  } catch (e) {
    console.error('科室下拉加载失败', e);
  }
  const fromUrl = String(route.query.deptId || '');
  const matched = deptOptions.value.find(d => String(d.id) === fromUrl);
  // 没有 URL 绑定（工作区里点开）时先落自己科室，再落第一个门诊科室：
  // deptType 是逗号串（如 '1,4'），不能用 === 3 判，要按包含关系取
  const own = deptOptions.value.find(d => String(d.id) === String(localStorage.getItem('deptId') || ''));
  const outpatient = deptOptions.value.find(d => String(d.deptType || '').split(',').includes('1'));
  const fallback = own || outpatient || deptOptions.value[0];
  deptId.value = matched ? fromUrl : (fallback ? String(fallback.id) : '');
  await load();
  refreshTimer = setInterval(() => load({silent: true}), REFRESH_MS);
});

onUnmounted(() => {
  clearInterval(refreshTimer);
  clearInterval(clockTimer);
});
</script>

<style scoped>
.board {
  display: flex;
  flex-direction: column;
  /* 工作区内按页面可视高度铺满；墙屏直开在下面改回整屏 */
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
  width: 170px;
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
  grid-template-columns: minmax(0, 1fr) 340px;
  gap: 18px;
  margin-top: 16px;
  min-height: 0;
}

.board-left {
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-width: 0;
}

.call-zone {
  padding: 18px 20px;
  background: linear-gradient(160deg, #E0F2FE, #FFFFFF);
  border: 1px solid #BAE6FD;
  border-radius: 12px;
}

.call-label {
  margin-bottom: 12px;
  font-size: 14px;
  letter-spacing: 1px;
  color: #1269B5;
}

.call-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 12px;
}

.call-card {
  display: grid;
  grid-template-columns: 110px minmax(0, 1fr);
  grid-template-rows: auto auto;
  align-items: center;
  gap: 2px 12px;
  padding: 12px 14px;
  background: #F8FAFC;
  border-radius: 8px;
}

.call-no {
  grid-row: span 2;
  font-size: 30px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  color: #D97706;
}

.call-name {
  font-size: 20px;
  font-weight: 600;
  color: #0F172A;
}

.call-meta {
  font-size: 12px;
  color: #64748B;
}

.call-empty {
  font-size: 14px;
  color: #94A3B8;
}

.queue-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  max-height: calc(100vh - 360px);
  overflow: auto;
}

.queue-list li {
  display: grid;
  grid-template-columns: 110px minmax(0, 1fr) 100px 120px 110px;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  font-size: 13px;
  background: #F8FAFC;
  border-left: 3px solid #D1D5DB;
  border-radius: 6px;
}

.queue-list li.critical {
  border-left-color: #DC2626;
  background: #FEE2E2;
}

.queue-list li.bad {
  border-left-color: #D97706;
  background: #FFFBEB;
}

.q-no {
  font-size: 17px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: #1F2937;
}

.q-name {
  font-size: 16px;
  font-weight: 600;
  color: #111827;
}

.q-sub,
.q-doctor {
  color: #64748B;
}

.q-wait {
  font-variant-numeric: tabular-nums;
  color: #475569;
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

.signal-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.signal-list li {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding: 6px 8px;
  font-size: 12px;
  color: #475569;
  background: rgba(148, 163, 184, .1);
  border-radius: 4px;
}

.signal-list li b {
  font-size: 18px;
  font-variant-numeric: tabular-nums;
  color: #1F2937;
}

.signal-list li.bad b {
  color: #DC2626;
}

.doctor-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.doctor-list li {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding: 6px 8px;
  font-size: 12px;
  color: #1F2937;
  background: rgba(148, 163, 184, .1);
  border-radius: 4px;
}

.doctor-list em {
  font-style: normal;
  color: #64748B;
}

.panel-empty {
  font-size: 13px;
  color: #94A3B8;
}

@media (max-width: 1279px) {
  .board-main {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>