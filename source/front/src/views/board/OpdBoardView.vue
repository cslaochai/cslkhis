<template>
  <div class="board">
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
        <span class="board-clock">{{ clock }}</span>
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
              <span class="call-meta">{{ row.doctorName || '—' }} · {{ row.roomName || '未分诊室' }}</span>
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
              <span class="q-wait">{{ row.isOverdue ? '过号' : '已等 ' + (row.waitDuration ?? '—') + ' 分' }}</span>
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

const REFRESH_MS = 30000;

const route = useRoute();
const deptOptions = ref([]);
const deptId = ref('');
const stats = ref({});
const localStats = ref({});
const fallbackDate = ref('');
const queues = ref([]);
const loading = ref(true);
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

const today = () => new Date().toLocaleDateString('sv-SE');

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
      const dates = [...new Set(recentRows.map(row => row.visitDate).filter(Boolean))].sort();
      const latest = dates[dates.length - 1];
      if (latest) {
        rows = recentRows.filter(row => row.visitDate === latest);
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
    lastRefresh.value = new Date().toLocaleTimeString('zh-CN', {hour12: false});
    loadError.value = '';
  } catch (e) {
    console.error('门诊候诊屏取数失败', e);
    if (!silent) loadError.value = e?.response?.data?.message || e?.message || '接口调用失败';
  } finally {
    loading.value = false;
  }
}

onMounted(async () => {
  const tick = () => {
    clock.value = new Date().toLocaleString('zh-CN', {
      hour12: false, month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', second: '2-digit',
    });
  };
  tick();
  clockTimer = setInterval(tick, 1000);
  try {
    const tree = await loadDeptTreeOptions({mode: 'LEAF'});
    deptOptions.value = flattenDeptTree(tree).filter(d => d.id != null);
  } catch (e) {
    console.error('科室下拉加载失败', e);
  }
  const fromUrl = String(route.query.deptId || '');
  const matched = deptOptions.value.find(d => String(d.id) === fromUrl);
  const fallback = deptOptions.value.find(d => d.deptType === 3) || deptOptions.value[0];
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
  min-height: 100vh;
  padding: 18px 22px 22px;
  color: #E2E8F0;
  background: radial-gradient(circle at 20% 0%, #14304F 0%, #0B1725 55%, #08111C 100%);
}

.board-head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 14px;
  border-bottom: 1px solid rgba(148, 163, 184, .22);
}

.board-title h1 {
  font-size: 26px;
  font-weight: 700;
  letter-spacing: 2px;
  color: #F8FAFC;
}

.board-sub {
  margin-top: 4px;
  font-size: 13px;
  color: #94A3B8;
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
  background: rgba(15, 33, 53, .85);
  box-shadow: 0 0 0 1px rgba(148, 163, 184, .35) inset;
}

.board-select :deep(.el-select__selected-item),
.board-select :deep(.el-select__placeholder) {
  color: #CBD5E1;
}

.board-clock {
  font-size: 20px;
  font-variant-numeric: tabular-nums;
  color: #7DD3FC;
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
  background: linear-gradient(160deg, rgba(14, 116, 144, .35), rgba(15, 33, 53, .85));
  border: 1px solid rgba(56, 189, 248, .35);
  border-radius: 12px;
}

.call-label {
  margin-bottom: 12px;
  font-size: 14px;
  letter-spacing: 1px;
  color: #7DD3FC;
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
  background: rgba(8, 17, 28, .65);
  border-radius: 8px;
}

.call-no {
  grid-row: span 2;
  font-size: 30px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  color: #FACC15;
}

.call-name {
  font-size: 20px;
  font-weight: 600;
  color: #F8FAFC;
}

.call-meta {
  font-size: 12px;
  color: #94A3B8;
}

.call-empty {
  font-size: 14px;
  color: #64748B;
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
  background: rgba(148, 163, 184, .08);
  border-left: 3px solid rgba(148, 163, 184, .35);
  border-radius: 6px;
}

.queue-list li.critical {
  border-left-color: #F87171;
  background: rgba(185, 28, 28, .22);
}

.queue-list li.bad {
  border-left-color: #FBBF24;
  background: rgba(66, 52, 20, .7);
}

.q-no {
  font-size: 17px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: #E2E8F0;
}

.q-name {
  font-size: 16px;
  font-weight: 600;
  color: #F1F5F9;
}

.q-sub,
.q-doctor {
  color: #94A3B8;
}

.q-wait {
  font-variant-numeric: tabular-nums;
  color: #CBD5E1;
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
  background: rgba(15, 33, 53, .82);
  border: 1px solid rgba(148, 163, 184, .18);
  border-radius: 10px;
}

.panel h3 {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
  font-size: 14px;
  font-weight: 600;
  color: #CBD5E1;
}

.panel h3 em {
  font-size: 18px;
  font-style: normal;
  color: #7DD3FC;
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}

.kpi {
  padding: 8px 10px;
  text-align: center;
  background: rgba(148, 163, 184, .12);
  border-radius: 6px;
}

.kpi span {
  display: block;
  font-size: 11px;
  color: #94A3B8;
}

.kpi b {
  font-size: 20px;
  font-variant-numeric: tabular-nums;
  color: #E2E8F0;
}

.kpi b.danger {
  color: #F87171;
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
  color: #CBD5E1;
  background: rgba(148, 163, 184, .1);
  border-radius: 4px;
}

.signal-list li b {
  font-size: 18px;
  font-variant-numeric: tabular-nums;
  color: #E2E8F0;
}

.signal-list li.bad b {
  color: #F87171;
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
  color: #E2E8F0;
  background: rgba(148, 163, 184, .1);
  border-radius: 4px;
}

.doctor-list em {
  font-style: normal;
  color: #94A3B8;
}

.panel-empty {
  font-size: 13px;
  color: #64748B;
}

@media (max-width: 1279px) {
  .board-main {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
