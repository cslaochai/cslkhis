<template>
  <div class="pt-1 px-3 pb-1">
    <!-- 顶部：全院气体终端概况 -->
    <div class="bg-white rounded-lg shadow-sm px-4 py-1 mb-1 flex flex-wrap items-center gap-x-6 gap-y-3">
      <div class="text-[20px] font-semibold text-[#1269B5]">医用气体监测</div>

      <div class="flex items-center gap-6 ml-auto">
        <div class="text-center">
          <div class="text-[22px] font-bold leading-6">{{ stats.total }}</div>
          <div class="text-[12px] text-gray-500">点位台账</div>
        </div>
        <div class="text-center">
          <div class="text-[18px] font-semibold leading-6 text-gray-700">{{ stats.area }}</div>
          <div class="text-[12px] text-gray-500">区域报警</div>
        </div>
        <div class="text-center">
          <div class="text-[18px] font-semibold leading-6 text-gray-700">{{ stats.terminal }}</div>
          <div class="text-[12px] text-gray-500">终端监测</div>
        </div>
        <div class="text-center">
          <div class="text-[18px] font-semibold leading-6 text-gray-700">
            {{ roomStat.roomTotal }}
            <span v-if="roomStat.roomDisabled" class="text-[11px] text-gray-400">（停 {{ roomStat.roomDisabled }}）</span>
          </div>
          <div class="text-[12px] text-gray-500">覆盖手术间</div>
        </div>
        <div class="text-center">
          <div class="text-[22px] font-bold leading-6" :class="wallAlarmCount ? 'text-red-600' : 'text-gray-400'">
            {{ wallAlarmCount }}
          </div>
          <div class="text-[12px] text-gray-500">压力异常</div>
        </div>
      </div>

      <div class="flex items-center gap-2 text-[12px] text-gray-400">
        <span class="inline-block w-2 h-2 rounded-full bg-green-500 animate-pulse"></span>
        {{ lastRefresh || '' }}
      </div>
    </div>

    <!-- 大屏磁贴墙：一行一个区域（楼栋 + 区域名），行首报本区点位数与覆盖间数；
         行内一条二级减压箱支路一块磁贴，固定 6 列等宽，几间手术室或几个病区不会挤在一起互相盖字。 -->
    <div v-loading="loading">
      <div class="flex flex-col gap-2.5">
        <section v-for="sec in sections" :key="sec.key"
                 class="rounded-md border border-gray-200 bg-slate-50/70 pb-0.5 2xl:pb-1">
          <div class="flex items-baseline gap-1.5 px-1.5 py-0 border-b border-gray-200">
            <span class="shrink-0 rounded-[2px] px-1 text-[10px] leading-4 text-white" :class="sec.buildingClass">{{ sec.building }}</span>
            <span class="text-[13px] font-semibold text-gray-800">{{ sec.name }}</span>
            <span class="text-[11px] text-gray-500">{{ sec.boxes.length }} 点</span>
            <span v-if="sec.roomTotal" class="text-[11px] text-gray-500">
              · 覆盖 {{ sec.roomTotal }} 间<template v-if="sec.roomDisabled">（停 {{ sec.roomDisabled }}）</template>
            </span>
            <span v-if="sec.terminals" class="text-[11px] text-[#1269B5]">· 终端抽样 {{ sec.terminals }}</span>
          </div>
          <!-- 固定 6 列等宽：点位少的区域右边留白，不再把单张卡拉成一条横幅 -->
          <div class="grid grid-cols-1 md:grid-cols-3 2xl:grid-cols-6 gap-1.5 2xl:gap-2 px-1.5 pt-0.5 2xl:pt-1">
            <div v-for="box in sec.boxes" :key="box.deviceNo"
                 class="rounded-lg border overflow-hidden"
                 :class="[box.borderClass, box.cardClass]"
                 :title="`${box.deviceNo} · ${levelText(box)} · 更新 ${box.lastSeen || '—'}`">
              <div class="flex items-center gap-1 px-2 py-0 2xl:py-1 border-b" :class="box.headerClass">
                <span class="text-[13px] font-semibold truncate" :class="box.offline ? 'text-gray-400' : 'text-gray-800'">{{ box.deviceName || box.deviceNo }}</span>
                <span v-if="box.telemetry" class="ml-auto shrink-0 text-[11px] text-[#1269B5] cursor-pointer"
                      @click="openTrend(box)">趋势</span>
                <el-tag size="small" class="shrink-0" :class="box.telemetry ? '' : 'ml-auto'"
                        :type="box.badgeType" :effect="box.alarm ? 'dark' : 'plain'">
                  {{ box.statusText }}
                </el-tag>
              </div>

              <!-- 卡内不再单列「设备编号 · 更新时刻」（悬停 title 里已有），一行一个区域要靠这省出的高度 -->
              <div class="px-2 py-1.5">
                <div class="grid grid-cols-3 gap-1">
                  <div v-for="gas in box.gases" :key="gas.key" :title="`${gas.label} 正常 ${gas.rangeText}`">
                    <div class="text-[10px] leading-3 text-gray-500 truncate">{{ gas.label }}</div>
                    <div class="leading-4">
                      <span class="text-[16px] 2xl:text-[17px] font-bold" :class="gasValueClass(box, gas)">
                        {{ gas.value == null ? '—' : gas.value }}
                      </span>
                      <span class="text-[9px] text-gray-400 ml-0.5">kPa</span>
                    </div>
                  </div>
                </div>

                <!-- 覆盖范围 + 流量并一行：区域报警点覆盖多间，停用间照样列（管路仍带压，气体不能停监测） -->
                <div class="text-[11px] flex items-center gap-1">
                  <span class="text-gray-400 truncate">{{ coverageText(box) }}</span>
                  <span class="ml-auto shrink-0 text-gray-500">流量 <b :class="box.offline ? 'text-gray-400' : 'text-gray-700'">{{ box.flow == null ? '' : box.flow }}</b></span>
                  <span v-if="!box.telemetry" class="text-gray-400 shrink-0">未上报</span>
                  <span v-else-if="box.flow > 0" class="shrink-0" :class="box.offline ? 'text-gray-400' : 'text-[#0E9488]'">用气</span>
                  <span v-else class="text-gray-400 shrink-0">未用</span>
                </div>

                <div v-if="box.alarmText" class="text-[11px] text-red-600 leading-4">{{ box.alarmText }}</div>
              </div>
            </div>
          </div>
        </section>
      </div>

      <!-- 护理单元 85 点：一行点位矩阵（8px 方块），异常红、离线灰、正常绿；详细读数走悬停 -->
      <section v-if="wardBoxes.length" class="mt-0.5">
        <div class="flex items-center gap-2 px-0.5">
          <span class="text-[13px] font-semibold text-gray-700 shrink-0">护理单元</span>
          <span class="text-[11px] text-gray-400 shrink-0">{{ wardBoxes.length }} 点</span>
          <span class="text-[11px] text-gray-400 shrink-0">· 正常 {{ wardStat.normal }}</span>
          <span v-if="wardStat.alarm" class="text-[11px] font-semibold text-red-600 shrink-0">· 压力异常 {{ wardStat.alarm }}</span>
          <span v-if="wardStat.offline" class="text-[11px] text-amber-600 shrink-0">· 离线 {{ wardStat.offline }}</span>
          <div class="gas-ward-matrix flex flex-wrap gap-[2px]">
            <div v-for="b in wardBoxes" :key="b.deviceNo" class="gas-ward-cell w-2 h-2 rounded-[2px]"
                 :class="wardCellClass(b)" :title="wardTip(b)"></div>
          </div>
        </div>
      </section>

      <div v-if="!loading && !boxes.length" class="text-center text-gray-400 py-8">
        暂无医用气体终端{{ loadError ? '（' + loadError + '）' : '' }}
      </div>
    </div>

    <DeviceHistoryDialog v-model="trendVisible" :device="trendDevice"/>
  </div>
