<template>
  <div class="board" :class="{'board--wall': isWall}">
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
              <span class="er-zone">{{ row.zone || '' }}</span>
              <span class="er-wait" :class="{bad: row.overdueLevel > 0}">{{ waitText(row) }}</span>
              <span class="er-doctor">{{ row.doctorName || '未派单' }}</span>
            </li>
          </ul>
        </section>
      </section>

      <aside class="board-side">
        <section class="panel">
          <h3>诊治中 <em>{{ treating.length }}</em></h3>
          <ul v-if="treating.length" class="er-list compact">
            <li v-for="row in treating" :key="row.id" :class="'lv-' + (row.triageLevel || 4)">
              <span class="er-level">{{ levelText(row.triageLevel) }}</span>
              <span class="er-name">{{ row.patientName }}</span>
              <span class="er-zone">{{ row.zone || '' }}</span>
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
              <span>{{ row.observationBed || '未定床' }}<template v-if="row.obsHours != null"> · 已留观 {{ row.obsHours }} 小时</template></span>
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
import {useRoute} from 'vue-router';
import {getBoardEmergencyList, getBoardEmergencyStats} from '@/api/board';
import {localDateTimeStr, localTimeStr} from '@/lib/utils';

const REFRESH_MS = 30000;
const TRIAGE_TEXT = {1: 'Ⅰ级 濒危', 2: 'Ⅱ级 危重', 3: 'Ⅲ级 急症', 4: 'Ⅳ级 非急症'};

const route = useRoute();
/** 墙屏直开（/board/emergency）与工作区内页（/screens/emergency）只差一屏高度 */
const isWall = !!route.meta?.standalone;

const statsMap = ref({});
const waiting = ref([]);
const treating = ref([]);
const observing = ref([]);
const loading = ref(true);
const loadError = ref('');
const lastRefresh = ref('');
const clock = ref('');
let refreshTimer = null;
let clockTimer = null;

const levelText = (level) => TRIAGE_TEXT[level] || '未定级';
const genderText = (g) => (g === 1 ? '男' : g === 2 ? '女' : '');

const num = (v) => (v == null || v === '' ? 0 : Number(v));

/**
 * 候诊时长文案。
 *
 * <p>不足 1 小时按分钟；超过 1 小时折成「X 小时 Y 分」—— 跨夜的单子显示
 * 「严重超时 16 小时 36 分」比「996 分」一眼能看出是滞留，不是正常候诊。
 *
 * <p>超时判据用后端算好的 {@code overdueLevel}（0 未超时 / 1 超时 / 2 严重超时），
 * 不能用 {@code isOverdue}：那是队列行的<b>过号</b>标记，跟候诊超时是两件事，
 * 之前拿它判红标，结果超时的患者不亮、过号的反而亮。
 */
const waitText = (row) => {
  if (row.waitMinutes == null) return '';
  const m = Math.max(0, Math.floor(num(row.waitMinutes)));
  const body = m < 60 ? m + ' 分' : Math.floor(m / 60) + ' 小时' + (m % 60 ? ' ' + (m % 60) + ' 分' : '');
  return row.overdueLevel > 0 ? (row.overdueText || '超时') + ' ' + body : '已等 ' + body;
};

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

/**
 * 留观超时的行：来自「留观(3)」那一批 —— 之前从候诊/诊治中两个列表里筛，
 * 而留观患者的 emergencyStatus 是 3，根本不在那两个列表里，这块面板永远是空的。
 */
