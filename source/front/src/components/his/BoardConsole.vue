<template>
  <!-- 顶栏「监控大屏」入口：原侧栏「监控大屏」目录整体移到这里，登录即可看（墙屏观察台，不做角色限制） -->
  <button class="board-entry-btn" data-testid="board-console-entry" title="监控大屏" @click="open">
    <Monitor class="h-5 w-5"/>
    <span class="sr-only">监控大屏</span>
  </button>

  <!-- 大弹框，不是整页覆盖：点遮罩/右上关闭/Esc 都能退，浏览器后退照常走路由 -->
  <el-dialog
      v-model="visible"
      class="board-console-dialog"
      width="96%"
      top="2vh"
      :show-close="false"
      append-to-body
      destroy-on-close
      @closed="onClosed"
  >
    <template #header>
      <div class="board-console-head">
        <div class="board-console-heading">
          <Monitor class="h-4 w-4"/>
          <span>监控大屏</span>
          <span class="board-console-sub">{{ activeBoard.name }}</span>
        </div>
      </div>
    </template>

    <div class="board-console">
      <!-- 左侧：大屏清单（对应原「监控大屏」目录下的页面） -->
      <aside class="board-console-nav">
        <button
            v-for="b in BOARDS"
            :key="b.key"
            :class="['board-console-item', {active: b.key === activeKey}]"
            @click="selectBoard(b.key)"
        >
          <component :is="b.icon" class="h-4 w-4 shrink-0"/>
          <span class="truncate">{{ b.name }}</span>
        </button>
      </aside>

      <!-- 右侧：当前大屏。直接渲染页面组件，不套 iframe——iframe 自带独立历史栈，
           焦点在里面时浏览器后退会先退 iframe，表现成「退不出去」，屏内跳转也回不到主窗口 -->
      <section class="board-console-main">
        <div class="board-console-body">
          <component :is="activeBoard.comp" :key="activeKey"/>
        </div>
      </section>
    </div>

    <!-- 关闭放右下角：顶部角落的按钮在看屏时容易被当成屏内控件忽略 -->
    <template #footer>
      <div class="board-console-foot">
        <button class="board-console-tool" title="关闭（Esc）" @click="close">
          <Close class="h-3.5 w-3.5"/>
          <span>关闭</span>
        </button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 顶栏「监控大屏」观察台
 *
 * 背景：原侧栏「监控大屏」目录（sys_menu 3770000000000000101）下挂着 9 块屏，按角色授权后很多人
 * 看不到入口；而大屏本质是「全院谁都能抬头看一眼」的观察台。整目录从侧栏撤掉，入口改为顶栏一个
 * 屏幕图标，点开是一个大弹框：左边屏清单、右边整页。
 *
 * 形态选择（踩过的坑）：
 *  1) 不要自建 fixed inset-0 浮层。Header 是常驻组件，浮层状态不会随路由卸载，用户一按浏览器
 *     后退，路由变了浮层还盖着，看起来就是「返回不了、卡死」。
 *  2) 不要用 iframe。iframe 有独立 session history，焦点在里面时浏览器的后退键先作用在 iframe 上，
 *     用户以为页面坏了；屏内的 router.push 也回不到主窗口。
 *  所以用 el-dialog（遮罩/关闭键/Esc 都能退）+ 动态组件直接渲染页面本体。
 *
 * 页面在弹框里渲染，轮询与下钻都按原样跑；路由一变就关弹框（见下面的 watch），
 * 屏内点链接跳走时弹框不会继续盖着目标页。
 *
 * 入口不做 hasPerm：登录即可打开。数据边界仍由后端按岗位科室收口（只读接口 isAuthenticated）。
 * 大屏页路由挂着 meta.standalone —— 侧栏菜单隐藏后这些路径不在菜单树里，路由守卫会拦。
 */
import {computed, defineAsyncComponent, ref, watch} from 'vue'
import {useRoute} from 'vue-router'
import {
  Bell,
  Close,
  Cpu,
  FirstAidKit,
  Location,
  Monitor,
  Odometer,
  Refrigerator,
  Scissor,
  Tickets
} from '@element-plus/icons-vue'

