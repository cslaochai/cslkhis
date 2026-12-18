<template>
  <div class="board" :class="{'board--wall': isWall}">
    <header class="board-head">
      <div class="head-title">
        <h1>手术室排程公告</h1>
        <p class="head-sub">
          <span>{{ dateText }}</span>
          <i class="sep"></i>
          <span>手术间 {{ roomCount }} 间 · 在用 {{ inUseCount }} 间</span>
          <i class="sep"></i>
          <span>{{ displayDate ? '回放 ' + displayDate + ' 排台' : '更新于 ' + (lastRefresh || '—') }}</span>
        </p>
      </div>
      <ul class="legend">
        <li class="lg-run"><i></i>手术中</li>
        <li class="lg-wait"><i></i>等待中</li>
        <li class="lg-done"><i></i>已完成</li>
        <li class="lg-idle"><i></i>空闲</li>
      </ul>
      <div class="head-clock">{{ clock }}</div>
    </header>

    <section class="kpi-row">
      <div class="kpi">
        <span>今日台次</span>
        <b>{{ stats.total }}</b>
      </div>
      <div class="kpi kpi--run">
        <span>手术中</span>
        <b>{{ stats.running }}</b>
      </div>
      <div class="kpi kpi--done">
        <span>已完成</span>
        <b>{{ stats.done }}</b>
      </div>
      <div class="kpi kpi--wait">
        <span>待开始</span>
        <b>{{ stats.pending }}</b>
      </div>
      <div class="kpi">
        <span>在用手术间</span>
        <b>{{ inUseCount }}<em>/{{ roomCount }}</em></b>
      </div>
      <div class="kpi kpi--progress">
        <div class="bar-head">
          <span>今日完成进度</span>
          <b>{{ progressPct }}%</b>
        </div>
        <div class="bar"><i :style="{width: progressPct + '%'}"></i></div>
      </div>
    </section>

    <main class="board-main">
      <p v-if="loadError" class="board-empty">公告数据加载失败：{{ loadError }}</p>
      <p v-else-if="!roomGroups.length && !loading" class="board-empty">今日无排台手术</p>

      <div v-else class="room-grid">
        <article
            v-for="room in roomGroups"
            :key="room.key"
            :class="['room-tile', 'is-' + room.tone]"
        >
          <header class="tile-head">
            <div class="tile-no">
              <b>{{ room.no || '—' }}</b>
              <small v-if="room.no">号间</small>
            </div>
            <p class="tile-loc">{{ room.location || (room.unregistered ? '未登记手术间' : '位置未填') }}</p>
            <em :class="['tile-badge', 'badge-' + room.tone]">{{ room.badgeText }}</em>
          </header>

          <p v-if="room.total" class="tile-counts">
            <span>今日 <b>{{ room.total }}</b></span>
            <span class="tc-run">进行中 <b>{{ room.running }}</b></span>
            <span class="tc-done">已完成 <b>{{ room.done }}</b></span>
            <span class="tc-wait">待开始 <b>{{ room.pending }}</b></span>
          </p>
          <p v-else class="tile-counts tile-counts--none">今日未排台</p>

          <div class="tile-body">
            <template v-if="room.focus">
              <p class="focus-label">{{ room.focusLabel }}</p>
              <div class="focus-line">
                <span class="focus-time">{{ room.focus.timeText }}</span>
                <span class="focus-name">{{ room.focus.patientName }}</span>
                <em v-if="room.focus.isEmergency === 1" class="focus-tag">急诊</em>
                <span class="focus-sex">{{ room.focus.genderText }}{{ room.focus.age ? ' · ' + room.focus.age + '岁' : '' }}</span>
              </div>
              <p class="focus-op">{{ room.focus.plannedOperationName || '术式未填写' }}</p>
              <p class="focus-sub">
                术者 {{ room.focus.surgeonName || '待定' }} · 麻醉 {{ room.focus.anesthetistName || '待派' }}
                <template v-if="room.focus.anesthesiaTypeText"> · {{ room.focus.anesthesiaTypeText }}</template>
              </p>
              <div v-if="room.focus.running" class="run-bar">
                <div class="run-bar-track">
                  <i :class="{'is-over': room.focus.bar.over}" :style="{width: room.focus.bar.pct + '%'}"></i>
                </div>
                <span :class="{'is-over': room.focus.bar.over}">{{ room.focus.bar.text }}</span>
              </div>
            </template>
            <p v-else class="tile-idle">空闲待用</p>
          </div>

          <footer v-if="room.footText" class="tile-foot">
            <span class="foot-next" :class="{muted: room.footMuted}">{{ room.footText }}</span>
            <span v-if="room.span" class="foot-span">{{ room.span }}</span>
          </footer>
        </article>
      </div>
    </main>

    <footer v-if="unfinished.length" class="board-foot">
      <span class="foot-title">跨日未完成 {{ unfinished.length }}</span>
      <ul>
        <li v-for="row in unfinished.slice(0, 6)" :key="row.id">
          {{ row.operationRoom || '未排间' }} · {{ row.patientName }} · {{ row.operationStatusText || '状态未明' }}
        </li>
        <li v-if="unfinished.length > 6" class="more">等 {{ unfinished.length }} 条，详见手术申请列表</li>
      </ul>
    </footer>
  </div>
