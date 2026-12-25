<template>
  <div class="space-y-4">
    <!-- 查询条：只有日期，人由后端按登录人自匹配 -->
    <div class="flex flex-wrap items-center gap-3 rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
      <el-date-picker
          v-model="day"
          :clearable="false"
          class="!w-40"
          placeholder="日期"
          type="date"
          value-format="YYYY-MM-DD"
          @change="load"
      />
      <span class="text-xs text-slate-500">共 {{ rows.length }} 台</span>
      <span class="text-xs text-slate-400">五类身份自动匹配</span>
      <div class="ml-auto">
        <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
      </div>
    </div>

    <el-empty v-if="!loading && rows.length === 0" description="这一天没有我的台次"/>

    <div v-loading="loading" class="space-y-3">
      <div
          v-for="c in rows"
          :key="c.id"
          class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm"
      >
        <!-- 第一行：时间 · 手术间 · 我的身份 · 状态 -->
        <div class="flex flex-wrap items-center gap-x-4 gap-y-2">
          <span class="text-base font-semibold text-slate-900">{{ c.plannedTimeText || '未排时段' }}</span>
          <span class="text-sm text-slate-600">{{ c.operationRoom || '未定手术间' }}</span>
          <el-tag v-for="r in c.myRoles || []" :key="r" :type="r === '主刀' ? 'primary' : 'info'" effect="light" size="small">
            {{ r }}
          </el-tag>
          <el-tag :type="statusType(c.operationStatus)" effect="plain" size="small">{{ c.operationStatusText }}</el-tag>
          <span v-if="c.operationStartTime" class="text-xs font-medium text-emerald-600">
            已开台 {{ hm(c.operationStartTime) }}
          </span>
          <span class="ml-auto font-mono text-[11px] text-slate-400">{{ c.applyNo }}</span>
        </div>

        <!-- 第二行：患者 -->
        <div class="mt-2 text-sm text-slate-700">
          {{ c.patientName || '—' }}
          <span class="text-slate-500">{{ c.genderText }}{{ c.age == null ? '' : ' ' + c.age + '岁' }}</span>
          <span v-if="c.applyWardName || c.applyBedNo" class="text-slate-500">
            · {{ c.applyWardName }}{{ c.applyBedNo ? ' ' + c.applyBedNo : '' }}
          </span>
          <span v-if="c.admissionNo" class="text-slate-400"> · 住院号 {{ c.admissionNo }}</span>
        </div>

        <!-- 第三行：术式 -->
        <div class="mt-1 text-sm text-slate-700">
          {{ c.plannedOperationName || '—' }}
          <span v-if="c.operationLevelText" class="text-slate-500">· {{ c.operationLevelText }}</span>
          <span v-if="c.anesthesiaTypeText" class="text-slate-500">· {{ c.anesthesiaTypeText }}</span>
        </div>

        <!-- 第四行：团队 -->
        <div class="mt-1 text-xs text-slate-500">
          主刀 {{ c.surgeonName || '—' }}
          <span v-if="c.assistantName"> · 助手 {{ c.assistantName }}</span>
          <span v-if="c.anesthetistName"> · 麻醉 {{ c.anesthetistName }}</span>
          <span> · 巡 {{ c.circulatingNurseName || '未定' }}</span>
          <span> · 洗 {{ c.scrubNurseName || '未定' }}</span>
        </div>

        <!-- 第五行：接台（上下两台各一行，不挤成一句话） -->
        <div
            v-if="c.prevHandoverText || c.nextHandoverText"
            class="mt-2 space-y-0.5 border-t border-slate-100 pt-2 text-xs text-slate-600"
        >
          <div v-if="c.prevHandoverText">{{ c.prevHandoverText }}</div>
          <div v-if="c.nextHandoverText">{{ c.nextHandoverText }}</div>
        </div>

        <!-- 第六行：术前核对只给「已核几项」，逐项清单在核对弹框里 -->
        <div v-if="checkedCount(c) !== null" class="mt-1 text-xs"
             :class="checkedCount(c) === 0 ? 'text-amber-600' : 'text-slate-500'">
          术前核对：{{ checkedCount(c) === 0 ? '未核' : '已核 ' + checkedCount(c) + ' 项' }}
        </div>

        <!-- 操作行：按台次状态 + 权限收口，与手术排期同一套口径；0 个动作时整行不渲染 -->
        <div v-if="cardActions(c).length" class="mt-3 flex justify-end border-t border-slate-100 pt-2">
          <OpCell :actions="cardActions(c)"/>
        </div>
      </div>
    </div>

    <!-- 术中动作弹框：全部按当前台次行驱动，提交成功后刷新当天列表 -->
    <SurgeryDetail v-model="detailVisible" :id="activeId" :row="activeRow"/>
    <SurgeryPreopCheck v-model="checkVisible" :row="activeRow" @saved="load"/>
    <SurgerySafetyCheck
        v-model="safetyVisible"
        :row="activeRow"
        :surgeons="surgeonOptions"
        :anesthetists="anesthetistOptions"
        :nurses="nurseOptions"
        @saved="load"
    />
    <OperationCountDialog v-model="countVisible" :apply="activeRow" @saved="load"/>
    <SurgeryFinish v-model="finishVisible" :row="activeRow" @saved="load"/>
  </div>
