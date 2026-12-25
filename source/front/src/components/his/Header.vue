<template>
  <header
      class="his-header sticky top-0 z-30 flex h-16 items-center justify-between px-6"
  >
    <!-- 左段 min-w-0：面包屑是"空间紧张时最先收缩"的那块，允许整段被压窄，别让 header 反过来撑宽 body -->
    <div class="flex min-w-0 items-center gap-4">
      <router-link
          :style="sidebarCollapsed
            ? {width: '64px', marginLeft: '-24px', justifyContent: 'center'}
            : {width: '232px'}"
          class="flex min-w-0 items-center gap-3 overflow-hidden border-r border-white/30 no-underline transition-all duration-300"
          title="返回首页"
          to="/"
      >
        <!-- Logo -->
        <div class="h-8 w-8 shrink-0 overflow-hidden rounded-full bg-white">
          <img alt="长沙市麓康医院" class="h-full w-full object-contain" src="@/assets/sidebar_logo.png"/>
        </div>
        <!-- 医院名可截断：顶栏塞了机器人入口之后空间变紧，优先保住图标与折叠按钮，名字让位（1920 下完整显示） -->
        <div v-if="!sidebarCollapsed" class="flex w-40 min-w-0 flex-col">
          <span class="truncate text-[18px] font-semibold text-white tracking-wide">长沙市麓康医院</span>
        </div>
      </router-link>
      <button
          :title="sidebarCollapsed ? '展开菜单' : '收起菜单'"
          class="shrink-0 rounded-lg p-1.5 text-white/70 transition-colors hover:bg-white/10 hover:text-white"
          @click="toggleSidebar"
      >
        <Expand v-if="sidebarCollapsed" class="h-5 w-5"/>
        <Fold v-else class="h-5 w-5"/>
      </button>
      <!-- 面包屑导航（空间紧张时最先收缩：当前患者条和搜索是开单前的确认入口，优先保住） -->
      <nav class="breadcrumb-nav flex min-w-0 items-center gap-1.5 overflow-hidden text-sm">
        <template v-for="(item, index) in breadcrumbs" :key="index">
          <el-icon v-if="index === 0" class="h-4 w-4 shrink-0 text-white/70">
            <HomeFilled/>
          </el-icon>
          <!-- 目录 / 菜单条目带自己的图标（sys_menu.icon），与侧边栏同一份图标名 -->
          <el-icon v-if="index > 0 && item.icon" class="h-3.5 w-3.5 shrink-0 text-white/70">
            <component :is="resolveMenuIcon(item.icon)"/>
          </el-icon>
          <router-link
              v-if="index < breadcrumbs.length - 1 && item.clickable"
              :to="item.path"
              class="shrink-0 whitespace-nowrap text-white/70 hover:text-white transition-colors"
          >
            {{ item.label }}
          </router-link>
          <span v-else-if="index < breadcrumbs.length - 1"
                class="shrink-0 whitespace-nowrap text-white/70">{{ item.label }}</span>
          <span v-else class="truncate whitespace-nowrap font-medium text-white">{{ item.label }}</span>
          <el-icon v-if="index < breadcrumbs.length - 1" class="h-3 w-3 shrink-0 text-white/50">
            <ArrowRight/>
          </el-icon>
        </template>
      </nav>
    </div>

    <!-- 中间：当前患者（常驻）+ 全局患者搜索
         min-w-[180px] + overflow-hidden：顶栏是 justify-between 三段，这一段 flex-1 是唯一能被压缩的，
         以前不加下限会被压到 0 宽，里面的 el-select 输入框溢出反过来盖住右侧按钮（点不动）。
         现在它止步于 180px 且裁掉溢出，宁可搜索框变窄，也不许压到右边的操作按钮。 -->
    <div class="flex min-w-[180px] flex-1 items-center justify-center gap-3 overflow-hidden">
      <!--
        当前患者常驻条：真实 HIS 的顶部永远挂着「现在给谁看病」，因为开医嘱、开药、开检查
        之前必须确认对象，这是防开错人的最后一道提示；此前选中患者的信息只在弹框里出现一次，
        跳去别的页面（患者管理、危急值…）就再也看不到自己选的是谁。
        点主体 = 看档案，点 × = 清除当前患者。
      -->
      <div
          v-if="currentPatient"
          :title="'当前患者：' + currentPatient.patientName + (currentPatient.patientNo ? '（' + currentPatient.patientNo + '）' : '')"
          class="cp-chip"
          @click="openCurrentPatientDetail"
      >
        <span class="cp-label">当前患者</span>
        <span class="cp-name">{{ currentPatient.patientName }}</span>
        <span class="cp-meta">{{ currentPatientMeta }}</span>
        <span
            v-if="currentPatientAllergy"
            :title="'过敏史：' + currentPatient.allergyHistory"
            class="cp-allergy"
        >过敏</span>
        <button class="cp-close" title="清除当前患者" @click.stop="clearCurrentPatient">
          <Close class="h-3 w-3"/>
        </button>
      </div>

      <div class="w-full max-w-[400px]">
        <PatientSelect
            ref="patientSelectRef"
            :model-value="currentPatientStore.patientId"
            :page-size="10"
            search-icon
            width="100%"
            @clear="clearCurrentPatient"
            @select="handlePatientSelect"
        />
      </div>
    </div>

    <!-- 右侧：统一待办 → 提示音 → 监控大屏 → 机器人管理 → 打卡 → 姓名/岗位 → 时钟 → 设置（签退在设置里）
         gap-3：整段间距统一 12px；图标按钮统一 36×36（p-2 + 20px 图标），机器人与大屏组件内不再另加间距
         shrink-0：这一段是业务入口，宽度不许被中间的搜索区挤掉 -->
    <div class="flex shrink-0 items-center gap-3">
      <!-- 消息：点击进入统一待办（列表/处置闭环都在 /todos 页，顶栏不再开抽屉） -->
      <el-badge :hidden="unreadCount === 0" :value="unreadCount" class="cursor-pointer">
        <button class="rounded-lg p-2 text-white/70 transition-colors hover:bg-white/10 hover:text-white"
                title="统一待办" @click="handleOpenMessages">
          <Bell class="h-5 w-5"/>
        </button>
      </el-badge>

      <!-- 提示音开关：站内信与设备告警共用一套合成音（lib/alertSound），状态落 localStorage，
           刷新 / 切页后保持。默认发声，嫌吵点一下就静音，不用再进别的页面找开关 -->
      <button
          :class="alertMuted ? 'text-white/40 hover:text-white/80' : 'text-white/70 hover:text-white'"
          :title="alertMuted ? '提示音已静音，点击开启' : '提示音已开启，点击静音'"
          class="rounded-lg p-2 transition-colors hover:bg-white/10"
          data-testid="alert-sound-toggle"
          @click="toggleAlertMuted"
      >
        <Mute v-if="alertMuted" class="h-5 w-5"/>
        <Headset v-else class="h-5 w-5"/>
      </button>

      <!-- 急诊值班表：谁在值班是"现在就要看"的信息，做成顶栏图标弹框（可查询/打印），
           不再占侧栏一个菜单项。显隐按权限码 schedule:erDuty:view。 -->
      <button
          v-if="canViewErDuty"
          class="rounded-lg p-2 text-white/70 transition-colors hover:bg-white/10 hover:text-white"
          data-testid="er-duty-entry"
          title="急诊值班表"
          @click="erDutyVisible = true"
      >
        <FirstAidKit class="h-5 w-5"/>
      </button>

      <!-- 监控大屏：原侧栏「监控大屏」整目录移到顶栏，登录即可看 -->
      <BoardConsole ref="boardConsoleRef"/>

      <!-- 物流机器人：顶栏只留一个「机器人管理」，点开就是我的配送单，单内可发起新的配送 -->
      <RobotCallEntry/>

      <!-- 自助打卡胶囊按钮：未签到=绿色，已签到未签退=橙色，已签退=灰色 -->
      <div v-if="attendance.visible"
           class="attendance-pill"
           :class="`state-${attendance.state}`"
           :title="attendance.tooltip"
           @click="handleAttendanceClick">
        <Clock class="h-3.5 w-3.5"/>
        <span>{{ attendance.label }}</span>
        <span v-if="attendance.meta" class="attendance-meta">{{ attendance.meta }}</span>
      </div>

      <div class="h-6 w-px bg-white/30"/>

      <!-- 用户姓名 -->
      <div class="flex items-center gap-1.5 text-sm font-medium text-white">
        <User class="h-4 w-4 text-white/70"/>
        <span>{{ displayName }}</span>
      </div>

      <!-- 当前岗位：科室在前、角色在后（心血管内科 · 医生），科室缺失时只留角色 -->
      <div class="text-sm text-white/90">
        {{ currentPostLabel }}
      </div>

      <div class="h-6 w-px bg-white/30"/>

      <!-- 实时时钟 -->
      <div class="flex items-center gap-1.5 text-sm text-white">
        <Calendar class="h-4 w-4"/>
        <span class="font-mono font-medium">{{ currentTime }}</span>
        <span>{{ currentWeekday }}</span>
      </div>

      <div class="h-6 w-px bg-white/30"/>

      <!-- 设置 -->
      <el-dropdown trigger="click" @command="handleCommand">
        <button class="rounded-lg p-2 text-white transition-colors hover:bg-white/20">
          <Setting class="h-5 w-5"/>
        </button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item :icon="UserFilled" command="profile">用户信息</el-dropdown-item>
            <el-dropdown-item :icon="Switch" command="switchPost">切换岗位</el-dropdown-item>
            <!-- 修改密码：本环境账号口令统一固定（HIS 侧 /auth/changePassword 也已临时关闭），入口先隐藏；
                 恢复时放开这一行并把后端 LoginController.changePassword 的 return 换回 authService.updatePassword -->
            <!-- <el-dropdown-item :icon="Lock" command="password">修改密码</el-dropdown-item> -->
            <el-dropdown-item :icon="SwitchButton" command="logout" divided>退出登录</el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </header>

  <!--
    设备告警提示条：屏幕正中间逐条堆叠，每条 5 秒自动消失，右上角 × 可立刻移除。
    同一类告警（设备类型 + 事件码）在存活期内就地合并计数——一台网关掉线会带出几十台设备离线，
    逐条弹会把屏幕排满。整条可点：弹出「监控大屏」同一个大弹框、直接落到对应那块屏看现场，
    关掉就结束（鼠标移上去是手型）。
  -->
  <div v-if="iotAlarmToasts.length" class="iot-alarm-stack">
    <div
        v-for="a in iotAlarmToasts"
        :key="a.uid"
        :class="a.level >= 3 ? 'crit' : 'warn'"
        class="iot-alarm-toast"
        @click="openIotAlarm(a)"
    >
      <button class="iot-alarm-toast-close" title="移除这条提示" @click.stop="dismissIotAlarm(a.uid)">
        <Close class="h-3.5 w-3.5"/>
      </button>
      <div class="iot-alarm-toast-head">
        <span class="title">
          <WarningFilled class="h-3.5 w-3.5"/>
          {{ a.title }}<em v-if="a.count > 1">×{{ a.count }}</em>
        </span>
        <span class="ts">{{ a.timeText }}</span>
      </div>
      <div class="iot-alarm-toast-msg">{{ a.message }}</div>
    </div>
  </div>

  <!-- 用户信息弹窗（个人档案） -->
  <el-dialog v-model="profileDialogVisible" destroy-on-close title="用户信息" top="5vh" width="920px">
    <div v-loading="profileLoading" class="min-h-[280px]">
      <template v-if="profileData">
        <!-- 身份概要 -->
        <div class="mb-3 flex items-center gap-4 rounded-lg border border-slate-200 bg-slate-50 p-3">
          <div class="h-16 w-16 shrink-0 overflow-hidden rounded-full bg-blue-500 ring-2 ring-blue-100">
            <img v-if="profileData.avatar" :src="profileData.avatar" alt="头像" class="h-full w-full object-cover"/>
            <span v-else
                  class="flex h-full w-full items-center justify-center text-2xl font-bold text-white">
              {{ avatarText }}
            </span>
          </div>
          <div class="flex-1">
            <div class="flex flex-wrap items-center gap-2">
              <h3 class="text-lg font-semibold text-slate-900">{{ displayName }}</h3>
              <span class="rounded bg-blue-100 px-2 py-0.5 text-xs font-medium text-blue-600">{{
                  currentRoleLabel
                }}</span>
              <span v-if="userDeptName"
                    class="rounded bg-teal-50 px-2 py-0.5 text-xs font-medium text-teal-700">{{ userDeptName }}</span>
              <span class="rounded bg-slate-100 px-2 py-0.5 text-xs text-slate-500">
                {{ dictLabel(profileDicts.userType, profileData.userType) }}
              </span>
            </div>
            <div class="mt-1.5 flex flex-wrap items-center gap-4 text-sm text-slate-500">
              <span>账号：{{ profileData.userName || '' }}</span>
              <span>工号：{{ profileData.empNo || '' }}</span>
            </div>
          </div>
        </div>

        <!-- 分组明细：两列排布，把弹框压到一屏内（外层不出滚动条） -->
        <div class="grid grid-cols-2 gap-x-4 gap-y-3">
          <section v-for="group in profileGroups" :key="group.title">
            <h4 class="mb-1.5 flex items-center gap-1.5 text-sm font-semibold text-slate-700">
              <span class="h-3.5 w-1 rounded bg-blue-500"></span>{{ group.title }}
            </h4>
            <div class="grid grid-cols-2 gap-x-3 gap-y-1.5 rounded-lg border border-slate-200 p-2.5 text-sm">
              <div v-for="item in group.items" :key="item[0]" class="flex min-w-0 items-start gap-1">
                <span class="shrink-0 text-slate-400">{{ item[0] }}：</span>
                <span class="break-all font-medium text-slate-700">{{ item[1] || '' }}</span>
              </div>
            </div>
          </section>
        </div>

        <div class="mt-3 space-y-3">
          <!-- 角色与岗位 -->
          <section>
            <h4 class="mb-2 flex items-center gap-1.5 text-sm font-semibold text-slate-700">
              <span class="h-3.5 w-1 rounded bg-blue-500"></span>角色与岗位
            </h4>
            <div class="rounded-lg border border-slate-200 px-3 text-sm">
              <div class="flex items-start gap-2 border-b border-slate-300 py-2.5">
                <span class="shrink-0 text-slate-400">角色：</span>
                <div class="flex max-h-[104px] flex-wrap gap-1.5 overflow-y-auto pr-1">
                  <span v-for="role in userRoles" :key="role.code"
                        :class="role.code === userInfo.currentRole
                          ? 'bg-blue-500 text-white'
                          : 'bg-slate-100 text-slate-600'"
                        class="rounded px-2 py-0.5 text-xs font-medium">
                    {{ role.name }}（{{ role.code }}）
                  </span>
                  <span v-if="userRoles.length === 0" class="text-slate-400">未分配角色</span>
                </div>
              </div>
              <!-- 岗位 = 角色 × 科室 的成对授权，顶栏「切换岗位」列出的就是这些 -->
              <div class="flex items-start gap-2 py-2.5">
                <span class="shrink-0 text-slate-400">岗位：</span>
                <div class="flex max-h-[104px] flex-wrap gap-1.5 overflow-y-auto pr-1">
                  <span v-for="post in renderProfilePosts" :key="post.roleCode + '-' + post.deptId"
                        :class="isCurrentPost(post)
                          ? 'bg-teal-500 text-white'
                          : 'bg-slate-100 text-slate-600'"
                        class="rounded px-2 py-0.5 text-xs font-medium">
                    {{ postLabel(post) }}<template v-if="post.isPrimary === 1">（主）</template>
                  </span>
                  <span v-if="profilePosts.length > renderProfilePosts.length"
                        class="rounded bg-slate-100 px-2 py-0.5 text-xs text-slate-400">
                    还有 {{ profilePosts.length - renderProfilePosts.length }} 条…
                  </span>
                  <span v-if="profilePosts.length === 0" class="text-slate-400">未分配岗位</span>
                </div>
              </div>
            </div>
          </section>
        </div>
      </template>

      <div v-else-if="!profileLoading" class="py-16 text-center text-sm text-slate-400">
        {{ profileLoadFailed ? '用户信息加载失败，请稍后重试' : '暂无用户信息' }}
      </div>
    </div>
    <template #footer>
      <el-button v-if="profileLoadFailed && !profileLoading" @click="loadProfile">重新加载</el-button>
      <el-button type="primary" @click="profileDialogVisible = false">关闭</el-button>
    </template>
  </el-dialog>

  <!-- 修改密码弹窗 -->
  <el-dialog
      v-model="passwordDialogVisible"
      :close-on-click-modal="false"
      title="修改密码"
      width="400px"
  >
    <el-form :model="passwordForm" label-width="80px">
      <el-form-item label="旧密码">
        <el-input
            v-model="passwordForm.oldPassword"
            autocomplete="current-password"
            placeholder="请输入旧密码"
            show-password
            type="password"
        />
      </el-form-item>
      <el-form-item label="新密码">
        <el-input
            v-model="passwordForm.newPassword"
            autocomplete="new-password"
            placeholder="请输入新密码（至少6位）"
            show-password
            type="password"
        />
      </el-form-item>
      <el-form-item label="确认密码">
        <el-input
            v-model="passwordForm.confirmPassword"
            autocomplete="new-password"
            placeholder="请再次输入新密码"
            show-password
            type="password"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button :loading="passwordLoading" type="primary" @click="submitChangePassword">
        确定修改
      </el-button>
      <el-button @click="passwordDialogVisible = false">取消</el-button>
    </template>
  </el-dialog>
  <el-dialog v-model="showSwitchPostDialog" destroy-on-close title="切换岗位" width="460px">
    <el-input
        v-model="postKeyword"
        class="mb-3"
        clearable
        placeholder="搜索岗位（科室 / 角色）"
    />
    <div v-loading="postsLoading" class="max-h-[320px] space-y-2 overflow-y-auto pr-1">
      <div
          v-for="post in renderPosts"
          :key="post.roleCode + '-' + post.deptId"
          :class="isCurrentPost(post) ? 'border-blue-300 bg-blue-50' : 'border-slate-200 hover:bg-slate-50'"
          class="flex cursor-pointer items-center justify-between rounded-lg border p-3 transition-colors"
          @click="handleSwitchPost(post)"
      >
        <span class="text-sm font-medium text-slate-700">{{ postLabel(post) }}</span>
        <span class="flex items-center gap-1.5">
          <span v-if="post.isPrimary === 1"
                class="rounded bg-blue-100 px-1.5 py-0.5 text-[10px] text-blue-600">主岗位</span>
          <span v-if="isCurrentPost(post)" class="text-xs text-blue-500">当前 ✓</span>
        </span>
      </div>
      <div v-if="visiblePosts.length === 0 && !postsLoading" class="py-8 text-center text-sm text-slate-400">
        {{ postsLoadFailed ? '岗位清单加载失败，请刷新页面重试' : (userPosts.length === 0 ? '暂无分配岗位，请联系管理员在员工档案中配置' : '没有匹配的岗位') }}
      </div>
      <div v-if="visiblePosts.length === 1 && !postKeyword" class="pt-1 text-center text-xs text-slate-400">
        当前账号名下只有这 1 个岗位，无需切换
      </div>
      <div v-if="visiblePosts.length > POST_RENDER_LIMIT" class="pt-1 text-center text-xs text-slate-400">
        共 {{ visiblePosts.length }} 条岗位，只列出前 {{ POST_RENDER_LIMIT }} 条，输入科室名可缩小范围
      </div>
    </div>
  </el-dialog>

  <!-- 患者详情弹框：统一走通用组件（主档详情 + CDR 全景时间轴），与患者管理页共用同一实现 -->
  <PatientDetailDialog
      v-model="showPatientDetail"
      :patient="selectedPatient"
      :patient-id="selectedPatientId"
  />

  <!-- 急诊值班表弹框：顶栏图标入口，与 /er-duty 页面同一份接口与打印逻辑 -->
  <ErDutyDialog v-model="erDutyVisible"/>
