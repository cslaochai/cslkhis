<template>
  <div class="board">
    <header class="board-head">
      <div class="board-title">
        <h1>急诊大屏</h1>
        <p class="board-sub">急诊科 · 候诊/抢救/留观实时态势 · 数据截至 {{ lastRefresh || '—' }}</p>
      </div>
      <div class="board-tools">
        <span class="board-clock">{{ clock }}</span>
      </div>
    </header>

    <main class="board-main">
      <section class="board-left">
        <div class="stat-strip">
          <div v-for="s in stats" :key="s.label" :class="['stat', s.tone]">
            <span>{{ s.label }}</span>
            <b>{{ s.value }}</b>
            <em v-if="s.hint">{{ s.hint }}</em>
          </div>
        </div>

        <section class="panel">
          <h3>候诊患者 <em>{{ waiting.length }}</em></h3>
          <p v-if="loadError" class="panel-empty">{{ loadError }}</p>
          <p v-else-if="!waiting.length" class="panel-empty">当前无候诊患者</p>
          <ul v-else class="er-list">
            <li v-for="row in waiting" :key="row.id" :class="'lv-' + (row.triageLevel || 4)">
              <span class="er-level">{{ levelText(row.triageLevel) }}</span>
              <span class="er-name">{{ row.patientName }}</span>
              <span class="er-sub">{{ genderText(row.gender) }}{{ row.age ? ' · ' + row.age + '岁' : '' }}</span>
              <span class="er-zone">{{ row.zone || '—' }}</span>
              <span class="er-wait" :class="{bad: row.isOverdue}">
                {{ row.isOverdue ? '超时 ' : '已等 ' }}{{ row.waitMinutes ?? '—' }} 分
              </span>
              <span class="er-doctor">{{ row.doctorName || '未派单' }}</span>
            </li>
          </ul>
        </section>
      </section>

      <aside class="board-side">
        <section class="panel">
          <h3>抢救与留观 <em>{{ treating.length }}</em></h3>
          <ul v-if="treating.length" class="er-list compact">
            <li v-for="row in treating" :key="row.id" :class="'lv-' + (row.triageLevel || 4)">
              <span class="er-level">{{ levelText(row.triageLevel) }}</span>
              <span class="er-name">{{ row.patientName }}</span>
              <span class="er-zone">{{ row.zone || '—' }}</span>
              <span class="er-doctor">{{ row.doctorName || '未派单' }}</span>
            </li>
          </ul>
          <p v-else class="panel-empty">当前无诊治中患者</p>
        </section>

        <section class="panel">
          <h3>留观超时</h3>
          <ul v-if="obsRows.length" class="attention-list">
            <li v-for="row in obsRows" :key="row.id">
              <b>{{ row.patientName }}</b>
              <span>{{ row.observationBed || '未定床' }} · 已留观 {{ row.obsHours ?? '—' }} 小时</span>
            </li>
          </ul>
          <p v-else class="panel-empty">无超出 {{ statsMap.obsWarnHours || 48 }} 小时的留观患者</p>
        </section>

        <section class="panel">
          <h3>待处理信号</h3>
          <ul class="signal-list">
            <li v-for="sig in signals" :key="sig.label" :class="{bad: sig.value > 0}">
              <span>{{ sig.label }}</span>
              <b>{{ sig.value }}</b>
            </li>
          </ul>
        </section>
      </aside>
    </main>
  </div>
</template>

<script setup>
/**
 * 急诊大屏（急诊科抢救区/分诊台上方那块屏）
 *
 * 只回答三个问题：现在有多少人在等、几个是危重、留观有没有超时的。
 * 数字全部来自 /emergency/stats 与 /emergency/list，前端不自己算「在院」「占用」这类口径。
 */
import {computed, onMounted, onUnmounted, ref} from 'vue';
import {getBoardEmergencyList, getBoardEmergencyStats} from '@/api/board';

const REFRESH_MS = 30000;
const TRIAGE_TEXT = {1: 'Ⅰ级 濒危', 2: 'Ⅱ级 危重', 3: 'Ⅲ级 急症', 4: 'Ⅳ级 非急症'};

const statsMap = ref({});
const waiting = ref([]);
const treating = ref([]);
const loading = ref(true);
const loadError = ref('');
const lastRefresh = ref('');
const clock = ref('');
let refreshTimer = null;
let clockTimer = null;

const levelText = (level) => TRIAGE_TEXT[level] || '未定级';
const genderText = (g) => (g === 1 ? '男' : g === 2 ? '女' : '');

const num = (v) => (v == null || v === '' ? 0 : Number(v));

const stats = computed(() => [
  {label: '候诊', value: num(statsMap.value.waiting), tone: 'warn'},
  {label: '诊治中', value: num(statsMap.value.treating)},
  {label: '留观', value: num(statsMap.value.observation)},
  {label: '红区', value: num(statsMap.value.redZone), tone: 'danger'},
  {label: '绿色通道', value: num(statsMap.value.greenChannel)},
  {label: '候诊超时', value: num(statsMap.value.overdueWaiting), tone: 'danger'},
  {label: '待派单', value: num(statsMap.value.unassignedWaiting), tone: 'warn'},
  {label: '待复评', value: num(statsMap.value.reevalDue), tone: 'warn'},
]);

