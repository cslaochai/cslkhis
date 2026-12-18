<template>
  <div class="p-3 space-y-2.5">
    <!-- 设备科大屏：只看"设备现在在哪、信标有没有电、该不该保养"，处置全在告警中心 -->
    <div class="bg-white rounded-lg shadow-sm px-4 py-2 flex flex-wrap items-center gap-4">
      <div class="flex items-center gap-2">
        <h2 class="text-[17px] font-semibold text-gray-800">资产定位与维保</h2>
        <span class="text-[13px] text-gray-400">{{ lastRefresh || '' }}</span>
      </div>

      <div class="flex items-center gap-2">
        <el-input v-model="keyword" placeholder="设备名称 / 编码 / 标签号" clearable style="width: 200px"/>
        <el-select v-model="areaFilter" placeholder="全部区域" style="width: 190px" clearable>
          <el-option label="全部区域" value="ALL"/>
          <el-option v-for="a in areaOptions" :key="a" :label="a" :value="a"/>
        </el-select>
        <el-checkbox v-model="abnormalOnly">只看异常</el-checkbox>
      </div>

      <div class="ml-auto flex items-center gap-4 text-center">
        <div v-for="s in statItems" :key="s.label">
          <div class="text-[18px] font-bold leading-5" :class="s.value ? s.cls : 'text-gray-800'">{{ s.value }}</div>
          <div class="text-[11px] text-gray-500">{{ s.label }}</div>
        </div>
      </div>
    </div>

    <div v-loading="loading" class="space-y-2">
      <div v-for="zone in groups" :key="zone.area" class="bg-white rounded-lg shadow-sm px-2.5 py-1.5">
        <div class="flex items-center gap-2 mb-1.5">
          <span class="text-[12px] font-semibold text-gray-800">{{ zone.area }}</span>
          <span class="text-[12px] text-gray-400">{{ zone.items.length }} 台</span>
          <span v-if="zone.outCount" class="text-[12px] text-red-600">{{ zone.outCount }} 离位</span>
          <span v-if="zone.offlineCount" class="text-[12px] text-gray-500">{{ zone.offlineCount }} 离线</span>
          <span v-if="zone.weakCount" class="text-[12px] text-orange-600">{{ zone.weakCount }} 信号弱</span>
          <span v-if="zone.maintainCount" class="text-[12px] text-orange-600">{{ zone.maintainCount }} 待保养</span>
        </div>

        <div class="grid gap-2 [grid-template-columns:repeat(auto-fill,minmax(200px,1fr))]">
          <div v-for="box in zone.items" :key="box.deviceNo"
               class="rounded border overflow-hidden h-[100px] flex flex-col" :class="[box.borderClass, box.cardClass]">
            <div class="px-2 py-1 flex items-center gap-1" :class="box.headerClass">
              <span class="text-[13px] font-semibold truncate" :class="box.offline ? 'text-gray-400' : 'text-gray-800'" :title="box.equipmentName">{{ box.equipmentName }}</span>
              <el-tag class="ml-auto shrink-0" size="small" :type="box.badgeType" effect="dark">{{ box.statusText }}</el-tag>
            </div>

            <div class="px-2 py-1 flex-1 flex flex-col justify-center gap-1">
              <div class="flex items-center gap-1 text-[11px] text-gray-400 leading-[15px]">
                <span class="font-mono truncate" :title="box.equipmentCode">{{ box.equipmentCode || '未建档' }}</span>
                <span class="ml-auto shrink-0">{{ box.lastSeen }}</span>
              </div>

              <div class="flex items-center gap-1 text-[12px] leading-[16px] whitespace-nowrap">
                <span :class="!box.offline && box.battery != null && box.battery < 20 ? 'text-red-600 font-semibold' : box.offline ? 'text-gray-400' : 'text-gray-700'">
                  {{ box.battery == null ? '—' : box.battery + '%' }}
                </span>
                <span class="text-gray-300">|</span>
                <span :class="box.offline ? 'text-gray-400' : box.weak ? 'text-orange-600' : 'text-gray-700'">{{ box.signalText || '—' }}</span>
                <span class="text-gray-300">|</span>
                <span class="truncate" :class="box.offline ? 'text-gray-400' : box.maintain.cls" :title="box.maintain.text">维保{{ box.maintain.text }}</span>
              </div>

              <!-- 正常卡不再重复写授权区（上面分区名就是），只有异常才占这一行，把屏宽留给设备数 -->
              <div v-if="box.abnormal" class="text-[11px] leading-[15px] truncate" :class="box.offlineTextClass"
                   :title="box.abnormalText">{{ box.abnormalText }}</div>
            </div>
          </div>
        </div>
      </div>

      <el-empty v-if="!loading && !groups.length" description="没有匹配的定位设备"/>
    </div>
  </div>