</template>

<script lang="js" setup>
import {computed, onMounted, onUnmounted, reactive, ref, watch} from 'vue'
import {useRoute, useRouter} from 'vue-router'
import {ElMessage, ElMessageBox, ElNotification} from 'element-plus'
// 菜单图标按 sys_menu.icon 的组件名动态解析，必须拿整个命名空间（与 Sidebar 同一口径）
import * as ElIcons from '@element-plus/icons-vue'
import {
  ArrowRight,
  Bell,
  Calendar,
  Clock,
  Close,
  Expand,
  FirstAidKit,
  Fold,
  Headset,
  HomeFilled,
  // 改密入口隐藏期间不用；恢复「修改密码」菜单项时一并放开
  // Lock,
  Mute,
  Setting,
  Switch,
  SwitchButton,
  User,
  UserFilled,
  WarningFilled
} from '@element-plus/icons-vue'
import {
  changePassword,
  getPostList,
  getSelfProfile,
  getUnreadCount,
  getUserInfo,
  switchPost
} from '@/api/system'
import {openMessageStream} from '@/api/messageStream'
import {openIotAlarmStream} from '@/api/iotAlarmStream'
// 站内提示音：Web Audio 合成，不引音频文件；静音开关在顶栏（喇叭图标），
// 状态由 lib/alertSound 落 localStorage，挂载时不再强行覆盖用户的选择
import {alertLevelOfSeverity, alertMuted, playAlert, toggleAlertMuted} from '@/lib/alertSound'
import {getMyToday, myCheckIn, myCheckOut} from '@/api/staffAttendance'
import {encryptPassword} from '@/lib/password'
import {loadDictDataMap} from '@/lib/dict-cache'
import {findMenuByPath, loadMenuTree} from '@/lib/menu-cache'
import {loadWorkbenchConfig} from '@/lib/workbench-config'
import {sidebarCollapsed, toggleSidebar} from '@/lib/sidebarState'
import {setPermList} from '@/lib/perm'
import {clearSessionCaches} from '@/lib/session-cache'
import {loadPermissions} from '@/lib/permission'
// 顶栏急诊值班表入口按按钮码显隐（权限集合异步到达，必须用 computed 跟随）
import {hasPerm} from '@/lib/perm'
// 站内信类型目录单点在 messageCatalog（消息工作台）；toast 标题取类型文案
import {
  messageLabel,
} from '@/lib/messageCatalog'
import {resolveLandingPath, resolveWorkspacePath} from '@/lib/role-workspace'
import {isInMyTodayQueue} from '@/lib/todayQueue'
import {patientGenderSymbol} from '@/lib/patientGender'
import PatientSelect from './PatientSelect.vue'
// 患者详情弹框走通用组件（Header / 患者管理页 / 医生站共用同一份实现与字段口径）
import PatientDetailDialog from './PatientDetailDialog.vue'
import BoardConsole from './BoardConsole.vue'
import RobotCallEntry from './RobotCallEntry.vue'
import ErDutyDialog from './ErDutyDialog.vue'
import {useCurrentPatientStore} from '@/stores/currentPatient'

