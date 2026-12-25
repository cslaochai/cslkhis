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
          <i v-if="!displayDate && dataFreshText" class="sep"></i>
          <span v-if="!displayDate && dataFreshText" :class="['head-fresh', {'is-stale': dataStaleMin >= STALE_MIN}]">
            {{ dataFreshText }}
          </span>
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

      <div v-else class="board-scroll">
        <div class="matrix" :style="{'--cols': roomGroups.length}">
          <!-- 列头 = 手术间（01…20），顺序取主数据 sortOrder；横滚时列头跟着走 -->
          <div
              v-for="room in roomGroups"
              :key="'head-' + room.key"
              :class="['col-head', 'is-' + room.tone]"
          >
            <div class="ch-line">
              <b class="ch-no">{{ room.no || '—' }}</b>
              <small v-if="room.no" class="ch-unit">号间</small>
              <em :class="['ch-badge', 'badge-' + room.tone]">{{ room.badgeText }}</em>
            </div>
            <p class="ch-loc">{{ room.location || (room.unregistered ? '未登记手术间' : '位置未填') }}</p>
            <p v-if="room.remark" class="ch-note">{{ room.remark }}</p>
            <p v-if="room.total" class="ch-counts">
              今日 <b>{{ room.total }}</b> 台
              <span class="cc-done">完成 <b>{{ room.done }}</b></span>
              <span v-if="room.running" class="cc-run">台上 <b>{{ room.running }}</b></span>
              <span v-else class="cc-wait">待做 <b>{{ room.pending }}</b></span>
            </p>
            <p v-else class="ch-counts is-none">{{ room.idleText }}</p>
          </div>

          <!-- 列体 = 该间今天的台次，按计划开始时间从上往下排 -->
          <div
              v-for="room in roomGroups"
              :key="'body-' + room.key"
              :class="['col-body', 'is-' + room.tone]"
          >
            <article
                v-for="c in room.cards"
                :key="c.id"
                :class="['case', 'is-' + caseTone(c)]"
                role="button"
                tabindex="0"
                @click="openCase(c, room)"
                @keydown.enter="openCase(c, room)"
            >
              <div class="case-top">
                <span class="case-time">{{ c.timeText }}</span>
                <em :class="['case-state', 'st-' + caseTone(c)]">{{ caseLabel(c) }}</em>
              </div>
              <p class="case-name">
                {{ c.patientName || '姓名未填' }}
                <span class="case-sex">{{ c.genderText }}{{ c.age ? ' · ' + c.age + '岁' : '' }}</span>
                <em v-if="c.isEmergency === 1" class="case-emg">急诊</em>
              </p>
              <p class="case-op" :title="c.plannedOperationName || ''">{{ c.plannedOperationName || '术式未填写' }}</p>
              <p class="case-sub">
                <span>术者 <b>{{ c.surgeonName || '待定' }}</b></span>
                <span class="case-extra">助 <b>{{ personNames(c.assistantName) || '待排' }}</b></span>
              </p>
              <p class="case-sub">麻醉 <b>{{ c.anesthetistName || '待派' }}</b></p>
              <p class="case-sub">护理 <b>{{ nurseLine(c) }}</b></p>
              <div v-if="c.running && c.bar" class="run-bar">
                <div class="run-bar-track">
                  <i :class="{'is-over': c.bar.over, 'is-stale': c.bar.staleData}" :style="{width: c.bar.pct + '%'}"></i>
                </div>
                <span :class="{'is-over': c.bar.over, 'is-stale': c.bar.staleData}">{{ c.bar.text }}</span>
              </div>
            </article>
            <p v-if="!room.cards.length" class="col-idle">空闲待用</p>
          </div>
        </div>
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

    <!-- 台次详情：家属/同事在屏上点某台看这台是谁做、谁麻、谁巡回谁洗手，屏本身放不下这些 -->
    <el-dialog
        v-model="detailOpen"
        :title="detail ? '台次详情 · ' + (detail.roomName || '未排间') : '台次详情'"
        width="780px"
        top="6vh"
        append-to-body
        class="or-case-dialog"
    >
      <div v-if="detail" class="dt">
        <div class="dt-head">
          <b class="dt-pname">{{ detail.patientName || '姓名未填' }}</b>
          <span class="dt-sex">{{ detail.genderText }}{{ detail.age ? ' · ' + detail.age + '岁' : '' }}</span>
          <em :class="['dt-state', 'st-' + detail.tone]">{{ detail.stateText }}</em>
          <em v-if="detail.isEmergency === 1" class="dt-emg">急诊</em>
          <span class="dt-slot">{{ detail.timeText }}</span>
        </div>

        <div class="dt-block">
          <div class="dt-line">
            <label>术式</label>
            <span class="dt-strong">{{ detail.actualOperationName || detail.plannedOperationName || '未填写' }}
              <i v-if="detail.plannedOperationCode" class="dt-code">{{ detail.plannedOperationCode }}</i>
            </span>
          </div>
          <div class="dt-line">
            <label>术前诊断</label>
            <span>{{ detail.preopDiagnosis || '未填写' }}</span>
          </div>
          <div class="dt-line">
            <label>级别</label>
            <span>
              {{ detail.operationLevelText || '—' }}
              <i class="dt-sep">|</i>{{ detail.anesthesiaTypeText || '麻醉方式未填' }}
              <i class="dt-sep">|</i>{{ detail.incisionLevelText || '切口未分级' }}
            </span>
          </div>
        </div>

        <div class="dt-team">
          <div class="dt-member is-lead">
            <label>主刀</label>
            <b>{{ detail.surgeonName || '待定' }}</b>
          </div>
          <div class="dt-member">
            <label>助手（一助/二助）</label>
            <b>{{ assistantNames || '待排' }}</b>
          </div>
          <div class="dt-member">
            <label>麻醉医师</label>
            <b>{{ detail.anesthetistName || '待派' }}</b>
          </div>
          <div class="dt-member">
            <label>巡回护士</label>
            <b>{{ detail.circulatingNurseName || '待派' }}</b>
          </div>
          <div class="dt-member">
            <label>器械护士（洗手）</label>
            <b>{{ detail.scrubNurseName || '待派' }}</b>
          </div>
        </div>

        <div class="dt-block dt-block--sub">
          <div class="dt-line"><label>来源</label><span>{{ detail.applyDeptName || '—' }}{{ detail.applyWardName ? ' · ' + detail.applyWardName : '' }}{{ detail.applyBedNo ? ' · ' + detail.applyBedNo + ' 床' : '' }}</span></div>
          <div class="dt-line"><label>申请医师</label><span>{{ detail.applyDoctorName || '—' }}</span></div>
          <div class="dt-line"><label>手术间</label><span>{{ detail.roomName || '未排间' }}{{ detail.roomLocation ? ' · ' + detail.roomLocation : '' }}</span></div>
          <div class="dt-line"><label>实际时间</label><span>{{ actualTimeText }}</span></div>
          <div class="dt-line"><label>排台</label><span>{{ detail.scheduleDoctorName || '—' }}{{ detail.scheduleTime ? ' · ' + shortTime(detail.scheduleTime) : '' }}</span></div>
          <div class="dt-line"><label>审批</label><span>{{ detail.approvalStatusText || '—' }}{{ detail.approverName ? ' · ' + detail.approverName : '' }}</span></div>
        </div>
      </div>
    </el-dialog>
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
/**
 * 全院台次多少分钟没有任何变动，就认为写回端停了。
 *
 * <p>一台 3 小时的搭桥在台上不动是正常的（数据不会变），但二十个间里总有台在开台/收台；
 * 全院一起停在某一刻不动，是「巡检/写回断了」，不该按墙钟显示成「手术超时」。
 */