</template>

<script setup>
/**
 * 医用气体压力监测（设备科/手术室/病区共用）。
 *
 * 口径对齐 GB 50751《医用气体工程技术规范》与捷锐/Amico 区域报警器工程做法：
 *   1) 监测主体是「区域报警器」——装在护士站/麻醉值班室，一个区域（一条二级减压箱支路）一个点，
 *      O2/VAC/AIR 三路同屏；终端级（吊塔/治疗带内置传感器）是选配，只在重点间/隔离间抽样；
 *      所以点位数量按支路算（几十），不按床位/终端算（上千）；
 *   2) 判定阈值按层级取（见 THRESHOLDS）：气源 ±15%（真空汇 <48kPa）、区域 ±20%（真空 <37kPa）、
 *      终端末端 400~500（真空 40~87）；越界才算异常，不做"看起来差不多"的模糊判断；
 *   3) 减压阀故障先掉压力、后报故障，两个事件都要留处置记录，不能只看当前值；
 *   4) 台账有、传感器没接的点位也要显示（"未接入"），这是设备科的整改进度，不是缺陷。
 *
 * 数据源：biz_iot_device（点位台账：point_level/area_type/point_no/supply_source）+ 时序库最新值
 * （o2Kpa/vacuumKpa/airKpa/flowLpm）+ biz_iot_event。
 */
