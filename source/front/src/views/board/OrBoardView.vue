<template>
  <div class="board" :class="{'board--wall': isWall}">
    <header class="board-head">
      <div class="board-title">
        <h1>手术室公告屏</h1>
        <p class="board-sub">
          手术间排台与台次进度 · {{ displayDate ? '今日无排台，显示 ' + displayDate + ' 排台' : '数据截至 ' + (lastRefresh || '—') }}
        </p>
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
          </div>
        </div>

        <p v-if="loadError" class="board-empty">{{ loadError }}</p>
        <p v-else-if="!roomGroups.length && !loading" class="board-empty">今日无排台手术</p>

        <div v-else class="room-wall">
          <section v-for="room in roomGroups" :key="room.room" class="room-block">
            <div class="room-head">
              <h2>{{ room.room }}</h2>
              <span class="room-meta">{{ room.cards.length }} 台 · 进行中 {{ room.running }}</span>
            </div>
            <div class="case-list">
              <article
                  v-for="card in room.cards"
                  :key="card.id"
                  :class="['case-card', card.running ? 'is-running' : '', card.done ? 'is-done' : '', card.cancelled ? 'is-cancelled' : '']"
              >
                <div class="case-top">
                  <span class="case-time">{{ card.timeText }}</span>
                  <em class="case-status">{{ card.running ? '进行中' : card.done ? '已完成' : card.cancelled ? '已取消' : '待开始' }}</em>
                </div>
                <p class="case-name">
                  {{ card.patientName }}
                  <span>{{ card.genderText }}{{ card.age ? ' · ' + card.age + '岁' : '' }}</span>
                </p>
                <p class="case-op">{{ card.plannedOperationName || '术式未填写' }}</p>
                <p class="case-sub">
                  术者 {{ card.surgeonName || '待定' }} · 麻醉 {{ card.anesthetistName || '待派' }} · {{ card.anesthesiaTypeText || '麻醉未定' }}
                </p>
              </article>
            </div>
          </section>
        </div>
      </section>

      <aside class="board-side">
        <section class="panel">
          <h3>下一台 <em>{{ nextCase ? 1 : 0 }}</em></h3>
          <template v-if="nextCase">
            <p class="next-room">{{ nextCase.operationRoom || '未排间' }}</p>
            <p class="next-name">{{ nextCase.patientName }}</p>
            <p class="next-op">{{ nextCase.plannedOperationName || '术式未填写' }}</p>
            <p class="next-sub">术者 {{ nextCase.surgeonName || '待定' }} · 麻醉 {{ nextCase.anesthetistName || '待派' }}</p>
            <p class="next-time">{{ nextCase.plannedTimeText || formatRange(nextCase) }}</p>
          </template>
          <p v-else class="panel-empty">今日已无待开始台次</p>
        </section>

        <section class="panel">
          <h3>未完成（跨日） <em>{{ unfinished.length }}</em></h3>
          <ul v-if="unfinished.length" class="attention-list">
            <li v-for="row in unfinished.slice(0, 8)" :key="row.id">
              <b>{{ row.operationRoom || '未排间' }}</b>
              <span>{{ row.patientName }} · {{ row.operationStatusText || '' }}</span>
            </li>
          </ul>
          <p v-else class="panel-empty">无跨日未完成手术</p>
        </section>

        <section class="panel">
          <h3>家属等候提示</h3>
          <p class="tip-text">
            本屏只显示患者姓名与手术间，不显示诊断与术式细节以外的隐私字段；
            家属区如需叫号，按手术间号到窗口询问。
          </p>
        </section>
      </aside>
    </main>
  </div>
</template>

<script setup>
/**
 * 手术室公告屏（手术室门口 + 家属等候区）
 *
 * 数据只有一条来源：手术申请单（/patient/inpatient/operationApply/listPage）。
 * 排台时间、术者、状态都取申请单上的排期字段，不在这里推算「预计开始」——
 * 推出来的时间一旦和手术室实际进度不一致，家属区就会围着屏幕吵。
 */
import {computed, onMounted, onUnmounted, ref} from 'vue';
import {useRoute} from 'vue-router';
import {getOperationApplyListPage} from '@/api/inpatientOperation';
import {dateOnlyStr, localDateStr, localDateTimeStr, localTimeStr} from '@/lib/utils';

const REFRESH_MS = 15000;

const route = useRoute();
/** 墙屏直开（/board/or）与工作区内页（/screens/or）只差一屏高度 */
const isWall = !!route.meta?.standalone;

const todayRows = ref([]);
const displayDate = ref('');
const unfinished = ref([]);
const loading = ref(true);
const loadError = ref('');
const lastRefresh = ref('');
const clock = ref('');
let refreshTimer = null;
let clockTimer = null;

const genderText = (g) => (g === 1 ? '男' : g === 2 ? '女' : '');

// 墙屏时钟/日期一律手写格式化：Intl 的 toLocaleString('zh-CN', …) 在院内旧浏览器上会忽略
// month/day 选项，直接回落成「2026/12/3」，屏幕上就出现了斜杠、不补零的日期。
const today = () => localDateStr();
const hhmm = (text) => (text ? String(text).slice(11, 16) : '');

const formatRange = (row) => {
  const start = hhmm(row.plannedStartTime);
  const end = hhmm(row.plannedEndTime);
  if (!start && !end) return '时间未定';
  return end ? start + '–' + end : start;
};

// 状态码口径：0-待排期 1-已排期 2-术前核对完成 3-已完成 4-已取消（以前 >=4 判完成，把「已取消」算成了做完）
const STATUS_DONE = 3;
const STATUS_CANCELLED = 4;
const isDone = (row) => !!row.operationEndTime || row.operationStatus === STATUS_DONE;
const isRunning = (row) => !!row.operationStartTime && !row.operationEndTime && !isDone(row);
const isCancelled = (row) => row.operationStatus === STATUS_CANCELLED;