const STALE_MIN = 30;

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

/**
 * 今日台次里最后一次「业务上真的动了一步」的时刻（已完成台也算）。
 *
 * <p>它回答的是「这份数据多久没动过」，不是「哪台手术做久了」。台上超时但别的间还在开收台，
 * 说明写回正常，那就是真超时；全院停在同一刻，才是写回端断了。
 *
 * <p>取业务时间字段的最大值，不只看 update_time：HIS 里按条件 update 的台次（simlab 开台/收台
 * 走的就是这种）不会刷新 update_time，实测今天全部 33 行的 update_time 都停在排台那一刻。
 * 只认 update_time 会把「正在开台收台」判成「数据不动」。
 */
const FRESH_FIELDS = [
  'operationEndTime', 'operationStartTime', 'finishTime',
  'preopCheckTime', 'confirmTime', 'scheduleTime', 'updateTime',
];

const dataFreshAt = computed(() => {
  let max = 0;
  for (const row of todayRows.value) {
    for (const key of FRESH_FIELDS) {
      const t = toTs(row[key]);
      if (t > max) max = t;
    }
  }
  return max;
});

const dataStaleMin = computed(() => {
  const at = dataFreshAt.value;
  return at ? Math.max(0, Math.floor((nowTs.value - at) / 60_000)) : 0;
});