import {computed, onMounted, onUnmounted, ref} from 'vue';
import {ElMessage} from 'element-plus';
import {iotBoardDeviceSelectList as iotDeviceSelectList, iotBoardLatestList as iotLatestList} from '@/api/iotBoard';
import {getOperationRoomAll} from '@/api/inpatientOperation';
import DeviceHistoryDialog from './DeviceHistoryDialog.vue';

/** 三路气体（kPa）。负压是负值：越接近 0 说明真空度越低（欠压） */
const GAS_SPEC = [
  {key: 'o2Kpa', label: '中心供氧 O2', unit: 'kPa'},
  {key: 'vacuumKpa', label: '负压吸引 VAC', unit: 'kPa'},
  {key: 'airKpa', label: '压缩空气 AIR', unit: 'kPa'},
];

/**
 * 判定阈值按点位层级取，不是全屏一套（GB 50751-2012 §7.1.2 / §7.1.4 / 表 9.1.5）：
 *   气源站（气源设备）：供气源超上限、欠压 15% 报警；真空汇低于 48kPa 欠压报警；
 *   区域报警（区域管路）：工作压力超出额定 ±20%，真空低于 37kPa 欠压报警；
 *   终端监测（末端）：设计末端压力 400~500kPa，真空末端 40~87kPa。
 * 负压只判欠压（min 为 null）：真空度不够才是故障，负得更狠不算。
 */
const THRESHOLDS = {
  source: {o2Kpa: {min: 340, max: 460}, vacuumKpa: {min: null, max: -48}, airKpa: {min: 340, max: 460}},
  area: {o2Kpa: {min: 320, max: 480}, vacuumKpa: {min: null, max: -37}, airKpa: {min: 320, max: 480}},
  terminal: {o2Kpa: {min: 400, max: 500}, vacuumKpa: {min: -87, max: -40}, airKpa: {min: 400, max: 500}},
};
const levelOf = (dev) => (dev.areaType === 12 ? 'source' : dev.pointLevel === 2 ? 'terminal' : 'area');
/** 点位层级文案：气源站是「气源报警」（§7.1.2 对每个气源设备一路），与区域报警（§7.1.4 护士站）是两类 */
const levelText = (box) => (box.areaType === 12 ? '气源报警' : box.pointLevel === 2 ? '终端监测' : '区域报警');
const STALE_MS = 120_000;

const loading = ref(false);
const loadError = ref('');
const lastRefresh = ref('');
const devices = ref([]);
const latest = ref([]);
/** 手术间主数据（含启用/停用）：区域报警点只写覆盖范围，间数与启停以这里为准 */
const rooms = ref([]);
const trendVisible = ref(false);
const trendDevice = ref(null);

const latestByNo = computed(() => {
  const map = new Map();
  for (const d of latest.value) map.set(d.deviceNo, d);
  return map;
});

const roomByCode = computed(() => new Map(rooms.value.map(r => [r.roomCode, r])));
const roomById = computed(() => new Map(rooms.value.map(r => [String(r.id), r])));

/**
 * 区域报警点的覆盖范围写在 point_no 里（一条二级减压箱支路覆盖多间）：`OR01-OR04`、`OR20`。
 * 展开成具体间号后回主数据取名称与启停状态——停用间也要列出来（管路仍带压，气体不能停监测），
 * 只是标灰；真正"不排台"是手术间主数据 status=0 的职责，与气体监测两回事。
 */
const expandPointNo = (pointNo) => {
  const out = [];
  for (const token of String(pointNo || '').split(/[,，;；\s]+/).filter(Boolean)) {
    const m = token.match(/^([A-Za-z]+)(\d+)-([A-Za-z]*)(\d+)$/);
    if (m && (!m[3] || m[3].toUpperCase() === m[1].toUpperCase())) {
      const width = m[2].length;
      for (let i = Number(m[2]); i <= Number(m[4]); i += 1) {
        out.push(m[1].toUpperCase() + String(i).padStart(width, '0'));
      }
      continue;
    }
    out.push(token);
  }
  return out;
};
/** 点位覆盖的手术间：区域报警按 point_no 范围展开，终端监测按 room_id 单间 */
const coveredRoomsOf = (dev) => {
  const byId = dev.roomId ? roomById.value.get(String(dev.roomId)) : null;
  if (byId) return [byId];
  return expandPointNo(dev.pointNo).map(code => roomByCode.value.get(code)).filter(Boolean);
};