</template>

<script setup>
/**
 * 手术室公告屏（手术室门口 / 家属等候区墙屏）
 *
 * 三条口径：
 * 1. 排台与状态只有一条来源 —— 手术申请单（/patient/inpatient/operationApply/listPage）；
 *    这里不推算「预计开始」，推出来的时间一旦和台上实际进度不一致，家属区就会围着屏幕吵。
 * 2. 手术间顺序取主数据 sortOrder（/operationRoom/selectList），不按名称字符串比：
 *    "10号手术间" 按字符串会排在 "1号手术间" 前面，屏幕上就是 10…19 再来 1…9。
 *    二十个间固定占位，没排台的间也显示（空闲），不然「今天这间到底做不做」看不出来。
 * 3. 状态码 0-待排期 1-已排期 2-术前核对完成 3-已完成 4-已取消；已取消的台不占「今日台次」。
 */
import {computed, onMounted, onUnmounted, ref} from 'vue';
import {useRoute} from 'vue-router';
import {getBoardOperationApplyListPage, getOperationRoomEnabled} from '@/api/inpatientOperation';
import {dateOnlyStr, localDateStr, localDateTimeStr, localTimeStr} from '@/lib/utils';

const REFRESH_MS = 15000;
/** 台上进度条与「剩余/超时」按 5 秒刷新：口径已经到秒，20 秒一跳会看不出在走 */
const PROGRESS_MS = 5000;

const route = useRoute();
/** 墙屏直开（/board/or）与工作区内页（/screens/or）只差一屏高度 */
const isWall = !!route.meta?.standalone;

const todayRows = ref([]);
const roomList = ref([]);
const displayDate = ref('');
const unfinished = ref([]);
const loading = ref(true);
const loadError = ref('');
const lastRefresh = ref('');
const clock = ref('');
const nowTs = ref(Date.now());
let refreshTimer = null;
let clockTimer = null;
let progressTimer = null;

const genderText = (g) => (g === 1 ? '男' : g === 2 ? '女' : '');

// 墙屏时钟/日期一律手写格式化：Intl 的 toLocaleString('zh-CN', …) 在院内旧浏览器上会忽略
// month/day 选项，直接回落成「2026/12/3」，屏幕上就出现了斜杠、不补零的日期。
const today = () => localDateStr();
const hhmm = (text) => (text ? String(text).slice(11, 16) : '');
const toTs = (text) => {
  if (!text) return 0;
  const t = new Date(String(text).replace(/-/g, '/')).getTime();
  return Number.isNaN(t) ? 0 : t;
};

const formatRange = (row) => {
  const start = hhmm(row.plannedStartTime);
  const end = hhmm(row.plannedEndTime);
  if (!start && !end) return '时间未定';
  return end ? start + '–' + end : start;
};

const dateText = computed(() => {
  const d = new Date(nowTs.value);
  const week = '日一二三四五六'[d.getDay()];
  return `${d.getFullYear()} 年 ${d.getMonth() + 1} 月 ${d.getDate()} 日 · 星期${week}`;
});

// 状态码口径：0-待排期 1-已排期 2-术前核对完成 3-已完成 4-已取消（以前 >=4 判完成，把「已取消」算成了做完）
const STATUS_DONE = 3;
const STATUS_CANCELLED = 4;
const isDone = (row) => !!row.operationEndTime || row.operationStatus === STATUS_DONE;
const isRunning = (row) => !!row.operationStartTime && !row.operationEndTime && !isDone(row);
const isCancelled = (row) => row.operationStatus === STATUS_CANCELLED;