</template>

<script setup>
/**
 * 资产定位与维保（设备科大屏：信标位置、离位/离线/信号弱、信标电量、维保到期）。
 *
 * 定位：biz_iot_device 只存「标签 + 绑定设备台账ID + 授权区域」，实时位置取时序库 area。
 * 维保：台账（sys_equipment）补编码/型号/最近维保/计量，5 分钟拉一次即可。
 * 只读：本页不处理告警。离位/离线/信号弱作为 2 级事件进告警表，处置在「告警中心」（/iot-events）。
 * 取数失败不上屏（大屏挂遮罩或红条看不出维修价值）：只写控制台，保留上一帧。
 */
import {computed, onMounted, onUnmounted, ref} from 'vue';
import {equipmentListPage} from '@/api/equipment';
import {iotBoardDeviceSelectList as iotDeviceSelectList, iotBoardEventListPage as iotEventListPage, iotBoardLatestList as iotLatestList} from '@/api/iotBoard';

const STALE_MS = 120_000;
const MIN_ALARM_LEVEL = 2;
const LOW_BATTERY = 20;
const SIGNAL_WEAK = -85;
const MAINTAIN_WARN_DAYS = 30;

const loading = ref(false);
const lastRefresh = ref('');
const devices = ref([]);
const latest = ref([]);
const equipment = ref([]);

const keyword = ref('');
const areaFilter = ref('ALL');
const abnormalOnly = ref(false);
const pendingTotal = ref(0);

const equipmentById = computed(() => {
  const map = new Map();
  for (const e of equipment.value) map.set(String(e.id), e);
  return map;
});

let equipmentLoadedAt = 0;

const latestByNo = computed(() => {
  const map = new Map();
  for (const d of latest.value) map.set(d.deviceNo, d);
  return map;
});