/** 一组点位覆盖的手术间（按间号去重）：roomTotal/roomEnabled/roomDisabled 给组头用 */
const roomCoverage = (boxes) => {
  const seen = new Map();
  for (const b of boxes) for (const r of b.coveredRooms || []) seen.set(r.roomCode, r);
  const all = [...seen.values()];
  return {
    roomTotal: all.length,
    roomEnabled: all.filter(r => r.status === 1).length,
    roomDisabled: all.filter(r => r.status !== 1).length,
  };
};

const boxes = computed(() => devices.value.map(dev => {
  const telemetry = latestByNo.value.get(dev.deviceNo) || null;
  const online = !!telemetry && !isStale(telemetry);
  const limits = THRESHOLDS[levelOf(dev)];
  const gases = GAS_SPEC.map(spec => {
    const {min, max} = limits[spec.key];
    const value = num(metricValue(telemetry, spec.key));
    const abnormal = value != null && ((min != null && value < min) || value > max);
    return {
      ...spec,
      value,
      abnormal,
      min,
      max,
      rangeText: min == null ? `欠压 <${-max}${spec.unit}` : `${min}~${max}${spec.unit}`,
    };
  });
  const abnormalGas = gases.filter(g => g.abnormal);
  const flow = num(metricValue(telemetry, 'flowLpm'));
  // 离线（超过 2 分钟没上报，含从未上报）整块压灰：灰卡、灰字、灰读数。
  // 离线不再用红色喊人——2 分钟前的读数不是"当前压力异常"，该设备的最后一次异常早已进「设备告警中心」，
  // 红块只留给有实时读数的越界，屏上「压力异常 N」与能看到的红块因此永远对得上。
  const offline = !online;
  const alarm = !offline && abnormalGas.length > 0;
  const tone = alarm ? 'alarm' : offline ? 'offline' : 'online';
  return {
    ...dev,
    telemetry,
    gases,
    flow,
    online,
    offline,
    tone,
    alarm,
    coveredRooms: coveredRoomsOf(dev),
    // 台账有、从未上报 = 传感器未接入（设备科整改口径），与"离线"分开：离线是接过又断了
    statusText: alarm ? '压力异常' : !telemetry ? '未接入' : !online ? '离线' : '正常',
    badgeType: alarm ? 'danger' : !online ? 'info' : 'success',
    cardClass: tone === 'offline' ? 'bg-gray-50' : 'bg-white',
    headerClass: tone === 'alarm' ? 'bg-red-50 border-red-100'
        : tone === 'offline' ? 'bg-gray-100 border-gray-200' : 'bg-[#F2F7FC] border-gray-100',
    borderClass: tone === 'alarm' ? 'border-red-200'
        : tone === 'offline' ? (telemetry ? 'border-gray-200' : 'border-dashed border-gray-200') : 'border-gray-100',
    alarmText: alarm ? abnormalGas.map(g => `${g.label} ${g.value}${g.unit} ${g.min == null ? '欠压，应优于 -' + (-g.max) : '超出 ' + g.min + '~' + g.max}`).join('；') : '',
    lastSeen: telemetry?.ts ? String(telemetry.ts).slice(11, 19) : '',
  };
}).sort((a, b) => (b.alarm - a.alarm) || ((a.online ? 1 : 0) - (b.online ? 1 : 0))
    || String(a.deviceNo).localeCompare(String(b.deviceNo))));

/**
 * 磁贴墙：一条支路一块磁贴，按「异常→区域→区域报警优先」排序，区域写在磁贴里而不是各占一行分组块
 * （分组块在大屏上会为 1 张卡留空整行）。
 * 屏上只铺重点区域（手术部/ICU/抢救/PACU/内镜/产房/新生儿/气源站）+ 终端抽样；
 * 普通病区 85 个护理单元点位走下方「点位矩阵」，不铺整卡。
 */
const wallBoxes = computed(() => boxes.value
    .filter(b => (b.areaType == null ? 11 : b.areaType) !== 11)
    .sort((a, b) => (b.alarm - a.alarm)
        || ((a.areaType == null ? 11 : a.areaType) - (b.areaType == null ? 11 : b.areaType))
        || ((a.pointLevel || 1) - (b.pointLevel || 1))
        || String(a.deviceNo).localeCompare(String(b.deviceNo))));