/** 间号：从「12号手术间」里取数字，屏幕上一律两位对齐（01、02…20） */
const roomNo = (name) => {
  const m = /(\d+)/.exec(name || '');
  return m ? String(m[1]).padStart(2, '0') : '';
};

/** 手术间排序：主数据 sortOrder 优先；没有 sortOrder 的（未登记间）按间号数字兜底，最后才按名称 */
const roomRank = (room) => {
  if (typeof room.sortOrder === 'number') return room.sortOrder;
  const no = Number(roomNo(room.roomName));
  return Number.isNaN(no) ? 9000 : no;
};

const barOf = (card) => {
  const s = card.startTs;
  const e = toTs(card.plannedEndTime);
  if (!s || !e || e <= s) return {pct: 0, text: '', over: false};
  const now = nowTs.value;
  const pct = Math.max(0, Math.min(100, ((now - s) / (e - s)) * 100));
  // 「超时」的真相是：计划点到了，但台上还在做（或者仿真巡检还没把「完成」写回 HIS）。
  // 以前按分钟四舍五入，计划点过后 30 秒就显示「已超预计 1 分钟」，家属区看着像出了事故；
  // 现在不足一分钟按秒说，超过 10 分钟才升格成「待确认」——那才是真的卡住了。
  const leftMs = e - now;
  const over = leftMs < 0;
  const abs = Math.abs(leftMs);
  const stale = over && abs >= 10 * 60_000;
  const text = abs < 60_000
      ? `${over ? '已超预计' : '预计剩余'} ${Math.max(1, Math.round(abs / 1000))} 秒`
      : `${over ? '已超预计' : '预计剩余'} ${over ? Math.floor(abs / 60000) : Math.ceil(abs / 60000)} 分钟`
          + (stale ? ' · 待确认' : '');
  return {pct, over, stale, text};
};

const roomGroups = computed(() => {
  const groups = new Map();
  const ensure = (name) => {
    if (!groups.has(name)) {
      groups.set(name, {
        key: name,
        roomName: name,
        location: '',
        sortOrder: null,
        unregistered: false,
        total: 0,
        running: 0,
        done: 0,
        pending: 0,
        cards: [],
      });
    }
    return groups.get(name);
  };

  // 先按主数据铺满二十个间：顺序、楼层、间号都从主数据来，没排台的间也留位
  for (const r of roomList.value) {
    const g = ensure(r.roomName);
    g.location = r.location || '';
    g.sortOrder = typeof r.sortOrder === 'number' ? r.sortOrder : null;
  }

  for (const row of todayRows.value) {
    const name = row.operationRoom || '未排间';
    const g = ensure(name);
    if (g.sortOrder === null && !roomList.value.length) g.unregistered = true;
    g.cards.push({
      ...row,
      timeText: formatRange(row),
      genderText: genderText(row.gender),
      running: isRunning(row),
      done: isDone(row),
      cancelled: isCancelled(row),
      startTs: toTs(row.plannedStartTime),
    });
  }

  const list = [...groups.values()];
  for (const g of list) {
    g.cards.sort((a, b) => a.startTs - b.startTs);
    const live = g.cards.filter(c => !c.cancelled);
    g.total = live.length;
    g.done = live.filter(c => c.done).length;
    g.running = live.filter(c => c.running).length;
    g.pending = Math.max(0, g.total - g.done - g.running);

    const current = live.find(c => c.running) || null;
    const next = live.find(c => !c.done && !c.running) || null;
    const last = live[live.length - 1] || null;

    // 一块牌子只讲一件事：台上那台最大，没有台上的就讲下一台，都做完了就报最后一台
    g.focus = current || next || last;
    g.focusLabel = current ? '手术进行中' : next ? '下一台' : last ? '今日最后一台' : '';
    if (current) current.bar = barOf(current);

    // 底条只讲「聚焦这台之后」的事，不跟大块重复：
    // 台上那台在跑 → 报下一台；大块本身就是下一台 → 报后面还剩几台；全做完了 → 报收工
    if (current) {
      g.footText = next ? `下一台 ${next.timeText} · ${next.patientName}` : '今日待开始台次已排完';
      g.footMuted = !next;
    } else if (next) {
      const rest = g.pending - 1;
      g.footText = rest > 0 ? `其后还有 ${rest} 台待开始` : '本间今日最后一台';
      g.footMuted = rest <= 0;
    } else if (g.done > 0) {
      g.footText = `今日 ${g.total} 台已全部完成`;
      g.footMuted = true;
    } else {
      g.footText = '';
      g.footMuted = true;
    }

    // 状态：有台上的就是「手术中」，还有下一台的是「等待中」，排过台且都做完的是「已完成」，其余「空闲」
    if (current) {
      g.tone = 'run';
      g.badgeText = '手术中';
    } else if (next) {
      g.tone = 'wait';
      g.badgeText = '等待中';
    } else if (g.done > 0) {
      g.tone = 'done';
      g.badgeText = '已完成';
    } else {
      g.tone = 'idle';
      g.badgeText = '空闲';
    }

    const first = live[0];
    g.span = first && last
        ? `${hhmm(first.plannedStartTime)}–${hhmm(last.plannedEndTime)}`
        : '';
    g.no = roomNo(g.roomName);
    g.rank = roomRank(g);
  }

  return list
      .filter(g => g.total > 0 || g.sortOrder !== null)
      .sort((a, b) => a.rank - b.rank || a.roomName.localeCompare(b.roomName, 'zh-CN'));
});