const boxes = computed(() => devices.value.map(dev => {
  const eq = equipmentById.value.get(String(dev.equipmentId)) || null;
  const t = latestByNo.value.get(dev.deviceNo) || null;
  const area = metricValue(t, 'area') || '';
  const battery = num(metricValue(t, 'battery'));
  const rssi = num(metricValue(t, 'rssi'));
  const online = !!t && !isStale(t);
  const homeArea = dev.location || '';
  const out = online && !!area && !!homeArea && area !== homeArea;
  const areaKnown = !!area;
  const weak = online && rssi != null && rssi < SIGNAL_WEAK;
  // 离线（标签超 2 分钟没上报，含从未上报）整卡压灰：灰底灰字，状态标签走 info。
  // 离线不再当红色异常喊——没数据说明"看不到它"，不是"它离位了"；离位/信号弱仍按橙红分级。
  const offline = !online;
  const abnormal = !online || !areaKnown || out || weak;
  const abnormalText = !online ? '离线' : !areaKnown ? '无位置上报' : out ? `离位 · ${area}` : weak ? '信号弱' : '';
  return {
    ...dev,
    telemetry: t,
    equipmentName: eq?.equipmentName || (dev.deviceName || dev.deviceNo).replace('定位标签', ''),
    equipmentCode: eq?.equipmentCode || '',
    homeArea,
    area: area || '位置未知',
    battery,
    rssi,
    online,
    offline,
    out,
    weak,
    areaKnown,
    abnormal,
    abnormalText,
    // 离线：灰；离位：红；无位置/信号弱：橙
    offlineTextClass: offline ? 'text-gray-400' : out ? 'text-red-600' : 'text-orange-600',
    statusText: !t ? '未上报' : !online ? '离线' : !areaKnown ? '无位置' : out ? '离位' : weak ? '信号弱' : '在区',
    badgeType: !online ? 'info' : !areaKnown ? 'warning' : out ? 'danger' : weak || (battery != null && battery < LOW_BATTERY) ? 'warning' : 'success',
    cardClass: offline ? 'bg-gray-50' : 'bg-white',
    headerClass: offline ? 'bg-gray-100' : abnormal ? 'bg-red-50' : 'bg-[#F2F7FC]',
    borderClass: offline ? 'border-gray-200' : abnormal ? 'border-red-300' : 'border-gray-100',
    signalText: rssi == null ? '' : (rssi > -60 ? '强' : rssi > -75 ? '中' : '弱'),
    maintain: maintainState(eq),
    lastSeen: t?.ts ? String(t.ts).replace('T', ' ').slice(11, 16) : '',
  };
}));

const matches = (box) => {
  const k = keyword.value.trim().toLowerCase();
  if (k && ![box.equipmentName, box.equipmentCode, box.deviceNo, box.deviceName].filter(Boolean)
      .some(v => String(v).toLowerCase().includes(k))) return false;
  if (areaFilter.value !== 'ALL' && box.area !== areaFilter.value) return false;
  if (abnormalOnly.value && !box.abnormal) return false;
  return true;
};

const areaOptions = computed(() => [...new Set(boxes.value.map(b => b.area).filter(a => a && a !== '位置未知'))]
    .sort((a, b) => a.localeCompare(b)));

/** 区域固定按楼栋楼层走（大屏位置感来自物理相邻，不按异常数跳动） */
const AREA_ORDER = [
  '住院楼2F-走廊', '住院楼3F-消化内科病区', '住院楼4F-呼吸内科病区', '住院楼5F-心内科', '住院楼6F-ICU',
  '急诊楼1F-抢救室', '门诊楼2F-内镜中心', '门诊楼3F-超声室', '手术室3F-3间', '设备科库房',
];
const areaRank = (a) => {
  const i = AREA_ORDER.indexOf(a);
  if (i >= 0) return i;
  return a === '位置未知' ? 999 : 500;
};

const groups = computed(() => {
  const map = new Map();
  for (const box of boxes.value.filter(matches)) {
    const key = box.area;
    if (!map.has(key)) map.set(key, []);
    map.get(key).push(box);
  }
  return [...map.entries()].map(([area, items]) => ({
    area,
    items: items.sort((a, b) => (Number(b.abnormal) - Number(a.abnormal)) || (Number(b.out) - Number(a.out))
        || a.equipmentName.localeCompare(b.equipmentName)),
    outCount: items.filter(b => b.out).length,
    offlineCount: items.filter(b => !b.online).length,
    weakCount: items.filter(b => b.weak).length,
    maintainCount: items.filter(b => b.maintain.due).length,
    abnormalCount: items.filter(b => b.abnormal).length,
  })).sort((a, b) => (areaRank(a.area) - areaRank(b.area)) || a.area.localeCompare(b.area));
});

const stats = computed(() => {
  const list = boxes.value;
  return {
    total: list.length,
    online: list.filter(b => b.online).length,
    offline: list.filter(b => !b.online).length,
    out: list.filter(b => b.out).length,
    weakSignal: list.filter(b => b.weak).length,
    lowBattery: list.filter(b => b.online && b.battery != null && b.battery < LOW_BATTERY).length,
    maintainDue: list.filter(b => b.maintain.due).length,
    pending: pendingTotal.value,
  };
});