/** 屏上异常数：与磁贴同一口径，避免"报了异常却看不到红块"（病区点位不铺整卡，见下） */
const wallAlarmCount = computed(() => wallBoxes.value.filter(b => b.alarm).length);

/**
 * 护理单元（area_type=11，85 个病区点位）：不铺整卡——85 张卡一屏装不下，正常工况下也没人逐床看。
 * 按「点位矩阵」进一个通栏块：正常一个绿方块，异常红、离线灰，异常一眼冒头，正常不占篇幅。
 */
const wardBoxes = computed(() => boxes.value
    .filter(b => (b.areaType == null ? 11 : b.areaType) === 11)
    .sort((a, b) => (b.alarm - a.alarm) || ((a.online ? 1 : 0) - (b.online ? 1 : 0))
        || String(a.deviceNo).localeCompare(String(b.deviceNo))));
const wardStat = computed(() => ({
  normal: wardBoxes.value.filter(b => !b.alarm && b.online).length,
  alarm: wardBoxes.value.filter(b => b.alarm).length,
  offline: wardBoxes.value.filter(b => !b.alarm && !b.online).length,
}));
/** 方块提示：点位名 + 状态 + 三路读数（矩阵太密，详细信息靠悬停，屏上不挤文字） */
const wardTip = (b) => `${b.deviceName || b.deviceNo} ${b.statusText}`
    + (b.telemetry ? ` O2 ${b.gases[0].value ?? '—'} VAC ${b.gases[1].value ?? '—'} AIR ${b.gases[2].value ?? '—'} kPa` : '');
const wardCellClass = (b) => (b.alarm ? 'bg-red-500' : b.online ? 'bg-emerald-500/80' : 'bg-gray-300');
/** 读数配色跟磁贴同一口径：越界红、在线蓝、离线灰（离线留下的旧读数不能按"当前压力"读） */
const gasValueClass = (box, gas) => (box.tone === 'alarm' && gas.abnormal ? 'text-red-600'
    : box.tone === 'online' || box.tone === 'alarm' ? 'text-[#1269B5]' : 'text-gray-400');

/** 区域名（与 GasAreaTypeEnum 同码值；气源站是 12） */
const AREA_NAME = {1: '手术部', 2: '重症医学科', 3: '抢救室', 4: '麻醉恢复室', 5: '内镜中心', 6: '产房', 7: '新生儿科', 12: '气源站'};
/** 一行一个区域：PACU(4) 是手术部 6F 里的恢复室、支路名就叫「手术部 6F PACU 支路」，并进手术部那行不单列 */
const AREA_ORDER = [1, 2, 3, 5, 6, 7, 12];
const AREA_FOLD = {4: 1};
/**
 * 楼栋标签：真实医院按「楼栋 → 楼层 → 区域」定位报警器（住院楼6F ICU、急诊楼1F 抢救室…），
 * 屏上把楼栋挂在区域名前，几块并一行时才知道"这是哪栋楼的哪一片"。PACU 与手术部同层同楼，归外科手术楼。
 */
const AREA_BUILDING = {
  1: {name: '外科手术楼', cls: 'bg-[#1269B5]'},
  4: {name: '外科手术楼', cls: 'bg-[#1269B5]'},
  2: {name: '住院楼', cls: 'bg-[#0E9488]'},
  6: {name: '住院楼', cls: 'bg-[#0E9488]'},
  7: {name: '住院楼', cls: 'bg-[#0E9488]'},
  3: {name: '急诊楼', cls: 'bg-[#DC2626]'},
  5: {name: '医技楼', cls: 'bg-[#7C3AED]'},
  12: {name: '气源站', cls: 'bg-gray-600'},
};

/**
 * 分块排布：一行一个区域，行首报本区点位数与手术间覆盖，行内先区域报警后终端抽样。
 * 行内固定 6 列等宽（见模板），不再按点数算跨度——跨度会让 1~2 个点的区域被拉成一条横幅。
 */