const roomGroups = computed(() => {
  const map = new Map();
  for (const row of todayRows.value) {
    const room = row.operationRoom || '未排间';
    if (!map.has(room)) map.set(room, {room, cards: []});
    map.get(room).cards.push({
      ...row,
      timeText: formatRange(row),
      genderText: genderText(row.gender),
      running: isRunning(row),
      done: isDone(row),
      cancelled: isCancelled(row),
      sortKey: row.plannedStartTime || '',
    });
  }
  return [...map.values()]
      .map(group => {
        group.cards.sort((a, b) => String(a.sortKey).localeCompare(String(b.sortKey)));
        group.running = group.cards.filter(c => c.running).length;
        return group;
      })
      .sort((a, b) => a.room.localeCompare(b.room, 'zh-CN'));
});

const stats = computed(() => {
  // 已取消的台次不算「今日台次」：家属看的是今天还做不做手术，取消了的不能占数
  const all = todayRows.value.filter(row => !isCancelled(row));
  return [
    {label: '今日台次', value: all.length},
    {label: '进行中', value: all.filter(isRunning).length, tone: 'warn'},
    {label: '已完成', value: all.filter(isDone).length},
    {label: '待开始', value: all.filter(row => !isDone(row) && !isRunning(row)).length},
  ];
});

const nextCase = computed(() => {
  // 回放历史排台日时没有「下一台」的概念，宁可不显示也不能把已过去的台次当待开始
  if (displayDate.value) return null;
  const list = todayRows.value
      .filter(row => !isDone(row) && !isRunning(row) && !isCancelled(row))
      .sort((a, b) => String(a.plannedStartTime || '').localeCompare(String(b.plannedStartTime || '')));
  return list[0] || null;
});

async function load({silent = false} = {}) {
  if (!silent) {
    loading.value = true;
    loadError.value = '';
  }
  try {
    const date = today();
    const [todayRes, unfinishedRes] = await Promise.all([
      getOperationApplyListPage({
        plannedDateFrom: date,
        plannedDateTo: date,
        pageNum: 1,
        pageSize: 100,
      }),
      getOperationApplyListPage({unfinishedOnly: 1, pageNum: 1, pageSize: 30}),
    ]);
    let rows = todayRes.data?.records || [];
    displayDate.value = '';
    // 今天还没排台（或排台日已过）时，回放最近一个「已排台」的日子，并在标题写清楚是哪天。
    if (!rows.length) {
      const recent = await getOperationApplyListPage({pageNum: 1, pageSize: 100});
      const dated = (recent.data?.records || []).filter(row => row.plannedStartTime);
      const dates = [...new Set(dated.map(row => dateOnlyStr(row.plannedStartTime)))].sort();
      const latest = dates[dates.length - 1];
      if (latest) {
        rows = dated.filter(row => dateOnlyStr(row.plannedStartTime) === latest);
        displayDate.value = latest;
      }
    }
    todayRows.value = rows;
    unfinished.value = unfinishedRes.data?.records || [];
    lastRefresh.value = localTimeStr();
    loadError.value = '';
  } catch (e) {
    console.error('手术室公告屏取数失败', e);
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
  overflow: auto;
}

.stat-strip {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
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

.room-wall {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.room-block {
  min-width: 0;
}

.room-head {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 10px;
}

.room-head h2 {
  font-size: 17px;
  font-weight: 600;
  color: #475569;
}

.room-meta {
  font-size: 12px;
  color: #94A3B8;
}

.case-list {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 12px;
}

.case-card {
  padding: 12px 14px;
  background: #FFFFFF;
  border: 1px solid #CBD5E1;
  border-radius: 10px;
}

.case-card.is-running {
  border-color: #0E9488;
  background: #E0F2FE;
  box-shadow: 0 0 0 1px #E0F2FE inset;
}

.case-card.is-done {
  opacity: .62;
}

.case-card.is-cancelled {
  opacity: .45;
  border-style: dashed;
}

.case-card.is-cancelled .case-status {
  color: #64748B;
  background: #F1F5F9;
}

.case-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.case-time {
  font-size: 17px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: #0F172A;
}

.case-status {
  padding: 1px 6px;
  font-size: 11px;
  font-style: normal;
  color: #475569;
  background: #E2E8F0;
  border-radius: 4px;
}

/* 进行中以前是白字白底，等于把状态藏了；改成墨绿字 + 浅青底，一眼能看出这台在台上 */
.case-card.is-running .case-status {
  color: #0F766E;
  background: #CCFBF1;
  font-weight: 600;
}

.case-name {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-top: 8px;
  font-size: 17px;
  font-weight: 600;
  color: #111827;
}

.case-name span {
  font-size: 12px;
  font-weight: 400;
  color: #64748B;
}

.case-op {
  margin-top: 2px;
  font-size: 13px;
  color: #475569;
}

.case-sub {
  margin-top: 6px;
  font-size: 12px;
  color: #64748B;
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

.next-room {
  font-size: 12px;
  color: #1269B5;
}

.next-name {
  margin-top: 2px;
  font-size: 22px;
  font-weight: 600;
  color: #0F172A;
}

.next-op {
  margin-top: 2px;
  font-size: 14px;
  color: #475569;
}

.next-sub {
  margin-top: 4px;
  font-size: 13px;
  color: #64748B;
}

.next-time {
  margin-top: 6px;
  font-size: 15px;
  font-variant-numeric: tabular-nums;
  color: #D97706;
}

.attention-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  max-height: 240px;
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

.tip-text {
  font-size: 12px;
  line-height: 20px;
  color: #64748B;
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

@media (max-width: 1279px) {
  .board-main {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>