const dataFreshText = computed(() => {
  // 老后端没有 updateTime：宁可不显示，也不能拿「刷新时刻」冒充数据变动时刻
  if (!dataFreshAt.value) return '';
  if (dataStaleMin.value >= STALE_MIN) return `台次数据已 ${dataStaleMin.value} 分钟无变动`;
  return `台次数据 ${localTimeStr(new Date(dataFreshAt.value)).slice(0, 5)} 变动`;
});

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

/** 单张台次卡的状态口径：已取消 > 已完成 > 手术中 > 待开始 */
const caseTone = (c) => (c.cancelled ? 'cancel' : c.done ? 'done' : c.running ? 'run' : 'wait');
const CASE_LABELS = {run: '手术中', wait: '待开始', done: '已完成', cancel: '已取消'};
/** 计划点过了 10 分钟还没开台：写「延误」而不是一直挂「待开始」——前者是现状，后者像排错了 */
const caseLabel = (c) => {
  if (caseTone(c) === 'wait' && c.startTs && nowTs.value - c.startTs >= 10 * 60_000) {
    // 全院数据一起停了：这台没开台不是手术室延误，是没人把状态写回来，屏上只提示待核对
    return dataStaleMin.value >= STALE_MIN ? '待核对' : '延误';
  }
  return CASE_LABELS[caseTone(c)];
};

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
  // 超时 + 全院数据停在同一刻：这台多半是「没人写回完成」，不是手术真的超了这么久。
  // 红降琥珀、文案直说数据多久没更新，家属区看到的是「待核对」而不是「事故」。
  const staleData = stale && dataStaleMin.value >= STALE_MIN;
  const text = abs < 60_000
      ? `${over ? '已超预计' : '预计剩余'} ${Math.max(1, Math.round(abs / 1000))} 秒`
      : `${over ? '已超预计' : '预计剩余'} ${over ? Math.floor(abs / 60000) : Math.ceil(abs / 60000)} 分钟`
          + (over ? (staleData ? ` · 数据 ${dataStaleMin.value} 分钟未更新` : stale ? ' · 待确认' : '') : '');
  return {pct, over, stale, staleData, text};
};