const router = useRouter()
const route = useRoute()
/** 顶栏「监控大屏」观察台：设备告警提示条点击后按类型直接落到对应那块屏 */
const boardConsoleRef = ref(null)
// 全局「当前患者」：患者工作区页面（meta.patientWorkspace）选中患者 = 切换工作对象
const currentPatientStore = useCurrentPatientStore()

// ========== 面包屑：从 sys_menu 菜单树反查 ==========
// 菜单的唯一口径是后端 sys_menu 表（见 source/back_end/sql/52-菜单表重建.sql），
// 这里不再维护第二份「路由 → 面包屑」映射，避免菜单改了、映射忘了改导致面包屑消失。
// 规则：首页 › 一级目录 › 二级菜单；页面没挂菜单时退化为「首页 › 路由 meta.title」。

const menuTree = ref([])

const loadBreadcrumbMenus = async () => {
  try {
    // 与侧边栏共用同一份缓存，不会额外多发请求
    menuTree.value = await loadMenuTree()
  } catch (e) {
    console.error('面包屑菜单加载失败：', e)
  }
}

// 菜单图标名（sys_menu.icon）→ 组件。与 Sidebar 同一口径：认不出来就退成 Document，
// 不留空位（面包屑少一个图标看起来像渲染坏了）。
// 注意：只在模板里现调现取，不要把组件塞进 computed/ref，否则 Vue 会警告组件被响应式代理。
const MENU_ICON_MAP = ElIcons

const resolveMenuIcon = (name) => MENU_ICON_MAP[name] || MENU_ICON_MAP.Document

// 计算面包屑
const breadcrumbs = computed(() => {
  const route = router.currentRoute.value
  const home = {label: '首页', path: '/', clickable: true}

  // 首页只显示「首页」（按路径判，不认路由 name —— 换首页组件时不该悄悄丢掉这条规则）
  if (route.path === '/') {
    return [home]
  }

  const hit = findMenuByPath(menuTree.value, route.path)
  if (hit) {
    return [
      home,
      // 一级目录只是分类，本身没有页面，不给跳转链接
      {label: hit.directory.menuName, icon: hit.directory.icon, path: '', clickable: false},
      {label: hit.menu.menuName, icon: hit.menu.icon, path: hit.menu.path, clickable: false},
    ]
  }

  // 未挂菜单的页面（如已下线的假壳页）：用路由 meta.title 兜住，不留空白
  const title = route.meta?.title
  return title ? [home, {label: title, path: route.path, clickable: false}] : [home]
})

const userInfo = ref({
  userId: '',
  username: '',
  realName: '',
  currentRole: '',
  deptId: null,
  deptName: '',
})

// 角色列表（编码来自 /auth/info，名称按 sys_role 实时解析）
const userRoleCodes = ref([])
const userRoles = computed(() => userRoleCodes.value.map(code => ({code, name: roleNameOf(code)})))

const passwordDialogVisible = ref(false)
const passwordLoading = ref(false)
const passwordForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: '',
})

// 铃铛角标：未读站内信 + 待我处理的流程待办（后端 /system/message/unread/count 聚合，
// 流程待办落在 biz_flow_task、不落站内信）；列表与处置闭环统一在 /todos 统一待办页
const unreadCount = ref(0)

// 实时时钟
const currentTime = ref('')
const currentWeekday = ref('')
const dayNames = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
let clockTimer = null
let messagePollTimer = null
// SSE 是否已降级成轮询：铃铛本来常驻 5 秒轮询（见 onMounted），
// 但「未读数上涨就出声」只在 SSE 断线时生效，否则与推送帧的提示音叠成双响
let messageStreamFallback = false

// ========== 自助打卡胶囊按钮（顶栏右侧）==========
// 状态机：none(未签到) → checkedIn(已签到未签退) → checkedOut(已签退)
// employeeId 由后端从 token 取，前端不传；查不到（患者账号等）就不显示按钮。
const attendance = reactive({
  visible: false,
  loading: false,
  state: 'none',
  label: '签到',
  meta: '',
  tooltip: '点击签到',
})

const fmtClockTime = (t) => t ? String(t).slice(11, 16) : ''
const fmtMinutes = (m) => {
  if (!m) return ''
  const h = Math.floor(m / 60)
  const mm = m % 60
  return h > 0 ? `${h}h${mm > 0 ? mm + 'm' : ''}` : `${mm}m`
}