const BOARDS = [
  {
    key: 'ward',
    name: '病区患者监护',
    icon: Monitor,
    comp: defineAsyncComponent(() => import('@/views/iot/WardMonitorView.vue'))
  },
  {
    key: 'opd',
    name: '门诊候诊屏',
    icon: Tickets,
    comp: defineAsyncComponent(() => import('@/views/board/OpdBoardView.vue'))
  },
  {
    key: 'emergency',
    name: '急诊大屏',
    icon: FirstAidKit,
    comp: defineAsyncComponent(() => import('@/views/board/EmergencyBoardView.vue'))
  },
  {
    key: 'or',
    name: '手术室公告屏',
    icon: Scissor,
    comp: defineAsyncComponent(() => import('@/views/board/OrBoardView.vue'))
  },
  {
    key: 'coldchain',
    name: '药房冷链监控',
    icon: Refrigerator,
    comp: defineAsyncComponent(() => import('@/views/iot/ColdChainView.vue'))
  },
  {
    key: 'devices',
    name: '物联网设备监控',
    icon: Cpu,
    comp: defineAsyncComponent(() => import('@/views/iot/DeviceMonitorView.vue'))
  },
  {
    key: 'gas',
    name: '医用气体监测',
    icon: Odometer,
    comp: defineAsyncComponent(() => import('@/views/iot/GasMonitorView.vue'))
  },
  {
    key: 'assets',
    name: '资产定位与维保',
    icon: Location,
    comp: defineAsyncComponent(() => import('@/views/iot/AssetTrackingView.vue'))
  },
  {
    key: 'events',
    name: '设备告警中心',
    icon: Bell,
    comp: defineAsyncComponent(() => import('@/views/iot/IotEventView.vue'))
  },
]

const route = useRoute()
const visible = ref(false)
const activeKey = ref(BOARDS[0].key)
const activeBoard = computed(() => BOARDS.find(b => b.key === activeKey.value) || BOARDS[0])

const open = () => {
  visible.value = true
}

/**
 * 外部入口（顶栏设备告警提示条）直接落到某块屏：
 * 只开弹框看现场，不跳路由；关掉弹框就结束，不提供「前往页面」。
 */
const openAt = (key) => {
  if (BOARDS.some(b => b.key === key)) activeKey.value = key
  visible.value = true
}

const selectBoard = (key) => {
  activeKey.value = key
}

const close = () => {
  visible.value = false
}

/** 关闭后回到第一块屏：下次打开不继承上次的筛选与滚动位置 */
const onClosed = () => {
  activeKey.value = BOARDS[0].key
}

/** 告警提示条等外部入口用：openAt 指定落到哪块屏 */
defineExpose({open, openAt})

/** 路由一变就关：屏内点链接跳转时，弹框不能继续盖着目标页（否则用户以为又卡住了） */
watch(() => route.fullPath, () => {
  if (visible.value) visible.value = false
})
</script>

<style scoped>
/* 与 Header 里铃铛/设置同尺寸：36×36、圆角 8、白 70% → hover 白 + 白 10% 底 */
.board-entry-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: 8px;
  color: rgba(255, 255, 255, .7);
  transition: background-color .2s ease, color .2s ease;
}

.board-entry-btn:hover {
  background: rgba(255, 255, 255, .10);
  color: #fff;
}

.board-console-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
}

.board-console-heading {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 15px;
  font-weight: 600;
  color: #0f172a;
}

.board-console-sub {
  padding-left: 8px;
  margin-left: 2px;
  font-size: 13px;
  font-weight: 400;
  color: #64748b;
  border-left: 1px solid #e2e8f0;
}

.board-console-tool {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 5px 10px;
  font-size: 12px;
  color: #475569;
  cursor: pointer;
  background: #f1f5f9;
  border-radius: 6px;
  transition: background-color .15s ease, color .15s ease;
}

.board-console-tool:hover {
  color: #0f172a;
  background: #e2e8f0;
}

.board-console-foot {
  display: flex;
  justify-content: flex-end;
}

/* 弹框内分栏：左清单固定 196，右侧内容自己滚（大屏页多为整页布局，允许纵向滚动） */
.board-console {
  display: flex;
  height: 100%;
  min-height: 0;
}

.board-console-nav {
  display: flex;
  flex: none;
  flex-direction: column;
  width: 176px;
  padding: 8px;
  overflow-y: auto;
  background: #f8fafc;
  border-right: 1px solid #e5e7eb;
}

.board-console-item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 9px 12px;
  margin-bottom: 2px;
  font-size: 13px;
  color: #475569;
  text-align: left;
  cursor: pointer;
  background: transparent;
  border-radius: 6px;
  transition: background-color .15s ease, color .15s ease;
}

.board-console-item:hover {
  color: #0f172a;
  background: #eef2f7;
}

.board-console-item.active {
  font-weight: 500;
  color: #1269b5;
  background: #e6eff9;
}

.board-console-item.active::before {
  position: absolute;
  top: 50%;
  left: 0;
  width: 3px;
  height: 16px;
  content: '';
  background: #1269b5;
  border-radius: 0 3px 3px 0;
  transform: translateY(-50%);
}

.board-console-main {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}

.board-console-body {
  flex: 1;
  min-height: 0;
  padding: 8px;
  overflow: auto;
  background: #f5f7fa;
}
</style>