const statItems = computed(() => {
  const s = stats.value;
  return [
    {label: '标签', value: s.total, cls: 'text-[#1269B5]'},
    {label: '在线', value: s.online, cls: 'text-gray-800'},
    {label: '离线', value: s.offline, cls: 'text-gray-500'},
    {label: '离位', value: s.out, cls: 'text-red-600'},
    {label: '信号弱', value: s.weakSignal, cls: 'text-orange-600'},
    {label: '低电', value: s.lowBattery, cls: 'text-orange-600'},
    {label: '待保养', value: s.maintainDue, cls: 'text-red-600'},
    {label: '未闭环告警', value: s.pending, cls: 'text-red-600'},
  ];
});

/** 到期日优先用台账算出的 nextMaintainDate；没有下次日期时按最近一次+周期兜底 */
function maintainState(eq) {
  if (!eq) return {text: '缺失', cls: 'text-red-600', due: true};
  if (!eq.lastMaintainDate && !eq.nextMaintainDate) return {text: '未建档', cls: 'text-orange-600', due: true};
  const next = eq.nextMaintainDate || addDays(eq.lastMaintainDate, eq.maintainCycleDays || 365);
  if (!next) return {text: '未建档', cls: 'text-orange-600', due: true};
  const days = Math.ceil((parseDate(next) - todayStart()) / 86400000);
  if (days < 0) return {text: `逾期${-days}天`, cls: 'text-red-600 font-semibold', due: true};
  if (days <= MAINTAIN_WARN_DAYS) return {text: `${days}天`, cls: 'text-orange-600', due: true};
  return {text: '正常', cls: 'text-green-600', due: false};
}

const addDays = (date, days) => {
  if (!date) return '';
  const d = parseDate(date);
  d.setDate(d.getDate() + Number(days || 0));
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
};
const parseDate = (v) => new Date(String(v).slice(0, 10) + 'T00:00:00');
const todayStart = () => {
  const d = new Date();
  d.setHours(0, 0, 0, 0);
  return d.getTime();
};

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

const loadEquipment = async () => {
  try {
    const res = await equipmentListPage({pageNum: 1, pageSize: 200});
    equipment.value = res.data?.records || [];
    equipmentLoadedAt = Date.now();
  } catch (e) {
    // 台账接口不可用不阻断定位主视图：卡片退化为标签自带设备名
    console.error('加载设备台账失败', e);
    equipment.value = [];
  }
};

const loadDevices = async () => {
  const [devRes, latestRes] = await Promise.all([
    iotDeviceSelectList({deviceType: 'asset'}),
    iotLatestList({deviceType: 'asset'}),
  ]);
  devices.value = devRes.data || [];
  latest.value = latestRes.data || [];
};

/** 只取未闭环条数做磁贴，告警明细在「告警中心」 */
const loadPendingCount = async () => {
  try {
    const res = await iotEventListPage({deviceType: 'asset', minLevel: MIN_ALARM_LEVEL, handledFlag: 0, pageNum: 1, pageSize: 1});
    pendingTotal.value = Number(res.data?.total || 0);
  } catch (e) {
    console.error('加载未闭环告警数失败', e);
  }
};

const loadAll = async () => {
  try {
    if (Date.now() - equipmentLoadedAt > 5 * 60 * 1000) await loadEquipment();
    await loadDevices();
    await loadPendingCount();
    lastRefresh.value = new Date().toLocaleTimeString('zh-CN', {hour12: false});
  } catch (e) {
    console.error('加载资产定位失败', e);
  }
};

let timer = null;
onMounted(async () => {
  loading.value = true;
  await loadEquipment();
  await loadAll();
  loading.value = false;
  timer = setInterval(loadAll, 10_000);
});
onUnmounted(() => timer && clearInterval(timer));
</script>