const loadMyAttendance = async () => {
  try {
    const res = await getMyToday()
    if (res.code !== 200) return
    const row = res.data
    attendance.visible = true
    if (!row) {
      attendance.state = 'none'
      attendance.label = '签到'
      attendance.meta = ''
      attendance.tooltip = '点击签到'
      return
    }
    if (row.checkIn && !row.checkOut) {
      attendance.state = 'checkedIn'
      attendance.label = '签退'
      attendance.meta = fmtClockTime(row.checkIn)
      attendance.tooltip = `已签到 ${fmtClockTime(row.checkIn)}（${row.attendanceStatusText || '正常'}），点击签退`
    } else if (row.checkOut) {
      attendance.state = 'checkedOut'
      attendance.label = '已签退'
      attendance.meta = fmtClockTime(row.checkOut)
      attendance.tooltip = `签退 ${fmtClockTime(row.checkOut)}（${row.attendanceStatusText || '正常'}）· 点击开始新一段出勤`
    } else {
      attendance.state = 'none'
      attendance.label = '签到'
      attendance.meta = ''
      attendance.tooltip = '点击签到'
    }
  } catch (e) {
    // 打卡按钮是辅助功能，挂了不该顶栏崩掉
  }
}

const handleAttendanceClick = async () => {
  if (attendance.loading) return
  // 已签退状态：再点 = 开始今天第二段出勤（下午加班等场景），先确认
  if (attendance.state === 'checkedOut') {
    try {
      await ElMessageBox.confirm(
        '今天已签退，是否开始新一段出勤（加班/第二班）？',
        '继续打卡',
        { confirmButtonText: '开始签到', cancelButtonText: '取消', type: 'info' }
      )
    } catch {
      return
    }
  }
  // 已签到未签退：点按钮 = 签退，二次确认防误触
  if (attendance.state === 'checkedIn') {
    try {
      await ElMessageBox.confirm(
        '确认现在签退吗？',
        '签退确认',
        { confirmButtonText: '确认签退', cancelButtonText: '取消', type: 'warning' }
      )
    } catch {
      return
    }
  }
  attendance.loading = true
  try {
    const api = attendance.state === 'checkedIn' ? myCheckOut : myCheckIn
    const res = await api()
    if (res.code === 200) {
      ElMessage.success(res.data?.message || (attendance.state === 'checkedIn' ? '已签退' : '已签到'))
      await loadMyAttendance()
    }
  } catch (e) {
    // 全局拦截器统一弹错
  } finally {
    attendance.loading = false
  }
}
// SSE 关闭函数（openMessageStream 返回）；null = 未连接或已降级轮询
let closeMessageStream = null
// 设备告警流（科室广播）：顶栏负责"人到哪儿都能收到"，页面只负责自己的卡片刷新
let closeIotAlarmStream = null
/** 已弹过的告警事件ID：SSE 重连补发/QoS1 重复帧不重复弹 */
const notifiedAlarmIds = new Set()

/**
 * 同类告警聚合：设备科一次可能同时收到几十台设备离线（仿真停机/网关断电），
 * 逐条弹窗会把屏幕刷满、声音也连成一片。按「设备类型 + 事件码」合并成一条，
 * 就地累加计数，点开去对应页面看明细。
 */
const alarmBurst = new Map()
const ALARM_BURST_WINDOW_MS = 10_000
/** 墙屏页：不弹告警浮层（挂着没人点，浮层只盖读数；处置在告警中心）。 */
const IOT_WALL_PATHS = new Set(['/iot-gas', '/iot-assets'])

/**
 * 设备告警提示条（取代原先常驻的聚合浮层）：
 * 右上角逐条堆叠、每条 5 秒自动消失、不带「收起 / 清空」这类按钮，整条点击跳明细页。
 * 顶栏不再提供「屏蔽提示」开关（已按要求撤掉）：提示条固定开启，只跳过墙屏页。
 */
const IOT_ALARM_TOAST_MAX = 3
const IOT_ALARM_TOAST_TTL_MS = 5_000
const iotAlarmToasts = ref([])
let iotAlarmSeq = 0
/** uid → 自动消失计时器；同类告警再触发时重置，保证「最后一条之后 5 秒」才收 */
const iotAlarmTimers = new Map()

const dismissIotAlarm = (uid) => {
  const timer = iotAlarmTimers.get(uid)
  if (timer) {
    clearTimeout(timer)
    iotAlarmTimers.delete(uid)
  }
  iotAlarmToasts.value = iotAlarmToasts.value.filter(a => a.uid !== uid)
}

const clearIotAlarms = () => {
  iotAlarmTimers.forEach(timer => clearTimeout(timer))
  iotAlarmTimers.clear()
  iotAlarmToasts.value = []
}

const armIotAlarmDismiss = (uid) => {
  const timer = iotAlarmTimers.get(uid)
  if (timer) clearTimeout(timer)
  iotAlarmTimers.set(uid, setTimeout(() => dismissIotAlarm(uid), IOT_ALARM_TOAST_TTL_MS))
}

/** 同一 key 就地合并计数并置顶（不追加第二条）；超上限先收掉最旧那条，免得屏幕被刷满 */
const pushIotAlarm = (alarm) => {
  const timeText = new Date().toLocaleTimeString('zh-CN', {hour12: false})
  const existing = iotAlarmToasts.value.find(a => a.key === alarm.key)
  if (existing) {
    existing.count += 1
    Object.assign(existing, alarm, {uid: existing.uid, count: existing.count, timeText})
    iotAlarmToasts.value = [existing, ...iotAlarmToasts.value.filter(a => a.uid !== existing.uid)]
    armIotAlarmDismiss(existing.uid)
    return
  }
  const uid = `alarm-${++iotAlarmSeq}`
  iotAlarmToasts.value = [{...alarm, uid, timeText, count: 1}, ...iotAlarmToasts.value]
  while (iotAlarmToasts.value.length > IOT_ALARM_TOAST_MAX) {
    dismissIotAlarm(iotAlarmToasts.value[iotAlarmToasts.value.length - 1].uid)
  }
  armIotAlarmDismiss(uid)
}

const openIotAlarm = (alarm) => {
  // 先按监控大屏的弹框看一眼对应那块屏（不跳路由，关掉即结束）
  boardConsoleRef.value?.openAt(iotAlarmBoardKey(alarm.deviceType))
  // 点进去就是看过了，立刻收掉这条，不等 5 秒
  if (alarm.uid) dismissIotAlarm(alarm.uid)
}

/** 设备告警按类型落到监控大屏清单里的哪一块：资产找设备、气体看压力、机器人看设备台账，其余进设备监控 */
const iotAlarmBoardKey = (deviceType) => {
  switch (deviceType) {
    case 'asset':
      return 'assets'
    case 'gas':
      return 'gas'
    case 'bed':
    case 'monitor':
    case 'pump':
      // 床位/床垫/监护仪/输液泵都在病区患者监护的床位卡上
      return 'ward'
    case 'coldchain':
      return 'coldchain'
    case 'robot':
      return 'devices'
    default:
      return 'devices'
  }
}

// 患者搜索（PatientSelect 负责选人，选中后按「当前页面 + 当前角色」分流）
const showPatientDetail = ref(false)
const selectedPatient = ref(null)
const selectedPatientId = ref('')
const patientSelectRef = ref(null)

/**
 * 切换身份（角色 / 科室）后必须丢弃的两样东西：
 *
 * ① **当前患者**——接诊对象归属「人 + 岗位 + 科室」三要素，上一位患者既不在新岗位的
 *    业务范围里（收费员不该接着看医生的接诊对象），条子留着就是张冠李戴；
 * ② **下拉里已搜出的结果**——结果的置顶与「今日就诊 / 全院档案」分组是后端按当前角色
 *    算的，留着旧结果 = 还是上一个岗位的口径，看起来就像「切了没变」。
 *
 * clearSession 连 sessionStorage 一起清（该 store 有会话级持久化），否则刷新页面后
 * store.restore() 又会把这位患者恢复出来。
 * 调用方（切角色 / 切科室 / 登出）随后都会重建身份上下文，见 {@link landOnRoleWorkspace}。
 */
const resetPatientIdentityState = () => {
  currentPatientStore.clearSession()
  selectedPatient.value = null
  selectedPatientId.value = ''
  showPatientDetail.value = false
  patientSelectRef.value?.reset()
}

/**
 * 切换角色 / 科室后的落点 —— 「旧页面必须下岗」的唯一执行处
 *
 * 为什么不能用 `window.location.reload()`（原实现）：
 *   reload 换掉的是**进程**，不是**路由** —— 它回到**同一个 URL**。
 *   于是新角色没有权限的那一页被原样恢复：药剂师登进「角色管理」照样看到角色列表、
 *   照样刷数据（服务端当前无 `@PreAuthorize`，请求 200，页面看起来完全"正常"）。
 *   同时重载期间侧栏先渲染「菜单加载中…」，用户看到的是空菜单 ——
 *   所以现象被描述成「菜单没换，得手工刷新一下」。
 *
 * 这里改成：**清缓存 → 重新拉菜单 → 跳到新角色该待的页面**。
 *   · 清缓存：`clearSessionCaches` 一处清齐菜单树/工作台配置/角色权限码/按钮权限集
 *     （进程内缓存不清的话，Sidebar/面包屑/permission 下次仍拿旧角色那份）。
 *   · 跳转：落地页由 `resolveLandingPath` 从**新角色的菜单**推导（有工作台去工作台，
 *     没有回首页）。与路由守卫用的是**同一套推导**，不会出现「切换跳到 A、守卫认为该在 B」
 *     的来回弹。
 *   · 用 `router.replace` 而非 push：切角色不是"用户的浏览历史"，回退键应该回到上一步操作
 *     而不是"上一个角色看过的页面"。
 */
