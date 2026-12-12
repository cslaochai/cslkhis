<template>
  <!--
    物流机器人入口（顶栏常驻，图标态）：站点岗位不必先进调度台，叫车就在这里发起。
    厂商口径一致：站点端呼叫 → 后端派单算法自动选车；人工派车只是调度台的异常干预。
    只在顶栏放两个图标（叫车 / 我的配送单 + 在途数），不带文字：
    顶栏还要留面包屑和全局患者搜索，塞文字胶囊会把搜索区挤到 0 宽、输入框反过来盖住按钮。
    —— 原来挂在右下角的浮窗会压住分页条，改成顶栏内联（顶栏本来就不盖内容区）。
  -->
  <!-- 间距走父级同一档（gap-3）：顶栏那排图标是 12px，这里两个按钮不能贴成 0 间距，否则一松一紧 -->
  <div v-if="hasPerm('iot:robotDispatch:apply')" class="flex items-center gap-3" data-testid="robot-call-entry">
    <button class="robot-icon-btn" data-testid="robot-call-btn"
            title="叫机器人（发起配送单）" @click="openDialog">
      <Van class="h-5 w-5"/>
      <span class="sr-only">叫机器人</span>
    </button>

    <!-- 我的配送单：叫完车之后「到哪了」就靠这里，不依赖调度台权限。
         图标用 Tickets（横向单据）而不是 Box/TakeawayBox：后两个都是竖向方盒，
         图形本身占满 24×24，跟左边扁平的卡车并排会显得"大一码"（实测同为 20px 也压不住） -->
    <button class="robot-icon-btn" data-testid="robot-track-entry"
            :title="inFlightCount ? `我的配送单（在途 ${inFlightCount} 单）` : '我的配送单'"
            @click="openTrack">
      <span class="relative flex">
        <!-- 18px 而不是 20px：同 viewBox 下票据图标的图形比铃铛/卡车高半头，
             按视觉重量微调，跟旁边 20px 的扁平图标才齐平 -->
        <Tickets class="h-[18px] w-[18px]"/>
        <span v-if="inFlightCount" class="robot-badge">{{ inFlightCount }}</span>
      </span>
      <span class="sr-only">我的配送单</span>
    </button>

    <RobotDispatchAdd v-model="dialogVisible" :preset-dept-name="deptName" @saved="onSaved"/>
    <RobotTrackPanel v-model="trackVisible" :orders="orders" :highlight="highlight" :error="trackError"/>
  </div>
</template>

<script setup>
/**
 * 物流机器人顶栏入口（挂 Header 右侧操作区）。
 *
 * - 显隐按 `iot:robotDispatch:apply`：护士/护士长/科护士长/设备科/管理员都能发起；
 *   集合没拉到前 fail-open（先渲染，拉完再收敛），与 v-perm 同一口径。
 * - 预填按当前岗位：只把取货点预填成本科室站点（发起站点不让下单人选，由后端按岗位科室归因）。
 * - 「我的配送单」按 requester_id 收口，只查自己发起的单：站点岗位没有车队监控码，
 *   叫完车后排队第几、谁在送、有没有签收，全在这里看。
 * - 车队空闲数不在这里展示：站点岗位关心的是「我这单到哪了」，车队负载属于设备科调度台视角。
 * - 不做定时轮询：配送单只在挂载、打开抽屉、下单成功后查一次，避免无人在看时也一直打接口。
 * - 图标态而不是文字胶囊：顶栏总量（logo + 面包屑 + 患者搜索 + 铃铛/喇叭/告警/打卡/时钟/设置）
 *   在 1600 宽下已经贴满，加 200px 文字按钮会把中间 flex-1 压到 0、输入框溢出反盖住按钮
 *   （实测点击被 el-select input 拦截）。图标按钮 36px×2，与铃铛/设置同一尺寸语言，靠 title 说明。
 * - 图标直接写 <Van/>，不套 <el-icon>：深色底上 el-icon 的 color 会盖掉 Tailwind 的透明度色。
 */
import {computed, onMounted, ref} from 'vue'
import {Tickets, Van} from '@element-plus/icons-vue'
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