const stats = computed(() => {
  // 已取消的台次不算「今日台次」：家属看的是今天还做不做手术，取消了的不能占数
  const all = todayRows.value.filter(row => !isCancelled(row));
  const done = all.filter(isDone).length;
  const running = all.filter(isRunning).length;
  return {total: all.length, running, done, pending: Math.max(0, all.length - done - running)};
});

const roomCount = computed(() => (roomList.value.length || roomGroups.value.filter(r => !r.unregistered).length || 0));
const inUseCount = computed(() => roomGroups.value.filter(r => r.total > 0).length);
const progressPct = computed(() => (stats.value.total ? Math.round((stats.value.done / stats.value.total) * 100) : 0));

async function load({silent = false} = {}) {
  if (!silent) {
    loading.value = true;
    loadError.value = '';
  }
  try {
    const date = today();
    const [todayRes, unfinishedRes, roomRes] = await Promise.all([
      // 单日上限已经放到 150 台，这里必须一次把整天取全，不能只取前 100 条
      getBoardOperationApplyListPage({plannedDateFrom: date, plannedDateTo: date, pageNum: 1, pageSize: 300}),
      getBoardOperationApplyListPage({unfinishedOnly: 1, pageNum: 1, pageSize: 30}),
      getOperationRoomEnabled().catch(() => null),
    ]);
    let rows = todayRes.data?.records || [];
    displayDate.value = '';
    // 今天还没排台（或排台日已过）时，回放最近一个「已排台」的日子，并在标题写清楚是哪天。
    if (!rows.length) {
      const recent = await getBoardOperationApplyListPage({pageNum: 1, pageSize: 100});
      const dated = (recent.data?.records || []).filter(row => row.plannedStartTime);
      const dates = [...new Set(dated.map(row => dateOnlyStr(row.plannedStartTime)))].sort();
      const latest = dates[dates.length - 1];
      if (latest) {
        rows = dated.filter(row => dateOnlyStr(row.plannedStartTime) === latest);
        displayDate.value = latest;
      }
    }
    todayRows.value = rows;
    // 「跨日未完成」只留真上过台的：有手术间、状态停在已排期/术前核对完成。
    // 后端 unfinishedOnly 会把「待排期」也带出来，那些还躺在排台池里（连手术间都没有），
    // 家属区屏幕上刷一排「未排间 · 待排期」既没信息量，也遮住了真正该催的那几台。
    unfinished.value = (unfinishedRes.data?.records || []).filter(row =>
        row.operationRoom && (row.operationStatus === 1 || row.operationStatus === 2));
    if (roomRes?.data) roomList.value = roomRes.data;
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
  progressTimer = setInterval(() => {
    nowTs.value = Date.now();
  }, PROGRESS_MS);
});

onUnmounted(() => {
  clearInterval(refreshTimer);
  clearInterval(clockTimer);
  clearInterval(progressTimer);
});
</script>