const landOnRoleWorkspace = async () => {
  clearSessionCaches()
  // 菜单必须**强制重取**：缓存刚被清掉，但 Header 自己的菜单树 ref 还存着旧的那份
  let tree = []
  try {
    tree = await loadMenuTree(true)
    menuTree.value = tree
  } catch (e) {
    console.error('切换角色后重新加载菜单失败：', e)
    // 拉不到菜单也必须离开当前页 —— 停在旧岗位的页面上比回首页更危险
    menuTree.value = []
  }
  // 落点策略（landing_scope）也要在新 token 下重取，且**必须在决策落点之前 await 完**：
  // 先跳 '/' 再改跳工作站会让人看见一次闪跳。拉不到就按 0（= 旧行为）走。
  let landingScope = 0
  try {
    landingScope = (await loadWorkbenchConfig()).landingScope
  } catch (e) {
    console.error('切换角色后重新加载工作台配置失败：', e)
  }
  const landing = resolveLandingPath(router, tree, userInfo.value.currentRole, landingScope)
  // 落地页与当前路径相同（如医生切医生）则不动，避免无谓的重导航
  if (route.path !== landing) {
    await router.replace(landing)
  }
}

/**
 * 顶部搜索选中患者后去哪 —— 真实 HIS 里这一步是「定当前患者」，不是「查一下」：
 *   ① 当前页就是患者工作区 → 就地切换，能不能接由工作区自己校验；
 *   ② 不是工作区、但当前角色**有**工作台、**且这人今天确实排给了我** → 带患者跳过去接着干活
 *      （医生在报表页搜到自己的患者，期望的是直接去接诊，而不是看个只读弹框）；
 *   ③ 其他情况（没有工作台 / 不是我的今日患者）→ 弹详情框查档。
 * 工作台从当前角色可见菜单里推导（lib/role-workspace），角色增减不用改这里。
 *
 * ② 里那个「今天确实排给了我」是必须的，不是严谨性洁癖：医生站首次加载会自动选中
 * 队列里**正在就诊**的患者，而开单全挂「当前患者」。不校验就带过去 = 医生搜 A、
 * 页面选中了 C，看错人就是开错单（见 lib/todayQueue.js）。
 */
const handlePatientSelect = async (patient) => {
  if (!patient?.id) return

  // ① 就地切换
  if (route.meta.patientWorkspace) {
    currentPatientStore.setPatient(patient)
    return
  }

  // ② 找当前角色的工作台。菜单拉不到就当没有工作台，直接查档
  //（不因为菜单故障挡住选人，也不假装能接诊）
  let workspace = ''
  try {
    const menuTree = await loadMenuTree()
    workspace = resolveWorkspacePath(router, menuTree, userInfo.value.currentRole)
  } catch (error) {
    workspace = ''
  }

  // ②-2 有工作台，还要确认这人在我今日队列里才带过去
  let queueCheckFailed = false
  if (workspace && workspace !== route.path) {
    let admitted = false
    try {
      admitted = await isInMyTodayQueue(patient.id)
    } catch (error) {
      // 队列查不到时**不跳**：跳过去医生站会误选队列里就诊中的别人。
      // 宁可这次只让医生看档案（并明确告诉他没确认成功），也不能赌。
      queueCheckFailed = true
    }
    if (admitted) {
      currentPatientStore.setPatient(patient)
      // 带 patientId 是为了刷新后还能回到这个患者（store 也有会话级持久化，双保险）
      router.push({path: workspace, query: {patientId: String(patient.id)}})
      return
    }
  }

  // ③ 查档
  selectedPatient.value = patient
  selectedPatientId.value = String(patient.id)
  showPatientDetail.value = true
  if (queueCheckFailed) {
    ElMessage.warning('未能确认该患者是否在您今日的候诊队列（队列查询失败），已改为展示患者档案')
  }
}

// 工作台判定「这个人不在我今天的业务里」时，通过 store 把患者交回详情框（见 currentPatient.requestDetail）
watch(() => currentPatientStore.detailRequest, (req) => {
  if (!req?.patientId) return
  const picked = currentPatientStore.patient
  selectedPatient.value = picked && String(picked.id) === req.patientId ? picked : null
  selectedPatientId.value = req.patientId
  showPatientDetail.value = true
})

/* ---------- 当前患者常驻条 ---------- */
const currentPatient = computed(() => currentPatientStore.patient)

// 性别 + 年龄（防错三要素里的两个，姓名在旁边）；患者号放 title 悬停可见，
// 完整身份信息点条子看档案 —— 顶栏空间有限，塞患者号会把搜索框挤没
const currentPatientMeta = computed(() => {
  const p = currentPatient.value
  if (!p) return ''
  const parts = []
  // 只在码值 1/2 时显示符号：patientGenderSymbol 对「未知/脏码值(0)/字段没带」都返回 '?'，
  // 而医生站队列行本身不带 gender —— 条子上挂个孤零零的「?」看着像页面坏了。
  // 这里宁可不显示（未知 ≠ 显示成一个问号），要查证性别就点开档案。
  const g = patientGenderSymbol(p.gender)
  if (g === '♂' || g === '♀') parts.push(g)
  const age = p.age ?? p.patientAge
  if (age !== null && age !== undefined && age !== '') parts.push(`${age}岁`)
  return parts.join(' ')
})

// 过敏史只有「确实有」才亮红标：没有该字段（如医生站队列行）时不显示，不假装「无过敏」
const currentPatientAllergy = computed(() => {
  const a = currentPatient.value?.allergyHistory
  return !!a && String(a).trim() !== '' && String(a).trim() !== '无'
})

const openCurrentPatientDetail = () => {
  const p = currentPatient.value
  if (!p?.id) return
  selectedPatient.value = p
  selectedPatientId.value = String(p.id)
  showPatientDetail.value = true
}

const clearCurrentPatient = () => {
  if (!currentPatient.value) return
  currentPatientStore.clear()
  ElMessage.success('已清除当前患者')
}

const updateClock = () => {
  const now = new Date()
  const y = now.getFullYear()
  const mon = String(now.getMonth() + 1).padStart(2, '0')
  const d = String(now.getDate()).padStart(2, '0')
  const h = String(now.getHours()).padStart(2, '0')
  const m = String(now.getMinutes()).padStart(2, '0')
  const s = String(now.getSeconds()).padStart(2, '0')
  currentTime.value = `${y}-${mon}-${d} ${h}:${m}:${s}`
  currentWeekday.value = dayNames[now.getDay()]
}

const userDeptName = computed(() => userInfo.value.deptName || '')

// 角色编码到名称：由 /auth/info 一次性带出（只要求登录），不再请求全院角色字典 ——
// 那是管理岗接口，非管理岗进首页就会被拦成 403。
// roleNameMap 只在拿不到时兜底；字典里没有的码值渲染成「未知(n)」，不静显示成某个看起来合法的角色名。
const roleDict = ref([])

// 顶栏「急诊值班表」：按按钮码显隐（隐藏菜单仍保留该码），点开是弹框不是跳页
const erDutyVisible = ref(false)
const canViewErDuty = computed(() => hasPerm('schedule:erDuty:view'))

const roleNameMap = {
  '10012': '系统管理员',
  '10013': '医生',
  '10014': '住院护士',
  '10016': '药剂师',
  '10011': '其他',
}

const roleNameOf = (code) => {
  if (!code) return ''
  const hit = roleDict.value.find(r => String(r.roleCode) === String(code))
  if (hit) return hit.roleName
  return roleNameMap[code] || `未知(${code})`
}

onMounted(() => {
  loadUserInfo()
  loadUnreadCount()
  // 岗位清单静默预热：入口常驻，清单只用于弹框列表填充
  loadUserPosts().catch((error) => console.error('预取岗位列表失败', error))
  // 按钮权限集首屏就位（v-perm / hasPerm 用），避免按钮翻转闪烁
  loadPermissions()
  loadBreadcrumbMenus()
  updateClock()
  clockTimer = setInterval(updateClock, 1000)
  connectMessageStream()
  connectIotAlarmStream()
  // 铃铛角标 = 未读站内信 + 待我处理的流程待办：流程待办不落站内信，SSE 收不到帧，
  // 只在断线时轮询会让「有待办、铃铛不亮」一直挂着，故常驻 5 秒刷新
  messagePollTimer = setInterval(loadUnreadCount, 5000)
  loadMyAttendance()
})