const roomGroups = computed(() => {
  const groups = new Map();
  const ensure = (name) => {
    if (!groups.has(name)) {
      groups.set(name, {
        key: name,
        roomName: name,
        location: '',
        remark: '',
        idleText: '今日未排台',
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
    // 主数据备注（洁净级别/负压）直接上屏：20 号间是负压间，白天不排择期，
    // 空着不是"漏排"，家属区看到「夜间值班」才不会以为手术被取消了。
    g.remark = r.remark || '';
    if (/负压/.test(g.remark)) g.idleText = '夜间值班 · 白天不排择期';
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

    // 台上那台单独挂进度条；列里每张台次卡自己讲自己的时间与状态，不再做「本间焦点大卡」
    for (const c of g.cards) {
      if (c.running) c.bar = barOf(c);
    }

    const current = live.find(c => c.running) || null;
    const next = live.find(c => !c.done && !c.running) || null;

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

// ---------- 台次详情弹框 ----------
// 屏上每张卡只放得下患者、术式、术者、麻醉；家属最常问的是「谁给我做、谁是麻醉、
// 谁在手术间里转」，这些字段列表接口本来就带回来了，点开就地展示，不再跳手术申请列表。
const detailOpen = ref(false);
const detail = ref(null);

/** 点开时把卡片状态、间位置一起带上：卡片是排台的快照，15 秒后 load 会换新对象 */
function openCase(card, room) {
  detail.value = {
    ...card,
    roomName: room?.roomName || card.operationRoom || '',
    roomLocation: room?.location || '',
    stateText: caseLabel(card),
    tone: caseTone(card),
  };
  detailOpen.value = true;
}

/** 助手只存了 id 串与姓名字串，姓名字串里多人用「、」分隔 */
const personNames = (raw) => {
  if (!raw) return '';
  return String(raw).split(/[、,，]/).map(s => s.trim()).filter(Boolean).join('、');
};

const assistantNames = computed(() => personNames(detail.value?.assistantName));

const nurseLine = (row) => [
  `巡回 ${row?.circulatingNurseName || '待派'}`,
  `器械 ${row?.scrubNurseName || '待派'}`
].join(' / ');

/** 时刻只到分钟：屏上不需要秒，秒会让同一台在两次刷新间看起来变了个时间 */
const shortTime = (text) => (text ? String(text).replace('T', ' ').slice(0, 16) : '');

const actualTimeText = computed(() => {
  const d = detail.value;
  if (!d) return '未开台';
  const start = shortTime(d.operationStartTime);
  const end = shortTime(d.operationEndTime);
  if (start && end) return `${start} — ${end.slice(11)}`;
  if (start) return `${start} 开始，未结束`;
  return '未开台';
});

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
  gap: 10px;
  /* 整块按可视高度定死，滚动条只出现在台次区，页头和列头永远可见 */
  height: calc(100vh - var(--his-header-h, 0px) - 24px);
  min-height: 480px;
  overflow: hidden;
  padding: 14px 20px 16px;
  color: var(--ink);
  background: #EEF2F7;
}

.board.board--wall {
  height: 100vh;
  min-height: 0;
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

/* 台次数据长期不变动：只提示「这份数据多久没动」，不替手术室下超时结论 */
.head-sub .head-fresh {
  font-variant-numeric: tabular-nums;
}

.head-sub .head-fresh.is-stale {
  font-weight: 700;
  color: #B45309;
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
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 22px;
  padding: 7px 14px;
  background: #FFFFFF;
  border: 1px solid var(--line);
  border-radius: 10px;
  box-shadow: 0 1px 2px rgba(15, 23, 42, .04);
}

.kpi {
  display: flex;
  align-items: baseline;
  gap: 6px;
}

.kpi span {
  font-size: 12px;
  color: var(--ink-3);
}

.kpi b {
  font-size: 19px;
  font-weight: 700;
  line-height: 1.2;
  font-variant-numeric: tabular-nums;
  color: var(--ink);
}

.kpi b em {
  margin-left: 2px;
  font-size: 12px;
  font-style: normal;
  font-weight: 500;
  color: var(--ink-3);
}

.kpi--run b { color: var(--run); }
.kpi--done b { color: var(--ink-2); }
.kpi--wait b { color: var(--wait); }

.kpi--progress {
  flex: 1;
  min-width: 220px;
  display: flex;
  align-items: center;
  gap: 12px;
}

.bar-head {
  display: flex;
  align-items: baseline;
  gap: 6px;
  flex: none;
}

.bar-head b {
  font-size: 14px;
  color: var(--brand);
}

.bar {
  flex: 1;
  height: 6px;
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
  flex: 1 1 auto;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

/* 一条滚动容器同时管横纵：列头 sticky 在顶部，往下滚看得见间号，往右滚一起走 */
.board-scroll {
  flex: 1 1 auto;
  min-height: 0;
  overflow: auto;
  overscroll-behavior: contain;
  border-top: 1px solid var(--line);
  border-left: 1px solid var(--line);
  border-radius: 10px;
  background: #FFFFFF;
}

.board-scroll::-webkit-scrollbar {
  width: 10px;
  height: 10px;
}

.board-scroll::-webkit-scrollbar-thumb {
  background: #C3CDDA;
  border: 2px solid #EEF2F7;
  border-radius: 6px;
}

.board-scroll::-webkit-scrollbar-track {
  background: #EEF2F7;
}

.matrix {
  display: grid;
  grid-auto-flow: row;
  grid-template-columns: repeat(var(--cols, 20), 252px);
  /* 列头一行按内容，台次区吃满剩余高度：空间也留一条到底的车道，不出现半截白块 */
  grid-template-rows: auto 1fr;
  align-items: stretch;
  min-width: min-content;
  min-height: 100%;
}

.board--wall .matrix {
  grid-template-columns: repeat(var(--cols, 20), 280px);
}

.col-head {
  position: sticky;
  top: 0;
  z-index: 2;
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 8px 10px;
  background: #F4F7FB;
  border-right: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
}

.col-head.is-run { background: #EAF8F6; }
.col-head.is-wait { background: #FDF6E9; }

.ch-line {
  display: flex;
  align-items: baseline;
  gap: 3px;
}

.ch-no {
  font-size: 22px;
  font-weight: 700;
  line-height: 1;
  font-variant-numeric: tabular-nums;
  letter-spacing: -1px;
  color: var(--ink);
}

.ch-unit {
  font-size: 11px;
  color: var(--ink-3);
}

.ch-badge {
  margin-left: auto;
  flex: none;
  padding: 1px 7px;
  font-size: 11px;
  font-style: normal;
  font-weight: 600;
  color: #64748B;
  background: #FFFFFF;
  border-radius: 99px;
}

.badge-run { color: #0B7C72; background: #D5F5F0; }
.badge-wait { color: #9A5B06; background: #FDF0DA; }
.badge-done { color: #51607A; background: #EDF1F6; }
.badge-idle { color: #8A99AC; background: #FFFFFF; }

.ch-loc {
  overflow: hidden;
  font-size: 11px;
  color: var(--ink-3);
  white-space: nowrap;
  text-overflow: ellipsis;
}

.ch-note {
  overflow: hidden;
  font-size: 11px;
  font-weight: 600;
  color: #8A99AC;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.ch-counts {
  display: flex;
  flex-wrap: wrap;
  gap: 0 8px;
  font-size: 11px;
  color: #8A99AC;
}

.ch-counts b {
  font-size: 12px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  color: var(--ink-2);
}

.ch-counts .cc-run b { color: var(--run); }
.ch-counts .cc-wait b { color: var(--wait); }
.ch-counts.is-none { color: #A9B6C6; }

.col-body {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 8px;
  min-height: 132px;
  background: #FAFCFE;
  border-right: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
}

.col-idle {
  padding: 30px 0;
  font-size: 13px;
  text-align: center;
  color: #A9B6C6;
}

.case {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 9px 11px 10px;
  background: #FFFFFF;
  border: 1px solid #E4EBF3;
  border-left: 3px solid #D8DFE8;
  border-radius: 8px;
  cursor: pointer;
  transition: box-shadow .15s ease, transform .15s ease;
}

.case:hover,
.case:focus-visible {
  outline: none;
  box-shadow: 0 4px 14px rgba(15, 23, 42, .12);
  transform: translateY(-1px);
}

.case.is-run {
  border-left-color: var(--run);
  box-shadow: 0 0 0 1px rgba(14, 148, 136, .16);
}

.case.is-wait { border-left-color: #E4A33B; }
.case.is-done { border-left-color: #94A3B8; background: #F7F9FC; }
.case.is-cancel { border-left-color: #E3C7C7; background: #FBF8F8; opacity: .72; }

.case-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.case-time {
  font-size: 14px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  color: var(--ink-2);
}

.case-state {
  flex: none;
  padding: 1px 7px;
  font-size: 12px;
  font-style: normal;
  font-weight: 700;
  border-radius: 99px;
}

.st-run { color: #0B7C72; background: #D5F5F0; }
.st-wait { color: #9A5B06; background: #FDF0DA; }
.st-done { color: #51607A; background: #EDF1F6; }
.st-cancel { color: #8A99AC; background: #F1F1F1; }

.case-name {
  font-size: 17px;
  font-weight: 800;
  line-height: 1.25;
  letter-spacing: .2px;
  color: var(--ink);
}

.case-sex {
  margin-left: 3px;
  font-size: 12px;
  font-weight: 400;
  color: var(--ink-3);
}

.case-emg {
  margin-left: 4px;
  padding: 0 4px;
  font-size: 10px;
  font-style: normal;
  font-weight: 600;
  color: #B91C1C;
  background: #FEE2E2;
  border-radius: 3px;
}

.case-op {
  display: -webkit-box;
  overflow: hidden;
  font-size: 13.5px;
  font-weight: 500;
  line-height: 1.35;
  color: var(--ink-2);
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.case-sub {
  overflow: hidden;
  font-size: 12.5px;
  line-height: 1.4;
  color: #64748B;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.case-sub b {
  margin-left: 2px;
  font-weight: 700;
  color: var(--ink-2);
}

.case-extra {
  margin-left: 10px;
}

.run-bar {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 5px;
}

.run-bar-track {
  flex: 1;
  height: 4px;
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
  font-size: 10px;
  font-variant-numeric: tabular-nums;
  color: #0B7C72;
}

.run-bar span.is-over { color: #DC2626; }

/* 超时但全院数据停住：红降琥珀，避免把「写回端没推进」读成「手术出了状况」 */
.run-bar-track i.is-stale { background: #B45309; }
.run-bar span.is-stale { color: #B45309; }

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

@media (max-width: 1023px) {
  .matrix {
    grid-template-columns: repeat(var(--cols, 20), 224px);
  }
}

/* ---------- 台次详情弹框 ---------- */
.dt {
  font-size: 13px;
  color: var(--ink-2);
}

.dt-head {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--line);
}

.dt-pname {
  font-size: 20px;
  font-weight: 800;
  color: var(--ink);
}

.dt-sex {
  font-size: 13px;
  color: var(--ink-3);
}

.dt-state {
  padding: 1px 8px;
  font-size: 12px;
  font-style: normal;
  font-weight: 700;
  border-radius: 99px;
}

.dt-emg {
  padding: 1px 6px;
  font-size: 11px;
  font-style: normal;
  font-weight: 700;
  color: #B91C1C;
  background: #FEE2E2;
  border-radius: 3px;
}

.dt-slot {
  margin-left: auto;
  font-size: 13px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  color: var(--ink-2);
}

.dt-block {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 10px 0;
  border-bottom: 1px solid var(--line);
}

.dt-block--sub {
  gap: 5px;
  border-bottom: none;
}

.dt-line {
  display: flex;
  gap: 10px;
  line-height: 1.5;
}

.dt-line label {
  flex: none;
  width: 60px;
  font-size: 12.5px;
  color: #8A99AC;
}

.dt-line span {
  flex: 1;
  min-width: 0;
  font-size: 13.5px;
  word-break: break-all;
}

.dt-strong {
  font-size: 15px !important;
  font-weight: 700;
  color: var(--ink);
}

.dt-code {
  margin-left: 6px;
  padding: 0 5px;
  font-size: 11.5px;
  font-style: normal;
  font-weight: 600;
  color: #51607A;
  background: #EDF1F6;
  border-radius: 3px;
}

.dt-sep {
  margin: 0 6px;
  font-style: normal;
  color: #CFD8E3;
}

.dt-team {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
  padding: 12px 0;
  border-bottom: 1px solid var(--line);
}

.dt-member {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 8px 10px;
  background: #F7F9FC;
  border-radius: 6px;
}

.dt-member.is-lead {
  background: #EAF6F4;
}

.dt-member label {
  font-size: 11.5px;
  color: #8A99AC;
}

.dt-member b {
  font-size: 15px;
  font-weight: 700;
  color: var(--ink);
}

.dt-hint {
  font-size: 12px;
  color: #A9B6C6;
}
</style>

