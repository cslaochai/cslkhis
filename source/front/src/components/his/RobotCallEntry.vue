<template>
  <!--
    物流机器人入口（顶栏常驻，单图标）：一个按钮就是「机器人管理」。
    点开先看我的配送单（抽屉），要发新单就在抽屉右上角点「新增」——站点岗位不用先进调度台。
    厂商口径一致：站点端呼叫 → 后端派单算法自动选车；人工派车只是调度台的异常干预。
    图标态：顶栏还要留面包屑、全局患者搜索和大屏入口，塞文字胶囊会把搜索区挤到 0 宽。
  -->
  <div v-if="canApply || canViewFleet" class="flex items-center" data-testid="robot-call-entry">
    <button class="robot-icon-btn" data-testid="robot-manage-btn"
            :title="entryTitle"
            @click="openPanel">
      <span class="relative flex">
        <Van class="h-5 w-5"/>
        <span v-if="inFlightCount" class="robot-badge">{{ inFlightCount }}</span>
      </span>
      <span class="sr-only">机器人管理</span>
    </button>

    <RobotTrackPanel v-model="trackVisible" :can-apply="canApply" :can-view-fleet="canViewFleet" :error="trackError"
                     :highlight="highlight" :orders="orders" @create="openCreate"/>
    <RobotDispatchAdd v-model="dialogVisible" :preset-dept-name="deptName" @saved="onSaved"/>
  </div>
</template>

<script setup>
/**
 * 物流机器人顶栏入口（挂 Header 右侧操作区）。
 *
 * - 显隐按「车辆/任务单查看码 `iot:robotDispatch:list`」或「发起码 `iot:robotDispatch:apply`」任一：
 *   护士/护士长/科护士长/设备科/管理员都能看到入口。集合没拉到/拉失败前一律不显示（fail-closed，与 v-perm 同一口径）。
 * - 一个按钮点开就是「机器人管理」抽屉（从右侧滑出）：有发起码的看我的配送单并可直接新增；
 *   只有查看码的（系统管理员，见 557 号授权收口）在抽屉里点「调度台」进 /iot-robot-dispatch 看车队与全量任务单。
 *   不再按权限分叉成「直接跳调度页」——那样抽屉就没了，用户点图标找不到自己的单。
 * - 一个按钮：「机器人管理/机器人调度」（原先是「叫车」+「我的配送单」两个图标，顶栏太满，
 *   且用户心智里「叫车」本来就是机器人管理里的一件事）。
 * - 预填按当前岗位：只把取货点预填成本科室站点（发起站点不让下单人选，由后端按岗位科室归因）。
 * - 「我的配送单」按 requester_id 收口，只查自己发起的单：站点岗位没有车队监控码，
 *   叫完车后排队第几、谁在送、有没有签收，全在这里看。
 * - 不做定时轮询：配送单只在挂载、打开抽屉、下单成功后查一次，避免无人在看时也一直打接口。
 * - 图标直接写 <Van/>，不套 <el-icon>：深色底上 el-icon 的 color 会盖掉 Tailwind 的透明度色。
 */
import {computed, onMounted, ref} from 'vue'
import {Van} from '@element-plus/icons-vue'
import {hasPerm} from '@/lib/perm'
import {robotDispatchMyTracking} from '@/api/robotDispatch'
import RobotDispatchAdd from '@/components/his/RobotDispatchAdd.vue'
import RobotTrackPanel from '@/components/his/RobotTrackPanel.vue'

/** 发起码：有它才给「我的配送单」抽屉里的新增 */
const canApply = computed(() => hasPerm('iot:robotDispatch:apply'))
/** 调度台查看码：抽屉里给「调度台」入口 */
const canViewFleet = computed(() => hasPerm('iot:robotDispatch:list'))

const entryTitle = computed(() => {
  if (!canApply.value) return '机器人调度'
  return inFlightCount.value ? `机器人管理（在途 ${inFlightCount.value} 单）` : '机器人管理'
})

/** 发起配送单弹窗（我的配送单抽屉里「新增」触发） */
const dialogVisible = ref(false)

const orders = ref([])
const trackError = ref('')
const trackVisible = ref(false)
const highlight = ref('')
const inFlightCount = computed(() => orders.value.filter((o) => o.status <= 3).length)

// 岗位默认起点：护士站/医生站叫车时，取货点一般就是本科室站点（发起站点由后端按岗位科室归因）。
// 点击时现读 localStorage —— Header 拉到 /auth/info 才写入，computed 在挂载时算会拿到空值。
const deptName = ref('')

/** 点按钮 = 打开机器人管理抽屉：我的配送单 + 新增；调度台在抽屉里单独给入口 */
const openPanel = async () => {
  highlight.value = ''
  await loadTracking()
  trackVisible.value = true
}

/** 抽屉里的「新增」：清空高亮，按当前岗位预填取货点后打开发起弹窗 */
const openCreate = () => {
  deptName.value = localStorage.getItem('deptName') || ''
  dialogVisible.value = true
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

/** 新单提交成功：刷新列表、高亮新单，抽屉保持打开（弹窗已由 RobotDispatchAdd 自己关掉） */
const onSaved = async (created) => {
  highlight.value = created?.orderNo || ''
  await loadTracking()
  trackVisible.value = true
}

onMounted(loadTracking)
</script>

<style scoped>
/* 与 Header 里铃铛/设置同尺寸：36×36、圆角 8、白 70% → hover 白 + 白 10% 底 */
.robot-icon-btn {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: 8px;
  color: rgba(255, 255, 255, .7);
  transition: background-color .2s ease, color .2s ease;
}

.robot-icon-btn:hover {
  background: rgba(255, 255, 255, .10);
  color: #fff;
}

/* 在途数角标：红底白字，跟消息铃铛的未读红点同一视觉 */
.robot-badge {
  position: absolute;
  top: -6px;
  right: -8px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  border-radius: 9999px;
  background: #F56C6C;
  color: #fff;
  font-size: 10px;
  font-weight: 700;
  line-height: 1;
}
</style>