onUnmounted(() => {
  if (clockTimer) clearInterval(clockTimer)
  if (messagePollTimer) clearInterval(messagePollTimer)
  clearIotAlarms()
  if (closeMessageStream) closeMessageStream()
  if (closeIotAlarmStream) closeIotAlarmStream()
})

/**
 * 消息实时通道：SSE 推送优先（新消息秒达），负责「响铃 + 弹通知 + 触发角标重算」。
 * 角标另有一条常驻 5 秒轮询（见 onMounted）：流程待办不落站内信，SSE 没有帧可推，
 * 只靠推送会漏掉「只排了流程待办」的账号。
 * SSE 用原生 fetch 流（EventSource 带不了 Authorization 头，request.js 壳也不兼容），
 * 见 api/messageStream.js。
 */
const connectMessageStream = () => {
  closeMessageStream = openMessageStream({
    onMessage: (data) => {
      if (data.type !== 'new-message') return
      // 帧能到 = 通道活着，轮询那边不用再补提示音（否则一次新消息会响两遍）
      messageStreamFallback = false
      // 推送帧里的 unread 只数站内信，不含流程待办（流程待办不落站内信）；
      // 直接赋过去会把「未读消息 + 待我处理的流程待办」的角标打回去，故按聚合口径重拉一次。
      // 声音与弹窗照旧立刻给。
      loadUnreadCount()
      // 消息到达先出声再弹通知：急会诊(urgent)三连音、重要提醒(warning)双音、普通通知单短音
      playAlert(alertLevelOfSeverity(data.severity))
      ElNotification({
        title: messageLabel(data.bizType) || '新消息',
        message: data.title || '您有一条新消息',
        type: data.severity === 'urgent' ? 'error' : data.severity === 'warning' ? 'warning' : 'info',
        duration: data.severity === 'urgent' ? 0 : 5000,
        // 位置统一：水平居中、垂直贴顶（不压顶栏），多条目向下堆叠。
        // EP 的 offset 会被 notify 内部再加一个 16px 的 GAP_SIZE，故传 56 → 实际 top 72，
        // 与设备告警栈 .iot-alarm-stack 的首条位置严格对齐；
        // 水平居中在 style.css 的 .el-notification.notify-center 里做（EP 的 right 来自 CSS 类，可覆盖）。
        offset: 56,
        customClass: 'notify-center',
      })
    },
    onFallback: (reason) => {
      console.warn('消息 SSE 断开，退回轮询：', reason)
      closeMessageStream = null
      messageStreamFallback = true // 轮询本就常驻，这里只是恢复「上涨出声」
    },
  })
}

/**
 * 设备告警通道（科室广播）：设备事件一落库就推一帧。
 * <p>
 * 为什么放在顶栏：护士不在监护大屏前也要收到——"几床的泵没电了、哪个信标要换电池"
 * 不能等人正好开着某个页面才提示。这里只负责"弹框 + 声音 + 点进去"，
 * 卡片变色/趋势由各页面自己拉数据。
 * <p>
 * 只在病区监护大屏页不发声：那页有自己的告警音（含 15/60 秒重响），两边都响会叠成双音。
 * 设备科岗位额外订阅全院设备总台（后端按角色判断）：设备出区、离线、定位信号弱都不带患者绑定，
 * 只走使用科室永远到不了设备科，这条流必须一起收。
 */
const connectIotAlarmStream = () => {
  closeIotAlarmStream = openIotAlarmStream({
    onAlarm: (data) => {
      if (!data || data.type !== 'iot-alarm') return
      const eventId = String(data.eventId ?? '')
      if (eventId && notifiedAlarmIds.has(eventId)) return
      if (eventId) {
        notifiedAlarmIds.add(eventId)
        // 只留最近 300 条，长时间开着的机器别把内存撑大
        if (notifiedAlarmIds.size > 300) notifiedAlarmIds.delete(notifiedAlarmIds.values().next().value)
      }
      const level = Number(data.level) || 1
      if (level < 2) return
      const tone = level >= 3 ? 'critical' : 'warning'
      if (route.path !== '/iot-ward') playAlert(tone)
      // 同类告警合并：一台网关掉线会同时带出几十台设备离线，逐条弹会把屏幕和声音都刷爆
      const key = `${data.deviceType || ''}|${data.eventCode || ''}`
      let burst = alarmBurst.get(key)
      if (!burst) {
        burst = {count: 0, timer: null}
        alarmBurst.set(key, burst)
      }
      burst.count += 1
      burst.last = data
      if (burst.timer) clearTimeout(burst.timer)
      burst.timer = setTimeout(() => alarmBurst.delete(key), ALARM_BURST_WINDOW_MS)

      // 定位按「科室 / 病区 / 床号」拼：同科室多病区床号会重复，只给床号护士找不到人。
      // 没绑患者的设备（备用泵、资产标签）只有档案位置，档案里常带科室前缀，去掉再拼避免「心血管内科 / 心血管内科护士站」。
      const rawLoc = (data.locationText || '').trim()
      const locTail = rawLoc && data.deptName && rawLoc.startsWith(data.deptName)
        ? rawLoc.slice(data.deptName.length).trim()
        : rawLoc
      const locationText = [
        data.deptName,
        data.wardName,
        data.bedNo ? `${data.bedNo} 床` : '',
        // 有结构化床号时档案位置一般是重复的，只在没有床号时兜底
        data.bedNo ? '' : locTail,
      ]
        .filter(Boolean)
        .join(' / ')
      const deviceTag = data.deviceNo ? `（${data.deviceNo}）` : ''
      const head = locationText ? `${locationText}${deviceTag}` : (data.deviceNo || '未知设备')
      const typeText = data.deviceTypeLabel || data.deviceType || '设备'
      // 墙屏页（气体、资产定位）不弹：挂着的屏幕没人点，浮层只会盖住读数，处置去告警中心
      if (!IOT_WALL_PATHS.has(route.path)) {
        pushIotAlarm({
          key,
          title: data.eventCodeText || '设备告警',
          message: burst.count > 1
              ? `${typeText}：${burst.count} 条同类，最近 ${head}　${data.detail || ''}`
              : `${head}　${data.detail || ''}`,
          level,
          deviceType: data.deviceType,
          deviceNo: data.deviceNo,
        })
      }
    },
    onFallback: (reason) => {
      // 设备告警流断了不降级轮询：监护大屏自己有 10 秒轮询兜底，顶栏不重复造一套
      console.warn('设备告警 SSE 断开：', reason)
      closeIotAlarmStream = null
    },
  })
}

const loadUnreadCount = async () => {
  try {
    const res = await getUnreadCount()
    if (res.code === 200) {
      const next = Number(res.data) || 0
      // 降级轮询时也要出声（SSE 断线不能变成哑巴）：只在角标上涨时响，
      // 读消息导致的下落不响；SSE 正常时不响，避免与推送帧的提示音双响
      if (messageStreamFallback && next > unreadCount.value) playAlert('info')
      unreadCount.value = next
    }
  } catch (error) {
    console.error('加载未读消息数量失败', error)
  }
}

// 铃铛 = 进统一待办（列表/已读/处置闭环都在该页，顶栏不再另开消息抽屉）
const handleOpenMessages = () => {
  router.push('/todos')
}

const loadUserInfo = async () => {
  try {
    const res = await getUserInfo()
    if (res.code === 200) {
      userInfo.value = {
        userId: res.data.userId,
        username: res.data.username,
        realName: res.data.realName,
        currentRole: res.data.currentRole || '',
        deptId: res.data.deptId,
        deptName: res.data.deptName || '',
      }
      // 当前岗位科室落 localStorage：全局浮窗（叫车预填发起站点）等非 Header 组件只认这里
      localStorage.setItem('deptId', String(res.data.deptId ?? ''))
      localStorage.setItem('deptName', res.data.deptName || '')
      // 本人员工ID：出院「主管医师本人才能开」这类归属判断要用（雪花ID，已按字符串返回）
      localStorage.setItem('employeeId', String(res.data.employeeId ?? ''))
      // 数据范围：科室岗位（真）= 只看本科室，页面据此落「科室口径」默认视图
      localStorage.setItem('dataScoped', res.data.dataScoped === true ? '1' : '0')
      // 获取用户角色列表（带角色名称）
      userRoleCodes.value = res.data.roles || []
      // 我自己的角色码→名称，顶栏标签与切换角色弹窗都用它（不用再请求全院角色字典）
      roleDict.value = res.data.roleNames || []
      // 当前角色权限码集合 → v-perm / hasPerm 按钮级显隐的数据源
      setPermList(res.data.permissions || [])
    } else {
      loadFromStorage()
    }
  } catch {
    loadFromStorage()
  }
}

const loadFromStorage = () => {
  userInfo.value.userId = localStorage.getItem('userId') || ''
  userInfo.value.username = localStorage.getItem('username') || ''
  userInfo.value.realName = localStorage.getItem('realName') || '管理员'
  userInfo.value.currentRole = localStorage.getItem('currentRole') || ''
  userInfo.value.deptName = localStorage.getItem('deptName') || ''
  const rolesStr = localStorage.getItem('roles')
  if (rolesStr) {
    userRoleCodes.value = JSON.parse(rolesStr)
  }
}

const displayName = computed(() => userInfo.value.realName || userInfo.value.username || '管理员')

