<template>
  <!--
    我的配送单追踪（发起人视角）：站点端叫完机器人之后，看这张单走到哪了。
    与调度台分开——护士/医生只有「发起」码，没有车队监控码，这里是他们唯一的进度入口。
  -->
  <el-drawer v-model="visible" size="470px" :with-header="false" class="robot-track-drawer">
    <!-- 抽屉即「机器人管理」的主面板：先看自己的配送单，要发新单就在右上角点新增；
         只有查看码的岗位从右上角「调度台」进车队与全量任务单 -->
    <div class="flex items-center justify-between pb-3">
      <div class="text-[16px] font-semibold text-gray-800">我的配送单</div>
      <div class="flex items-center gap-2">
        <el-button v-if="canViewFleet" size="small" @click="openFleet">调度台</el-button>
        <el-button v-if="canApply" :icon="Plus" size="small" type="primary" @click="emit('create')">新增</el-button>
      </div>
    </div>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false" class="mb-3"/>

    <div v-if="!orders.length" class="py-16 text-center text-[13px] text-gray-400">
      {{ canApply ? '没有你发起的配送单' : '没有你发起的配送单，可去调度台看全院车队' }}
    </div>

    <div class="space-y-3 pb-6">
      <div v-for="o in orders" :key="o.orderNo" class="track-card"
           :class="{ 'track-card--active': o.orderNo === highlight }">
        <div class="flex items-start justify-between gap-2">
          <div class="min-w-0">
            <div class="font-mono text-[13px] text-gray-800">{{ o.orderNo }}</div>
            <div class="mt-1 truncate text-[12px] text-gray-500">{{ o.goodsName }}</div>
          </div>
          <div class="flex flex-none flex-col items-end gap-1">
            <el-tag :type="statusType(o.status)" size="small">{{ o.statusLabel }}</el-tag>
            <el-tag v-if="o.priority === 3" type="danger" size="small" effect="plain">急送</el-tag>
          </div>
        </div>

        <div class="mt-2 text-[13px] text-gray-700">
          {{ o.fromStation }}<span class="mx-1 text-gray-400">→</span>{{ toStationText(o) }}
        </div>

        <div v-if="o.status <= 4" class="mt-3">
          <div class="flex gap-1">
            <div v-for="(s, i) in STEPS" :key="s" class="h-1.5 flex-1 rounded-full"
                 :class="i < stepActive(o.status) ? 'bg-[#1269B5]' : 'bg-slate-200'"></div>
          </div>
          <div class="mt-1 flex justify-between text-[11px]">
            <span v-for="(s, i) in STEPS" :key="s"
                  :class="i < stepActive(o.status) ? 'font-medium text-[#1269B5]' : 'text-gray-400'">{{ s }}</span>
          </div>
        </div>
        <el-alert v-else class="mt-3" :title="o.waitNote || o.statusLabel" show-icon :closable="false"
                  :type="o.status === 6 ? 'error' : 'info'"/>

        <div class="mt-3 space-y-1 rounded bg-slate-50 px-3 py-2 text-[12px] text-gray-600">
          <div v-if="o.robotNo">
            <span class="text-gray-500">执行车</span>
            <span class="ml-1 text-gray-800">{{ o.robotName || o.robotNo }}</span>
            <el-tag v-if="o.robotStateLabel" size="small" effect="plain" class="ml-1">{{ o.robotStateLabel }}</el-tag>
            <span v-if="o.robotBattery != null" class="ml-2 text-gray-400">电量 {{ Math.round(o.robotBattery) }}%</span>
          </div>
          <div v-if="o.robotLocation">
            <span class="text-gray-500">当前位置</span> · {{ o.robotLocation }}
          </div>
          <div v-if="o.waitNote && o.status <= 2">
            <span class="text-gray-500">进度</span> · {{ o.waitNote }}
          </div>
          <div>
            <span class="text-gray-500">{{ elapsedLabel(o.status) }}</span> · {{ durationText(o.elapsedSec) }}
            <span v-if="o.referenceSec" class="text-gray-400">（同路线平均 {{ durationText(o.referenceSec) }}）</span>
          </div>
          <div v-if="o.status === 4 && o.signer">
            <span class="text-gray-500">签收人</span> · {{ o.signer }}
          </div>
        </div>

        <el-timeline v-if="o.trace && o.trace.length" class="mt-3 pl-1">
          <el-timeline-item v-for="(t, i) in o.trace" :key="i" :timestamp="shortTime(t.ts)" placement="top"
                            :type="nodeType(t.code)" hollow>
            <div class="text-[13px] leading-tight text-gray-800">{{ t.label }}</div>
            <div v-if="t.note" class="mt-0.5 text-[12px] leading-snug text-gray-500">{{ t.note }}</div>
          </el-timeline-item>
        </el-timeline>
      </div>
    </div>
  </el-drawer>