const signals = computed(() => [
  {label: '留观超预警（≥' + (statsMap.value.obsWarnHours ?? 48) + 'h）', value: num(statsMap.value.obsOverWarn)},
  {label: '留观超上限（≥' + (statsMap.value.obsMaxHours ?? 72) + 'h）', value: num(statsMap.value.obsOverMax)},
  {label: '今日急诊总量', value: num(statsMap.value.todayTotal)},
]);

/** 留观超时的行：列表里 observationStartTime 有值且 obsHours 超过预警档 */
const obsRows = computed(() => {
  const warn = num(statsMap.value.obsWarnHours) || 48;
  return [...waiting.value, ...treating.value]
      .filter(row => row.observationStartTime && num(row.obsHours) >= warn)
      .sort((a, b) => num(b.obsHours) - num(a.obsHours))
      .slice(0, 8);
});

async function load({silent = false} = {}) {
  if (!silent) {
    loading.value = true;
    loadError.value = '';
  }
  try {
    const [statRes, waitRes, treatRes] = await Promise.all([
      getBoardEmergencyStats(),
      getBoardEmergencyList({pageNum: 1, pageSize: 50, emergencyStatus: 1}),
      getBoardEmergencyList({pageNum: 1, pageSize: 30, emergencyStatus: 2}),
    ]);
    statsMap.value = statRes.data || {};
    const waitRows = waitRes.data?.records || [];
    waiting.value = waitRows
        .sort((a, b) => num(a.triageLevel || 9) - num(b.triageLevel || 9)
            || num(b.waitMinutes) - num(a.waitMinutes));
    treating.value = treatRes.data?.records || [];
    lastRefresh.value = new Date().toLocaleTimeString('zh-CN', {hour12: false});
    loadError.value = '';
  } catch (e) {
    console.error('急诊大屏取数失败', e);
    if (!silent) loadError.value = e?.response?.data?.message || e?.message || '接口调用失败';
  } finally {
    loading.value = false;
  }
}

onMounted(() => {
  const tick = () => {
    clock.value = new Date().toLocaleString('zh-CN', {
      hour12: false, month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', second: '2-digit',
    });
  };
  tick();
  clockTimer = setInterval(tick, 1000);
  load();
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

.board-clock {
  font-size: 20px;
  font-variant-numeric: tabular-nums;
  color: #7DD3FC;
}

.board-main {
  display: grid;
  flex: 1;
  grid-template-columns: minmax(0, 1fr) 360px;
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

.stat-strip {
  display: grid;
  grid-template-columns: repeat(8, minmax(0, 1fr));
  gap: 10px;
}

.stat {
  padding: 10px 12px;
  text-align: center;
  background: rgba(15, 33, 53, .82);
  border: 1px solid rgba(148, 163, 184, .18);
  border-radius: 10px;
}

.stat span {
  display: block;
  font-size: 12px;
  color: #94A3B8;
}

.stat b {
  font-size: 26px;
  font-variant-numeric: tabular-nums;
  color: #E2E8F0;
}

.stat.warn b {
  color: #FBBF24;
}

.stat.danger b {
  color: #F87171;
}

.stat em {
  display: block;
  font-size: 11px;
  font-style: normal;
  color: #64748B;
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

.er-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  max-height: calc(100vh - 320px);
  overflow: auto;
}

.er-list li {
  display: grid;
  grid-template-columns: 90px minmax(0, 1fr) 90px 60px 110px 90px;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  font-size: 13px;
  background: rgba(148, 163, 184, .08);
  border-left: 3px solid rgba(148, 163, 184, .35);
  border-radius: 6px;
}

.er-list li.lv-1 {
  background: rgba(185, 28, 28, .28);
  border-left-color: #F87171;
}

.er-list li.lv-2 {
  background: rgba(194, 65, 12, .22);
  border-left-color: #FB923C;
}

.er-level {
  font-weight: 600;
  color: #F8FAFC;
}

.er-name {
  font-size: 16px;
  font-weight: 600;
  color: #F1F5F9;
}

.er-sub,
.er-zone,
.er-doctor {
  color: #94A3B8;
}

.er-wait {
  font-variant-numeric: tabular-nums;
  color: #CBD5E1;
}

.er-wait.bad {
  color: #F87171;
}

.compact li {
  grid-template-columns: 90px minmax(0, 1fr) 60px 90px;
}

.attention-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  max-height: 200px;
  overflow: auto;
}

.attention-list li {
  padding: 6px 8px;
  font-size: 12px;
  color: #E2E8F0;
  border-left: 3px solid #FBBF24;
  background: rgba(251, 191, 36, .12);
  border-radius: 4px;
}

.attention-list li b {
  margin-right: 6px;
  color: #F8FAFC;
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

.board-side {
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-height: 0;
  overflow: auto;
}

.panel-empty {
  font-size: 13px;
  color: #64748B;
}

@media (max-width: 1279px) {
  .board-main {
    grid-template-columns: minmax(0, 1fr);
  }

  .stat-strip {
    grid-template-columns: repeat(4, minmax(0, 1fr));
  }
}
</style>