const currentRoleLabel = computed(() => {
  if (!userInfo.value.currentRole) return '未选择角色'
  return roleNameOf(userInfo.value.currentRole)
})

const currentPostLabel = computed(() => [userDeptName.value, currentRoleLabel.value].filter(Boolean).join(' · '))

const handleCommand = (command) => {
  switch (command) {
    case 'profile':
      handleProfile()
      break
    case 'password':
      handleChangePassword()
      break
    case 'switchPost':
      handleShowSwitchPost()
      break
    case 'logout':
      handleLogout()
      break
  }
}

/* ---------- 切换岗位（角色 × 科室，成对切换）----------
   原先是「切换角色」「切换科室」两个独立弹窗、两个独立接口，各自只查自己的表，
   于是骨科医生先切药剂师、再切药房就能拼出一个从没分配过的身份（菜单按药剂师画、
   数据按药房取）。现在只列 sys_employee_post 里真实存在的岗位，选一条整体切换。 */
const showSwitchPostDialog = ref(false)
const userPosts = ref([])
const postsLoading = ref(false)
const postKeyword = ref('')

// 「切换岗位」入口常驻：不管名下有几个岗位都显示，让任何人随时能确认自己当前用的是哪个岗位。
// 单岗账号点开只有一条「当前 ✓」+ 一句说明（后端 sys_employee_post 里确实只有这一行），
// 不是「没权限」，也不是「能切到别的科室」。fail-closed 改为 fail-open：清单没取回来时
// 入口照样在，弹框里给「岗位清单加载失败」的可读提示，避免把权限问题藏进一个消失的按钮。
const postsLoadFailed = ref(false)

// 岗位清单一次取回：弹框列表用，打开弹框不再重复请求
const loadUserPosts = async () => {
  const res = await getPostList()
  if (res.code === 200) {
    userPosts.value = res.data || []
    postsLoadFailed.value = false
  }
}

// 科室在前、角色在后：先认「在哪个科室」再认「以什么身份」，跟管理端岗位表的列序一致
const postLabel = (post) => `${post.deptName} · ${post.roleName}`

// deptId 有 string/number 混型（雪花ID 走字符串），一律字符串比较
const isCurrentPost = (post) =>
    post.roleCode === userInfo.value.currentRole && String(post.deptId) === String(userInfo.value.deptId)

// 当前岗位置顶 + 关键字过滤：多科室多角色的账号（实测有 94 个科室的）光靠滚动翻不完
const visiblePosts = computed(() => {
  const kw = postKeyword.value.trim().toLowerCase()
  const list = kw
      ? userPosts.value.filter(p => postLabel(p).toLowerCase().includes(kw))
      : userPosts.value
  return [...list.filter(isCurrentPost), ...list.filter(p => !isCurrentPost(p))]
})

// 只渲染前 50 条：万能演示账号实测 1692 条岗位（94 科室 × 18 角色），
// 全量 v-for 会把主线程冻住几十秒 —— 一个「看一眼就切」的弹窗不该有这种代价，
// 翻不到就提示输入科室名过滤（搜索走 visiblePosts，不限量）。
const POST_RENDER_LIMIT = 50
const renderPosts = computed(() => visiblePosts.value.slice(0, POST_RENDER_LIMIT))

const handleShowSwitchPost = async () => {
  postKeyword.value = ''
  showSwitchPostDialog.value = true
  postsLoading.value = true
  try {
    await loadUserPosts()
  } catch (error) {
    postsLoadFailed.value = true
    console.error('加载岗位列表失败', error)
  } finally {
    postsLoading.value = false
  }
}

const handleSwitchPost = async (post) => {
  if (isCurrentPost(post)) {
    ElMessage.info('当前已在该岗位')
    return
  }
  postsLoading.value = true
  try {
    const res = await switchPost({roleCode: post.roleCode, deptId: post.deptId})
    if (res.code === 200) {
      const data = res.data || {}
      userInfo.value.currentRole = data.currentRole || post.roleCode
      userInfo.value.deptId = data.deptId ?? post.deptId
      userInfo.value.deptName = data.deptName || post.deptName
      localStorage.setItem('currentRole', userInfo.value.currentRole)
      localStorage.setItem('deptId', String(userInfo.value.deptId))
      localStorage.setItem('deptName', userInfo.value.deptName)
      // 岗位是会话级选择，后端把角色与科室一起写进了新 token —— 必须立刻换掉旧 token，
      // 否则下一个请求仍按库里的默认身份算（页面显示新岗位、接口按旧岗位，两边各说各话），
      // 刷新后连顶栏都会变回原岗位
      if (data.token) {
        localStorage.setItem('token', data.token)
      }
      ElMessage.success(`已切换到${postLabel(post)}`)
      showSwitchPostDialog.value = false
      // 换岗位 = 换一份「我的患者」+ 换一套搜索口径，见 resetPatientIdentityState
      resetPatientIdentityState()
      // 岗位变了，页面上按科室取的那些数据（在院患者、候诊队列、排班）全部作废：
      // 清全套会话缓存（含按钮权限集）+ 回到本岗位工作台，而不是 reload 原地重来 ——
      // 否则会停在「新岗位的页面上还显示旧科室的患者」这种更隐蔽的错配
      await landOnRoleWorkspace()
    } 
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    // 后端 fail-closed：越权组合（这个角色在这个科室没配过岗位）直接拒绝，原因原样弹出
    
  } finally {
    postsLoading.value = false
  }
}

// ========== 用户信息（个人档案）==========
// 头部只显示身份概要，完整档案在点开时按需拉取：一次 selfProfile（已含岗位）+ 一次字典
const profileDialogVisible = ref(false)
const profileLoading = ref(false)
const profileData = ref(null)
const profileLoadFailed = ref(false)
const profileDicts = ref({empType: [], title: [], gender: [], userType: []})

// 码值 -> 文案：字典里没有就渲染「未知(n)」，不回落成某个看起来合法的值
const dictLabel = (list, value) => {
  if (value === null || value === undefined || value === '') return ''
  const hit = (list || []).find(item => String(item.dictValue) === String(value))
  return hit ? hit.dictLabel : `未知(${value})`
}

const avatarText = computed(() => (displayName.value || '?').slice(0, 1))

// 岗位（角色 × 科室）：selfProfile 直接带回，不再单独请求科室列表 ——
// 分开取就会出现「角色 3 个、科室 5 个，但真正分配过的岗位只有 2 个」这种对不上的展示
const profilePosts = computed(() => profileData.value?.posts || [])

// 同上：这一栏只有 104px 高的滚动区，却要为 1692 条岗位建 1692 个节点；截断后补一条总数
const renderProfilePosts = computed(() => profilePosts.value.slice(0, POST_RENDER_LIMIT))

const profileGroups = computed(() => {
  const d = profileData.value
  if (!d) return []
  const dicts = profileDicts.value
  return [
    {
      title: '账号信息',
      items: [
        ['登录账号', d.userName],
        ['工号', d.empNo],
        ['用户类型', dictLabel(dicts.userType, d.userType)],
        ['账号状态', d.status === 1 ? '启用' : d.status === 0 ? '禁用' : `未知(${d.status})`],
        ['账号创建', d.createTime],
        ['密码更新', d.passwordUpdateTime],
      ]
    },
    {
      title: '登录信息',
      items: [
        ['登录次数', d.loginCount === null || d.loginCount === undefined ? '' : `${d.loginCount} 次`],
        ['最后登录', d.lastLoginTime],
        ['登录 IP', d.lastLoginIp],
      ]
    },
    {
      title: '岗位信息',
      items: [
        ['真实姓名', d.realName],
        ['员工类型', dictLabel(dicts.empType, d.empType)],
        ['职称', dictLabel(dicts.title, d.title)],
        ['学历', dictLabel(dicts.education, d.education)],
        ['入职日期', d.hireDate],
        ['专业特长', d.specialty],
      ]
    },
    {
      title: '联系方式',
      items: [
        ['手机号码', d.phone],
        ['电子邮箱', d.email],
        ['性别', dictLabel(dicts.gender, d.gender)],
        ['出生日期', d.birthDate],
        ['身份证号', d.idCard],
        ['主科室', d.deptName],
      ]
    },
  ]
})

const loadProfile = async () => {
  profileLoading.value = true
  profileLoadFailed.value = false
  profileData.value = null
  try {
    const [detailRes, dictMap] = await Promise.all([
      getSelfProfile(),
      loadDictDataMap('emp_type,sys_hospital_title,sys_gender,his_user_type,his_education'),
    ])
    if (detailRes.code === 200 && detailRes.data) {
      profileData.value = detailRes.data
    } else {
      profileLoadFailed.value = true
    }
    if (dictMap) {
      profileDicts.value = {
        empType: dictMap.emp_type || [],
        title: dictMap.sys_hospital_title || [],
        gender: dictMap.sys_gender || [],
        userType: dictMap.his_user_type || [],
        education: dictMap.his_education || [],
      }
    }
  } catch (error) {
    console.error('加载用户信息失败', error)
    profileLoadFailed.value = true
  } finally {
    profileLoading.value = false
  }
}

const handleProfile = () => {
  if (!userInfo.value.userId) {
    ElMessage.warning('未获取到当前登录用户标识，请重新登录后查看')
    return
  }
  profileDialogVisible.value = true
  loadProfile()
}