</template>

<script setup>
import {onMounted, ref} from 'vue'
import {ElMessage, ElMessageBox} from 'element-plus'
import {CircleCheck, List, Plus, Refresh, View, VideoPlay} from '@element-plus/icons-vue'
import {getMyOperationCases, startOperation} from '@/api/inpatientOperation'
import {getEmployeeList} from '@/api/system'
import {hasAnyPerm, hasPerm} from '@/lib/perm'
import {
  OPERATION_ANESTHETIST_ROLE_CODE,
  OPERATION_SURGEON_STAFF_TYPE,
  OPERATION_THEATRE_NURSE_ROLE_CODE,
} from '@/lib/operationSchedule'
import OpCell from '@/components/his/OpCell.vue'
import SurgeryDetail from './SurgeryDetail.vue'
import SurgeryPreopCheck from './SurgeryPreopCheck.vue'
import SurgerySafetyCheck from './SurgerySafetyCheck.vue'
import OperationCountDialog from './OperationCountDialog.vue'
import SurgeryFinish from './SurgeryFinish.vue'

// 本机日期（不用 toISOString，那是 UTC，东八区 0-8 点会差一天）
function today() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

const day = ref(today())
const rows = ref([])
const loading = ref(false)

// 三方核查签名候选（仅在当前人有核查权限时加载，避免无关岗位拉全院员工）
const surgeonOptions = ref([])
const anesthetistOptions = ref([])
const nurseOptions = ref([])

function statusType(code) {
  if (code === 3) return 'success'
  if (code === 4) return 'info'
  if (code === 2) return 'primary'
  return 'warning'
}

// 后端时间可能是 "yyyy-MM-dd HH:mm:ss" 或 ISO T 形式，卡片只取时分
function hm(v) {
  if (!v) return ''
  return String(v).replace('T', ' ').slice(11, 16)
}

// preop_check_items 是逗号分隔的核对项码值；空 = 还没核，返回 null 让整行不渲染
function checkedCount(c) {
  const raw = (c.preopCheckItems || '').trim()
  if (!raw) return null
  return raw.split(',').filter(s => s.trim()).length
}

async function load() {
  loading.value = true
  try {
    const res = await getMyOperationCases(day.value)
    rows.value = res.data || []
  } catch (error) {
    // 错误已由全局拦截器统一提示
    console.error('加载我的台次失败:', error)
    rows.value = []
  } finally {
    loading.value = false
  }
}