const obsRows = computed(() => {
  const warn = num(statsMap.value.obsWarnHours) || 48;
  return observing.value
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
    const [statRes, waitRes, treatRes, obsRes] = await Promise.all([
      getBoardEmergencyStats(),
      getBoardEmergencyList({pageNum: 1, pageSize: 50, emergencyStatus: 1}),
      getBoardEmergencyList({pageNum: 1, pageSize: 30, emergencyStatus: 2}),
      getBoardEmergencyList({pageNum: 1, pageSize: 30, emergencyStatus: 3}),
    ]);
    statsMap.value = statRes.data || {};
    const waitRows = waitRes.data?.records || [];
    waiting.value = waitRows
        .sort((a, b) => num(a.triageLevel || 9) - num(b.triageLevel || 9)
            || num(b.waitMinutes) - num(a.waitMinutes));
    treating.value = treatRes.data?.records || [];
    observing.value = obsRes.data?.records || [];
    lastRefresh.value = localTimeStr();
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
    clock.value = localDateTimeStr();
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
  /* 高度锁死在可视区：整页不再出滚动条，列表超长只在面板内部滚。
     工作区内页扣掉骨架 header 与 p-3 上下内边距；墙屏直开在下面改回整屏。 */
  height: var(--his-page-h);
  min-height: 0;
  overflow: hidden;
  box-sizing: border-box;
  padding: 18px 22px 22px;
  color: #1F2937;
  background: #F1F5F9;
}

.board.board--wall {
  height: 100vh;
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

.board-clock {
  font-size: 20px;
  font-variant-numeric: tabular-nums;
  color: #1269B5;
}

.board-main {
  display: grid;
  flex: 1;
  grid-template-columns: minmax(0, 1fr) 360px;
  gap: 18px;
  margin-top: 16px;
  min-height: 0;
  overflow: hidden;
}

.board-left {
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-width: 0;
  min-height: 0;
  overflow: hidden;
}

.stat-strip {
  display: grid;
  grid-template-columns: repeat(8, minmax(0, 1fr));
  gap: 10px;
}

.stat {
  padding: 10px 12px;
  text-align: center;
  background: #FFFFFF;
  border: 1px solid #CBD5E1;
  border-radius: 10px;
}

.stat span {
  display: block;
  font-size: 12px;
  color: #64748B;
}

.stat b {
  font-size: 26px;
  font-variant-numeric: tabular-nums;
  color: #1F2937;
}

.stat.warn b {
  color: #D97706;
}

.stat.danger b {
  color: #DC2626;
}

.stat em {
  display: block;
  font-size: 11px;
  font-style: normal;
  color: #94A3B8;
}

.panel {
  padding: 14px 16px;
  background: #FFFFFF;
  border: 1px solid #CBD5E1;
  border-radius: 10px;
}

/* 左栏候诊面板撑满剩余高度，标题固定、列表在面板内部滚动 */
.board-left .panel {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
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

.er-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  flex: 1;
  min-height: 0;
  overflow: auto;
}

.er-list li {
  display: grid;
  /* 第 5 列放「严重超时 16 小时 36 分」，110px 装不下会截断，留到 150px */
  grid-template-columns: 90px minmax(0, 1fr) 90px 60px 150px 90px;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  font-size: 13px;
  background: #F8FAFC;
  border-left: 3px solid #D1D5DB;
  border-radius: 6px;
}

.er-list li.lv-1 {
  background: #FEE2E2;
  border-left-color: #DC2626;
}

.er-list li.lv-2 {
  background: #FFEDD5;
  border-left-color: #EA580C;
}

.er-level {
  font-weight: 600;
  color: #0F172A;
}

.er-name {
  font-size: 16px;
  font-weight: 600;
  color: #111827;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.er-sub,
.er-zone,
.er-doctor {
  color: #64748B;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.er-wait {
  font-variant-numeric: tabular-nums;
  color: #475569;
}

.er-wait.bad {
  color: #DC2626;
}

.compact li {
  grid-template-columns: 84px minmax(0, 1fr) 48px 76px;
  gap: 6px;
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
  color: #1F2937;
  border-left: 3px solid #D97706;
  background: #FEF3C7;
  border-radius: 4px;
}

.attention-list li b {
  margin-right: 6px;
  color: #0F172A;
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

.board-side {
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-height: 0;
  overflow: auto;
}

.panel-empty {
  font-size: 13px;
  color: #94A3B8;
}

@media (max-width: 1279px) {
  .board-main {
    grid-template-columns: minmax(0, 1fr);
  }

  /* 单列堆叠时两栏不再互相挤压，退回页面整体滚动 */
  .board {
    overflow: auto;
  }

  .board-left,
  .board-side {
    overflow: visible;
  }

  .stat-strip {
    grid-template-columns: repeat(4, minmax(0, 1fr));
  }
}
</style>