const handleChangePassword = () => {
  passwordForm.oldPassword = ''
  passwordForm.newPassword = ''
  passwordForm.confirmPassword = ''
  passwordDialogVisible.value = true
}

const validatePassword = () => {
  if (!passwordForm.oldPassword) {
    ElMessage.warning('请输入旧密码')
    return false
  }
  if (!passwordForm.newPassword) {
    ElMessage.warning('请输入新密码')
    return false
  }
  if (passwordForm.newPassword.length < 6) {
    ElMessage.warning('新密码长度不能少于6位')
    return false
  }
  if (passwordForm.newPassword !== passwordForm.confirmPassword) {
    ElMessage.warning('两次输入的密码不一致')
    return false
  }
  return true
}

const submitChangePassword = async () => {
  if (!validatePassword()) return

  passwordLoading.value = true
  try {
    // 新旧口令都走 SM2 加密提交（与登录同一对公钥）：改密码是新口令第一次上网，不能明文。
    const res = await changePassword({
      oldPassword: await encryptPassword(passwordForm.oldPassword),
      newPassword: await encryptPassword(passwordForm.newPassword),
    })
    if (res.code === 200) {
      ElMessage.success('密码修改成功')
      passwordDialogVisible.value = false
    } 
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    passwordLoading.value = false
  }
}

const handleLogout = async () => {
  try {
    await ElMessageBox.confirm('确定要退出登录吗？', '退出登录', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning',
    })

    localStorage.removeItem('token')
    localStorage.removeItem('userId')
    localStorage.removeItem('username')
    localStorage.removeItem('realName')
    localStorage.removeItem('currentRole')
    localStorage.removeItem('roles')

    // 顺手丢掉会话级「当前患者」，否则退出后换个账号登录会看到上一个人的名字挂在顶部
    resetPatientIdentityState()

    ElMessage.success('已退出登录')
    await router.push('/login')
    // 菜单/权限/工作台配置的模块级缓存必须清，否则下一个账号侧边栏画的还是这个角色的菜单。
    // 但只能放在跳转之后：提前清会推进代次，驱动仍挂载的 Sidebar/工作台在 token 已删后重拉 → 401 刷屏
    clearSessionCaches()
  } catch {
    // 用户取消
  }
}
</script>

<style scoped>
/* ---------- 面包屑图标 ----------
   el-icon 的 svg 用 fill="currentColor"，一旦 text-white/70 这类的透明度写法没生效，
   就会退回继承链上的默认色（nav 上没设 color → 黑），图标直接压在深色底上。
   这里把色值钉死在 svg 自身，并给 nav 兜一个基础色，不再依赖继承。 */
.breadcrumb-nav {
  color: #fff;
}

.breadcrumb-nav :deep(svg) {
  fill: #ffffff;
}

:deep(.el-select .el-input__wrapper) {
  border: 1.5px solid #d1d5db;
  border-radius: 8px;
  background-color: #f9fafb;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.05);
  height: 36px;
}

:deep(.el-select .el-input__wrapper:hover) {
  border-color: #93c5fd;
}

:deep(.el-select .el-input__wrapper.is-focus) {
  border-color: #3b82f6;
  box-shadow: 0 0 0 2px rgba(59, 130, 246, 0.15);
}

:deep(.el-select .el-input__inner::placeholder) {
  color: #6b7280;
}

/* ---------- 当前患者常驻条（真实 HIS 顶部的「现在给谁看病」） ----------
   这一条是开医嘱/开药/开检查前的最后一道防错提示，必须一眼能看见：
   加深底色 + 亮描边 + 投影让它从纯色 header 上「浮」出来，姓名加粗放大，
   「当前患者」四个字做成白底蓝字小标签（纯文字太淡，扫过去会漏掉）。 */
.cp-chip {
  display: flex;
  align-items: center;
  gap: 7px;
  flex-shrink: 0;
  max-width: 260px;
  min-width: 0;
  padding: 6px 8px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.26);
  border: 1px solid rgba(255, 255, 255, 0.6);
  box-shadow: 0 1px 6px rgba(6, 45, 84, 0.3);
  color: #fff;
  cursor: pointer;
  transition: background 0.15s ease, box-shadow 0.15s ease;
}

.cp-chip:hover {
  background: rgba(255, 255, 255, 0.4);
  box-shadow: 0 2px 10px rgba(6, 45, 84, 0.38);
}

.cp-label {
  flex-shrink: 0;
  padding: 2px 6px;
  border-radius: 4px;
  background: #fff;
  color: #0A4376;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.3px;
}

.cp-name {
  flex-shrink: 0;
  font-size: 14px;
  font-weight: 700;
  white-space: nowrap;
  text-shadow: 0 1px 2px rgba(6, 45, 84, 0.35);
}

.cp-meta {
  min-width: 0;
  font-size: 12px;
  font-weight: 500;
  color: rgba(255, 255, 255, 0.95);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.cp-allergy {
  flex-shrink: 0;
  padding: 1px 6px;
  border-radius: 4px;
  background: #FDE8E8;
  color: #C81E1E;
  font-size: 11px;
  font-weight: 600;
}

.cp-close {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  border-radius: 4px;
  color: rgba(255, 255, 255, 0.85);
  background: transparent;
  cursor: pointer;
}

.cp-close:hover {
  background: rgba(255, 255, 255, 0.32);
  color: #fff;
}

/* ---------- 自助打卡胶囊按钮 ----------
   三态：未签到=绿色（亮、吸引点），已签到未签退=橙色（提醒该走了），
   已签退=半透明白（完成态，不可点）。胶囊形状与顶栏深色底形成对比。 */
.attendance-pill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 5px 12px;
  border-radius: 999px;
  font-size: 13px;
  font-weight: 600;
  color: #fff;
  cursor: pointer;
  user-select: none;
  transition: filter 0.15s ease, background 0.15s ease;
  box-shadow: 0 2px 6px rgba(6, 45, 84, 0.25);
}
.attendance-pill:hover {
  filter: brightness(1.08);
}
.attendance-pill.state-none {
  background: linear-gradient(135deg, #16a34a, #22c55e);
}
.attendance-pill.state-checkedIn {
  background: linear-gradient(135deg, #ea580c, #f97316);
}
.attendance-pill.state-checkedOut {
  background: rgba(255, 255, 255, 0.18);
  box-shadow: none;
}
.attendance-pill.state-checkedOut:hover {
  filter: brightness(1.15);
}
.attendance-meta {
  font-weight: 400;
  opacity: 0.92;
  font-variant-numeric: tabular-nums;
  margin-left: 2px;
}

/* ---------- 设备告警提示条 ----------
   靠顶、水平居中，多条向下堆叠；每条 5 秒自动消失，右上角 × 可手动移除（不等倒计时）。
   整条可点：cursor: pointer + hover 轻微上浮，点进去是监控大屏对应那块屏。 */
.iot-alarm-stack {
  position: fixed;
  top: 72px;
  left: 50%;
  z-index: 3000;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  width: min(460px, calc(100vw - 40px));
  /* 空白区不拦点击：提示条只在卡片本身上响应 */
  pointer-events: none;
  transform: translateX(-50%);
}

.iot-alarm-toast {
  position: relative;
  width: 100%;
  padding: 9px 36px 10px 12px;
  pointer-events: auto;
  border: 1px solid #e2e8f0;
  border-left-width: 3px;
  border-radius: 10px;
  background: #fff;
  box-shadow: 0 12px 32px rgba(15, 23, 42, 0.2);
  font-size: 12px;
  color: #334155;
  cursor: pointer;
  animation: iot-alarm-in 0.18s ease-out;
  transition: box-shadow 0.15s ease, transform 0.15s ease;
}

.iot-alarm-toast-close {
  position: absolute;
  top: 6px;
  right: 6px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  color: #94a3b8;
  cursor: pointer;
  background: transparent;
  border-radius: 5px;
  transition: background-color 0.15s ease, color 0.15s ease;
}

.iot-alarm-toast-close:hover {
  color: #0f172a;
  background: rgba(15, 23, 42, 0.08);
}

.iot-alarm-toast:hover {
  transform: translateY(-1px);
  box-shadow: 0 10px 28px rgba(15, 23, 42, 0.22);
}

.iot-alarm-toast.crit {
  border-left-color: #ef4444;
  background: #fff5f5;
}

.iot-alarm-toast.warn {
  border-left-color: #f59e0b;
  background: #fffbeb;
}

@keyframes iot-alarm-in {
  from {
    opacity: 0;
    transform: translateY(-6px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

.iot-alarm-toast-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
}

.iot-alarm-toast-head .title {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-weight: 600;
  color: #1e293b;
}

.iot-alarm-toast-head .title em {
  margin-left: 2px;
  font-style: normal;
  color: #dc2626;
  font-variant-numeric: tabular-nums;
}

.iot-alarm-toast-head .ts {
  flex-shrink: 0;
  color: #94a3b8;
  font-variant-numeric: tabular-nums;
}

.iot-alarm-toast-msg {
  margin-top: 2px;
  line-height: 1.5;
  color: #475569;
  word-break: break-all;
}
</style>