<style scoped>
.board {
  --ink: #0F172A;
  --ink-2: #475569;
  --ink-3: #7C8DA3;
  --line: #DBE3EC;
  --brand: #1269B5;
  --run: #0E9488;
  --wait: #C2740B;
  --done: #64748B;

  display: flex;
  flex-direction: column;
  gap: 12px;
  /* 工作区内按页面可视高度铺满；墙屏直开在下面改回整屏 */
  min-height: calc(100vh - var(--his-header-h) - 24px);
  padding: 16px 20px 18px;
  color: var(--ink);
  background: #EEF2F7;
}

.board.board--wall {
  min-height: 100vh;
}

.board-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 16px 24px;
  padding: 0 2px 12px;
  border-bottom: 1px solid var(--line);
}

.head-title {
  flex: 1;
  min-width: 320px;
}

.head-title h1 {
  font-size: 24px;
  font-weight: 700;
  letter-spacing: 1px;
  color: var(--ink);
}

.head-sub {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  margin-top: 4px;
  font-size: 13px;
  color: #64748B;
}

.head-sub .sep {
  display: inline-block;
  width: 1px;
  height: 11px;
  margin: 0 8px;
  background: #CBD5E1;
}

.legend {
  display: flex;
  align-items: center;
  gap: 14px;
  font-size: 12px;
  color: var(--ink-2);
}

.legend li {
  display: flex;
  align-items: center;
  gap: 6px;
}

.legend i {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #CBD5E1;
}

.lg-run i { background: var(--run); }
.lg-wait i { background: #E4A33B; }
.lg-done i { background: #94A3B8; }
.lg-idle i { background: #D8DFE8; border: 1px solid #C3CDDA; }

.head-clock {
  font-size: 22px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  letter-spacing: .5px;
  color: var(--brand);
}

.kpi-row {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr)) minmax(220px, 1.4fr);
  gap: 10px;
}

.kpi {
  padding: 8px 14px;
  background: #FFFFFF;
  border: 1px solid var(--line);
  border-radius: 10px;
  box-shadow: 0 1px 2px rgba(15, 23, 42, .04);
}

.kpi span {
  display: block;
  font-size: 12px;
  color: var(--ink-3);
}

.kpi b {
  font-size: 26px;
  font-weight: 700;
  line-height: 1.25;
  font-variant-numeric: tabular-nums;
  color: var(--ink);
}

.kpi b em {
  margin-left: 2px;
  font-size: 14px;
  font-style: normal;
  font-weight: 500;
  color: var(--ink-3);
}

.kpi--run b { color: var(--run); }
.kpi--done b { color: var(--ink-2); }
.kpi--wait b { color: var(--wait); }

.kpi--progress {
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 8px;
}

.bar-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
}

.bar-head b {
  font-size: 18px;
  color: var(--brand);
}

.bar {
  height: 8px;
  overflow: hidden;
  background: #E7EDF4;
  border-radius: 99px;
}