async function loadSignCandidates() {
  if (!hasAnyPerm(['ipd:surgery:preopCheck', 'ipd:anesthesia:edit'])) return
  try {
    const [surgeonRes, anesthRes, nurseRes] = await Promise.all([
      getEmployeeList({staffType: OPERATION_SURGEON_STAFF_TYPE, status: 1}),
      getEmployeeList({roleCode: OPERATION_ANESTHETIST_ROLE_CODE}),
      getEmployeeList({roleCode: OPERATION_THEATRE_NURSE_ROLE_CODE}),
    ])
    surgeonOptions.value = surgeonRes.data || []
    anesthetistOptions.value = anesthRes.data || []
    nurseOptions.value = nurseRes.data || []
  } catch (error) {
    console.error('加载三方核查人员候选失败:', error)
  }
}

// ---------------- 弹框编排：五个人口共用一个当前台次行，各自显隐 ----------------
const activeRow = ref(null)
const activeId = ref('')
const detailVisible = ref(false)
const checkVisible = ref(false)
const safetyVisible = ref(false)
const countVisible = ref(false)
const finishVisible = ref(false)

function openWith(c, visibleRef) {
  activeRow.value = c
  activeId.value = String(c.id)
  visibleRef.value = true
}

const openDetail = (c) => openWith(c, detailVisible)
const openPreopCheck = (c) => openWith(c, checkVisible)
const openSafety = (c) => openWith(c, safetyVisible)
const openCount = (c) => openWith(c, countVisible)
const openFinish = (c) => openWith(c, finishVisible)

const handleStart = async (c) => {
  try {
    await ElMessageBox.confirm(
        `确认 ${c.patientName || ''} 这台已开始？将登记实际开台时间（${c.plannedTimeText || ''}）。`,
        '开台确认',
        {confirmButtonText: '确认开台', cancelButtonText: '取消', type: 'info'},
    )
  } catch (action) {
    if (action === 'cancel' || action === 'close') return
    throw action
  }
  try {
    await startOperation({applyId: c.id})
    ElMessage.success('已登记开台时间')
    await load()
  } catch (error) {
    // 业务错误（未核对/已取消/并发变化）由全局拦截器提示；这里只留排查日志
    console.error('开台失败:', error)
  }
}

// 与手术排期 opActions 同口径：只读详情在前，术中动作按状态机 can 标志 + 权限码收口。
// 三方核查/器械清点在「已排期、已核对」两态可进（弹框内部再按轮次/清点阶段控制提交）。
// can 标志以后端为准；仅当连到尚未返回该字段的旧实例（后端滚动重启间隙）时按状态粗兜底，
// 阶段未定版/重复开台等细校验仍由后端写接口拦截，兜底不会放行非法写入。
const canDo = (c, key) => {
  if (c[key] === true) return true
  if (c[key] === false) return false
  const status = Number(c.operationStatus)
  if (key === 'canPreopCheck') return status === 1
  if (key === 'canStart' || key === 'canFinish') return status === 2
  return false
}

const cardActions = (c) => {
  const inOperation = c.operationStatus === 1 || c.operationStatus === 2
  return [
    {label: '详情', icon: View, show: hasPerm('ipd:surgery:detail'), on: () => openDetail(c)},
    {
      label: '术前核对', icon: CircleCheck, type: 'primary',
      show: canDo(c, 'canPreopCheck') && hasPerm('ipd:surgery:preopCheck'),
      on: () => openPreopCheck(c),
    },
    {
      label: '开台', icon: VideoPlay, type: 'primary',
      show: canDo(c, 'canStart') && hasPerm('ipd:surgery:start'),
      on: () => handleStart(c),
    },
    {
      label: '三方核查', icon: CircleCheck,
      show: inOperation && hasAnyPerm(['ipd:surgery:preopCheck', 'ipd:anesthesia:edit']),
      on: () => openSafety(c),
    },
    {
      label: '器械清点', icon: List,
      show: inOperation && Number(c.operationLevel || 1) >= 2 && hasPerm('ipd:operationCount:list'),
      on: () => openCount(c),
    },
    {
      label: '登记完成', icon: Plus, type: 'success',
      show: canDo(c, 'canFinish') && hasPerm('ipd:surgery:finish'),
      on: () => openFinish(c),
    },
  ]
}

onMounted(() => {
  load()
  loadSignCandidates()
})
</script>
