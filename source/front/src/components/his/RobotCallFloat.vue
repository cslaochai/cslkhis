<template>
  <!--
    全局叫车浮窗（右下角常驻）：任何有「发起配送」码的岗位都能一键叫车，不必先进调度台。
    厂商口径一致：站点端呼叫 → 后端派单算法自动选车；人工派车只是调度台的异常干预。
    浮窗只留两样：我的配送单（在途数）+ 叫机器人。点开「我的配送单」是追踪抽屉，
    车队卡片、改派、取消留在 /iot-robot-dispatch 调度台。
  -->
  <div v-if="hasPerm('iot:robotDispatch:apply')" class="fixed right-6 bottom-6 z-50 flex flex-col items-end gap-2"
       data-testid="robot-call-float">
    <!-- 我的配送单入口：叫完车之后「到哪了」就靠这里，不依赖调度台权限 -->
    <div v-if="orders.length"
         class="flex cursor-pointer items-center gap-1.5 rounded-full border bg-white/95 px-3 py-1 text-[12px] shadow-sm transition-colors"
         :class="inFlightCount ? 'border-[#1269B5]/50 text-[#1269B5]' : 'border-slate-200 text-gray-500'"
         data-testid="robot-track-entry" @click="openTrack">
      <el-icon :size="13"><Box/></el-icon>
      <span>我的配送单</span>
      <span class="font-semibold">在途 {{ inFlightCount }}</span>
    </div>

    <el-button round style="height: 48px; padding: 0 20px; font-size: 15px; box-shadow: 0 6px 18px rgba(18,105,181,.35)"
               type="primary" @click="openDialog">
      <el-icon class="mr-1"><Van/></el-icon>
      叫机器人
    </el-button>

    <RobotDispatchAdd v-model="dialogVisible" :preset-dept-name="deptName" @saved="onSaved"/>
    <RobotTrackPanel v-model="trackVisible" :orders="orders" :highlight="highlight" :error="trackError"/>
  </div>
</template>

<script setup>
/**
 * 机器人叫车浮窗（全局，挂 DashboardLayout）。
 *
 * - 显隐按 `iot:robotDispatch:apply`：护士/护士长/科护士长/设备科/管理员都能发起；
 *   集合没拉到前 fail-open（先渲染，拉完再收敛），与 v-perm 同一口径。
 * - 预填按当前岗位：只把取货点预填成本科室站点（发起站点不让下单人选，由后端按岗位科室归因）。
 * - 车队空闲数不在这里展示：站点岗位关心的是「我这单到哪了」，车队负载属于设备科调度台视角。
 * - 「我的配送单」按 requester_id 收口，只查自己发起的单：站点岗位没有车队监控码，
 *   叫完车后排队第几、谁在送、有没有签收，全在这里看。
 * - 不做定时轮询：配送单只在挂载、打开抽屉、下单成功后查一次，避免无人在看时也一直打接口。
 */
import {computed, onMounted, ref} from 'vue'
import {Box, Van} from '@element-plus/icons-vue'
import {hasPerm} from '@/lib/perm'
import {robotDispatchMyTracking} from '@/api/robotDispatch'
import RobotDispatchAdd from '@/components/his/RobotDispatchAdd.vue'
import RobotTrackPanel from '@/components/his/RobotTrackPanel.vue'

const dialogVisible = ref(false)

const orders = ref([])
const trackError = ref('')
const trackVisible = ref(false)
const highlight = ref('')
const inFlightCount = computed(() => orders.value.filter((o) => o.status <= 3).length)

// 岗位默认起点：护士站/医生站叫车时，取货点一般就是本科室站点（发起站点由后端按岗位科室归因）。
// 点击时现读 localStorage —— Header 拉到 /auth/info 才写入，computed 在挂载时算会拿到空值。
const deptName = ref('')
const openDialog = () => {
  deptName.value = localStorage.getItem('deptName') || ''
  dialogVisible.value = true
}

/** 打开即查最新：抽屉开着的时候用户自己会重开，不需要后台定时刷 */
const openTrack = async () => {
  highlight.value = ''
  await loadTracking()
  trackVisible.value = true
}

/** 在途单排前面（按落单时间正序，先叫的先处理），已结束的按落单时间倒序跟在后面 */
const sortTrack = (a, b) => {
  const aLive = a.status <= 3 ? 1 : 0
  const bLive = b.status <= 3 ? 1 : 0
  if (aLive !== bLive) return bLive - aLive
  const at = String(a.createTime || '')
  const bt = String(b.createTime || '')
  return aLive ? at.localeCompare(bt) : bt.localeCompare(at)
}

// 状态变化不弹通知：送达/异常都在抽屉的卡片里看，站点岗位边叫车边被弹框打断更烦

const loadTracking = async () => {
  if (!hasPerm('iot:robotDispatch:apply')) return
  try {
    const res = await robotDispatchMyTracking()
    const list = (res?.data || []).slice().sort(sortTrack)
    orders.value = list
    trackError.value = ''
  } catch (e) {
    console.error('加载我的配送单失败', e)
    trackError.value = e?.response?.data?.message || e?.message || '配送单加载失败'
  }
}

/** 叫车成功：直接打开追踪抽屉，让用户当场看到「派给谁 / 排队第几」，不是只弹一句已提交 */
const onSaved = async (created) => {
  highlight.value = created?.orderNo || ''
  await loadTracking()
  trackVisible.value = true
}

onMounted(loadTracking)
</script>