</template>

<script setup>
import {computed, nextTick, watch} from 'vue'
import {useRouter} from 'vue-router'
import {Plus} from '@element-plus/icons-vue'

/** 发起人视角的配送单追踪抽屉：只负责渲染，取数与送达提醒由 RobotCallEntry（顶栏入口）统一做 */
const props = defineProps({
  modelValue: {type: Boolean, default: false},
  orders: {type: Array, default: () => []},
  highlight: {type: String, default: ''},
  error: {type: String, default: ''},
  /** 发起码：没有就不显示「新增」 */
  canApply: {type: Boolean, default: true},
  /** 调度台查看码：有就在抽屉里给「调度台」入口 */
  canViewFleet: {type: Boolean, default: false},
})
const emit = defineEmits(['update:modelValue', 'create'])
const visible = computed({get: () => props.modelValue, set: (v) => emit('update:modelValue', v)})

const router = useRouter()
/** 抽屉里进调度台：先收起抽屉，再走路由（否则抽屉会跟着新页面盖着） */
const openFleet = async () => {
  visible.value = false
  await router.push('/iot-robot-dispatch')
}

// 刚提交的那张要滚到眼前：列表按在途优先排序，新单不一定在第一位，光高亮边框用户看不见
watch([() => props.modelValue, () => props.highlight], async () => {
  if (!props.modelValue || !props.highlight) return
  await nextTick()
  setTimeout(() => {
    document.querySelector('.track-card--active')?.scrollIntoView({block: 'nearest', behavior: 'smooth'})
  }, 300)
})

const statusType = (s) => (s === 1 ? 'warning' : s === 2 ? 'info' : s === 3 ? 'primary'
    : s === 4 ? 'success' : s === 6 ? 'danger' : 'info')
const nodeType = (code) => (code === 'SIGNED' ? 'success' : code === 'ABNORMAL' ? 'danger'
    : code === 'CANCELLED' ? 'info' : 'primary')
/** 四段进度：1 待调度停在「已提交」后，2/3 依次前进，4 全绿 */
const STEPS = ['已提交', '已派车', '配送中', '已送达']
const stepActive = (s) => (s === 1 ? 1 : s === 2 ? 2 : s === 3 ? 3 : 4)
/** 待调度看的是「等了多久」，签收看的是「全程多久」，在途看「已用时」 */
const elapsedLabel = (s) => (s === 1 ? '已等待' : s === 4 ? '全程' : '已用时')
const floorText = (n) => (n == null ? '—' : n < 0 ? `B${Math.abs(n)}` : `${n}F`)
/** 收货站点名本身常带楼层（「10F 外科病区护士站」），已含楼层时不再重复拼 */
const toStationText = (o) => {
  const pos = o.toFloor == null ? '' : floorText(o.toFloor)
  if (!pos || (o.toStation || '').includes(pos)) return o.toStation || ''
  return `${pos} ${o.toStation}`
}
const shortTime = (t) => (t ? String(t).replace('T', ' ').slice(5, 16) : '')
const durationText = (sec) => {
  if (sec == null) return '—'
  const m = Math.floor(sec / 60)
  return m > 0 ? `${m} 分 ${sec % 60} 秒` : `${sec} 秒`
}
</script>

<style scoped>
.track-card {
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  padding: 12px 14px;
  background: #fff;
}

.track-card--active {
  border-color: #1269b5;
  box-shadow: 0 0 0 1px rgba(18, 105, 181, 0.18);
}

.track-card :deep(.el-timeline) {
  padding-left: 2px;
}

.track-card :deep(.el-timeline-item) {
  padding-bottom: 10px;
}
</style>