const sections = computed(() => AREA_ORDER.map(area => {
  const list = wallBoxes.value.filter(b => (AREA_FOLD[b.areaType] ?? (b.areaType == null ? 11 : b.areaType)) === area);
  if (!list.length) return null;
  // 区域报警在前（覆盖房间的支路优先，PACU 这类不覆盖房间的支路排末尾），终端抽样最后
  const cards = [...list].sort((a, b) => ((a.pointLevel || 1) - (b.pointLevel || 1))
      || ((b.coveredRooms || []).length ? 1 : 0) - ((a.coveredRooms || []).length ? 1 : 0)
      || String(a.deviceNo).localeCompare(String(b.deviceNo)));
  const cov = roomCoverage(cards.filter(b => b.pointLevel !== 2));
  return {
    key: area,
    name: AREA_NAME[area] || '其他',
    building: (AREA_BUILDING[area] || {name: '其他'}).name,
    buildingClass: (AREA_BUILDING[area] || {cls: 'bg-gray-500'}).cls,
    boxes: cards,
    terminals: cards.filter(b => b.pointLevel === 2).length,
    roomTotal: cov.roomTotal,
    roomDisabled: cov.roomDisabled,
  };
}).filter(Boolean));

/** 区域报警点合计覆盖的手术间（按间号去重，启用/停用分开报） */
const roomStat = computed(() => roomCoverage(boxes.value.filter(b => b.pointLevel !== 2)));

/** 覆盖范围一句话：多间压成起止区间，停用间点名（停用不等于停监测） */
const coverageText = (box) => {
  const rs = box.coveredRooms || [];
  if (!rs.length) return `支路 ${box.supplySource || '未登记'}`;
  const codes = rs.map(r => r.roomCode);
  const span = codes.length > 3 ? `${codes[0]}-${codes[codes.length - 1]}` : codes.join(' ');
  const off = rs.filter(r => r.status !== 1).map(r => r.roomCode);
  return `覆盖 ${span}（${rs.length} 间${off.length ? '·停用 ' + off.join(' ') : ''}）`;
};

const stats = computed(() => ({
  total: boxes.value.length,
  area: boxes.value.filter(b => b.pointLevel === 1).length,
  terminal: boxes.value.filter(b => b.pointLevel === 2).length,
  online: boxes.value.filter(b => b.online).length,
  alarm: boxes.value.filter(b => b.alarm).length,
  inUse: boxes.value.filter(b => b.online && b.flow > 0).length,
  idle: boxes.value.filter(b => !b.telemetry).length,
}));

const metricValue = (device, key) => {
  const m = (device?.metrics || []).find(x => x.key === key);
  return m ? m.value : null;
};
const num = (v) => {
  const n = Number(v);
  return v == null || v === '' || !Number.isFinite(n) ? null : n;
};
const isStale = (d) => {
  if (!d?.ts) return true;
  const t = new Date(String(d.ts).replace(' ', 'T')).getTime();
  return !Number.isFinite(t) || Date.now() - t > STALE_MS;
};

const loadBoxes = async () => {
  const [devRes, latestRes, roomRes] = await Promise.all([
    iotDeviceSelectList({deviceType: 'gas'}),
    iotLatestList({deviceType: 'gas'}),
    // 覆盖范围的主数据源：手术间启停以这里为准，点位表只存范围写法
    getOperationRoomAll().catch(() => ({data: []})),
  ]);
  devices.value = devRes.data || [];
  latest.value = latestRes.data || [];
  rooms.value = roomRes.data || [];
};

/**
 * silent = true（10 秒轮询）：不加遮罩、失败不弹窗（弹窗会盖住大屏），保留上一帧数据；
 * silent = false（首屏/手动刷新）：照旧显示遮罩与错误。
 */
const loadAll = async ({silent = false} = {}) => {
  if (!silent) {
    loading.value = true;
    loadError.value = '';
  }
  try {
    await loadBoxes();
    lastRefresh.value = new Date().toLocaleTimeString('zh-CN', {hour12: false});
  } catch (e) {
    console.error('加载医用气体监测失败', e);
    loadError.value = e?.response?.data?.message || e?.message || '接口调用失败';
    if (!silent) ElMessage.error(loadError.value);
  } finally {
    if (!silent) loading.value = false;
  }
};

const openTrend = (box) => {
  trendDevice.value = {...box.telemetry, deviceNo: box.deviceNo, deviceType: 'gas', deviceTypeLabel: '医用气体终端'};
  trendVisible.value = true;
};

let timer = null;
onMounted(() => {
  loadAll();
  timer = setInterval(() => {
    // 轮询静默：不挂加载遮罩，避免每 10 秒整屏闪一次
    if (!document.hidden) loadAll({silent: true});
  }, 10000);
});
onUnmounted(() => {
  if (timer) clearInterval(timer);
});
</script>