.bar i {
  display: block;
  height: 100%;
  background: linear-gradient(90deg, #3E9BDD, var(--brand));
  border-radius: 99px;
  transition: width .6s ease;
}

.board-main {
  flex: 1;
  min-height: 0;
}

.room-grid {
  /* 二十个手术间按屏宽自适应，一屏尽量铺全，不用滑屏找间号 */
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 12px;
  align-content: start;
}

.room-tile {
  display: flex;
  flex-direction: column;
  min-width: 0;
  background: #FFFFFF;
  border: 1px solid var(--line);
  border-left: 4px solid #D8DFE8;
  border-radius: 10px;
  box-shadow: 0 1px 2px rgba(15, 23, 42, .04);
}

.room-tile.is-run {
  border-left-color: var(--run);
  box-shadow: 0 0 0 1px rgba(14, 148, 136, .18), 0 2px 8px rgba(14, 148, 136, .12);
}

.room-tile.is-wait { border-left-color: #E4A33B; }
.room-tile.is-done { border-left-color: #94A3B8; }

.room-tile.is-idle {
  border-left-color: #D8DFE8;
  border-style: dashed;
  background: #FAFCFE;
}

.tile-head {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 12px 6px;
}

.tile-no {
  display: flex;
  align-items: baseline;
  gap: 2px;
  min-width: 44px;
  color: var(--ink);
}

.tile-no b {
  font-size: 26px;
  font-weight: 700;
  line-height: 1;
  font-variant-numeric: tabular-nums;
  letter-spacing: -1px;
}

.tile-no small {
  font-size: 11px;
  color: var(--ink-3);
}

.tile-loc {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  font-size: 12px;
  color: var(--ink-3);
  white-space: nowrap;
  text-overflow: ellipsis;
}

.tile-counts {
  display: flex;
  flex-wrap: wrap;
  gap: 2px 10px;
  padding: 0 12px 7px;
  font-size: 11px;
  color: #8A99AC;
  border-bottom: 1px solid #F1F5F9;
}

.tile-counts b {
  font-size: 13px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  color: var(--ink-2);
}

.tile-counts .tc-run b { color: var(--run); }
.tile-counts .tc-done b { color: #64748B; }
.tile-counts .tc-wait b { color: var(--wait); }

.tile-counts--none { color: #A9B6C6; }

.tile-badge {
  flex: none;
  padding: 2px 8px;
  font-size: 11px;
  font-style: normal;
  font-weight: 600;
  color: #64748B;
  background: #F1F5F9;
  border-radius: 99px;
}

.badge-run { color: #0B7C72; background: #D5F5F0; }
.badge-wait { color: #9A5B06; background: #FDF0DA; }
.badge-done { color: #51607A; background: #EDF1F6; }
.badge-idle { color: #8A99AC; background: #F4F7FA; }

.tile-body {
  flex: 1;
  padding: 10px 12px 8px;
}

.focus-label {
  font-size: 11px;
  font-weight: 600;
  letter-spacing: .5px;
  color: var(--ink-3);
}

.is-run .focus-label { color: var(--run); }
.is-wait .focus-label { color: var(--wait); }

.focus-line {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-top: 2px;
}

.focus-time {
  font-size: 15px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--ink-2);
}

.focus-name {
  font-size: 20px;
  font-weight: 700;
  color: var(--ink);
}

.focus-sex {
  font-size: 12px;
  color: var(--ink-3);
}

.focus-tag {
  padding: 0 5px;
  font-size: 11px;
  font-style: normal;
  font-weight: 600;
  color: #B91C1C;
  background: #FEE2E2;
  border-radius: 3px;
}

.focus-op {
  margin-top: 2px;
  overflow: hidden;
  font-size: 13px;
  color: var(--ink-2);
  white-space: nowrap;
  text-overflow: ellipsis;
}

.focus-sub {
  margin-top: 4px;
  overflow: hidden;
  font-size: 12px;
  color: #64748B;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.run-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 8px;
}

.run-bar-track {
  flex: 1;
  height: 5px;
  overflow: hidden;
  background: #E2E8F0;
  border-radius: 99px;
}

.run-bar-track i {
  display: block;
  height: 100%;
  background: var(--run);
  border-radius: 99px;
  transition: width .6s ease;
}

.run-bar-track i.is-over { background: #DC2626; }

.run-bar span {
  flex: none;
  font-size: 11px;
  font-variant-numeric: tabular-nums;
  color: #0B7C72;
}

.run-bar span.is-over { color: #DC2626; }

.tile-idle {
  padding: 16px 0;
  font-size: 13px;
  text-align: center;
  color: #A9B6C6;
}

.tile-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 7px 12px;
  font-size: 11px;
  color: #7C8DA3;
  background: #F8FAFC;
  border-top: 1px solid #F1F5F9;
  border-radius: 0 0 8px 0;
}

.foot-next {
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.foot-next.muted { color: #A9B6C6; }

.foot-span {
  flex: none;
  font-variant-numeric: tabular-nums;
  color: #94A3B8;
}

.board-foot {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 8px 12px;
  background: #FFF8E8;
  border: 1px solid #F3E0B8;
  border-radius: 8px;
}

.foot-title {
  flex: none;
  padding: 2px 8px;
  font-size: 12px;
  font-weight: 600;
  color: #9A5B06;
  background: #FCEBCB;
  border-radius: 99px;
}

.board-foot ul {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 18px;
  overflow: hidden;
  font-size: 12px;
  color: #6B5220;
}

.board-foot .more { color: #9A7C3F; }

.panel-empty,
.board-empty {
  font-size: 13px;
  color: #94A3B8;
}

.board-empty {
  padding: 48px 0;
  text-align: center;
}

@media (max-width: 1279px) {
  .kpi-row {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 1023px) {
  .room-grid {
    grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  }

  .kpi-row {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>