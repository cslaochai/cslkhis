<template>
  <div class="w-full" data-testid="lead-board">
    <!-- 顶部条：手册口径说明 + 刷新。所有数字都从既有看板接口现算，本页不落库、不新增统计 -->
    <div class="mb-3 flex flex-wrap items-center gap-3 rounded-lg border border-slate-200 bg-white px-4 py-3 shadow-sm">
      <span class="font-medium text-slate-700">护士长手册</span>
      <el-tag v-if="deptName" class="!border-teal-200 !bg-teal-50 !text-teal-700" effect="plain" size="small">
        {{ deptName }}
      </el-tag>
      <span class="text-sm text-slate-500">{{ monthLabel }} · 本周 {{ weekStart }} 起</span>
      <el-button :loading="anyLoading" data-testid="lead-refresh" size="small" class="ml-auto" @click="loadAll">刷新</el-button>
    </div>

    <!-- 五张卡：病区运行 / 今日人力 / 质量指标 / 风险患者 / 器械包 -->
    <div class="grid grid-cols-1 gap-3 md:grid-cols-2 xl:grid-cols-5">
      <!-- 1. 病区运行：页内弹窗看明细，不直接跳床位中心（写操作才从弹窗里显式跳） -->
      <div class="cursor-pointer rounded-lg border border-slate-200 bg-white p-4 shadow-sm transition hover:border-teal-300"
           data-testid="lead-card-ward" @click="wardDialogVisible = true">
        <div class="flex items-start justify-between gap-2">
          <span class="text-sm text-slate-600">病区运行</span>
          <span class="text-xs text-slate-400">床位 {{ bed.totalBeds ?? '—' }}</span>
        </div>
        <p class="mt-2 flex items-baseline gap-1">
          <span class="text-3xl font-semibold text-slate-800" data-testid="lead-in-hospital">{{ bed.occupied ?? '—' }}</span>
          <span class="text-sm text-slate-500">在院</span>
          <span class="ml-auto text-sm text-teal-700">使用率 {{ usageText }}</span>
        </p>
        <p class="mt-1 text-xs text-slate-500">
          今日新入 {{ bed.newToday ?? '—' }} · 危重 {{ bed.criticalCount ?? '—' }}
          · 特级 {{ bed.levelSpecial ?? 0 }} / 一级 {{ bed.levelOne ?? 0 }}
        </p>
        <p class="mt-1 text-xs text-slate-400">空床 {{ bed.free ?? '—' }} · 锁定 {{ bed.locked ?? '—' }}</p>
      </div>

      <!-- 2. 今日人力 -->
      <div class="cursor-pointer rounded-lg border border-slate-200 bg-white p-4 shadow-sm transition hover:border-teal-300"
           data-testid="lead-card-staff" @click="go('/nurse-schedule')">
        <div class="flex items-start justify-between gap-2">
          <span class="text-sm text-slate-600">今日人力</span>
          <span class="text-xs text-slate-400">应配 {{ staff.required ?? '—' }}</span>
        </div>
        <p class="mt-2 flex items-baseline gap-1">
          <span class="text-3xl font-semibold text-slate-800" data-testid="lead-staff-today">{{ staff.today ?? '—' }}</span>
          <span class="text-sm text-slate-500">在岗</span>
          <span :class="staff.today == null ? 'text-slate-400' : staff.gap > 0 ? 'text-rose-600' : 'text-emerald-700'" class="ml-auto text-sm">
            {{ staff.today == null ? '今日未排班' : staff.gap > 0 ? `缺 ${staff.gap}` : '满岗' }}
          </span>
        </p>
        <p class="mt-1 text-xs text-slate-500">
          本周已发布 {{ staff.published ?? '—' }} 行 · 待审核 {{ staff.pending ?? '—' }} 行
        </p>
        <p class="mt-1 text-xs" :class="staff.warnCount > 0 ? 'text-rose-600' : 'text-slate-400'">
          人力/工时告警 {{ staff.warnCount }} 条
        </p>
      </div>

      <!-- 3. 质量指标：四条指标全来自护理质控月度台账，未重算显示「未重算」 -->
      <div class="cursor-pointer rounded-lg border border-slate-200 bg-white p-4 shadow-sm transition hover:border-teal-300"
           data-testid="lead-card-qc" @click="go('/nursing-qc')">
        <div class="flex items-start justify-between gap-2">
          <span class="text-sm text-slate-600">质量指标</span>
          <span class="text-xs text-slate-400">{{ monthLabel }}</span>
        </div>
        <ul class="mt-2 space-y-1">
          <li v-for="k in qcKpis" :key="k.indicatorCode" class="flex items-baseline justify-between gap-2 text-xs">
            <span class="truncate text-slate-500">{{ shortName(k.indicatorName) }}</span>
            <span :class="rateClass(k)" class="font-medium">
              {{ k.rateValue == null ? '未重算' : `${fmt(k.rateValue)}${k.unit || ''}` }}
            </span>
          </li>
          <li v-if="!qcKpis.length" class="text-xs text-slate-400">本月未生成台账</li>
        </ul>
        <p v-if="qcKpis.length && qcPendingAll" class="mt-2 text-xs text-amber-600">
          {{ qcKpis.length }} 项都还没重算，去「护理质控」点台账重算
        </p>
      </div>

      <!-- 4. 风险患者 -->
      <div class="cursor-pointer rounded-lg border border-slate-200 bg-white p-4 shadow-sm transition hover:border-teal-300"
           data-testid="lead-card-risk" @click="go('/vte-prevent')">
        <div class="flex items-start justify-between gap-2">
          <span class="text-sm text-slate-600">风险患者</span>
          <span class="text-xs text-slate-400">漏评 {{ vte.missedAssessCount ?? '—' }}</span>
        </div>
        <p class="mt-2 flex items-baseline gap-1">
          <span class="text-3xl font-semibold text-slate-800"
                data-testid="lead-high-risk">{{ vte.inHospitalHighRiskCount ?? '—' }}</span>
          <span class="text-sm text-slate-500">VTE 高危</span>
          <span :class="Number(vte.highRiskPendingCount) > 0 ? 'text-rose-600' : 'text-emerald-700'" class="ml-auto text-sm">
            未落实 {{ vte.highRiskPendingCount ?? 0 }}
          </span>
        </p>
        <p class="mt-1 text-xs text-slate-500">
          在院 {{ vte.inHospitalCount ?? '—' }} · 已评估 {{ vte.inHospitalAssessedCount ?? '—' }}
        </p>
        <p class="mt-1 text-xs text-slate-400">
          本月新发 VTE {{ vte.monthVteEventCount ?? 0 }} · 预防相关出血 {{ vte.monthBleedCount ?? 0 }}
        </p>
      </div>

      <!-- 5. 器械包 -->
      <div class="cursor-pointer rounded-lg border border-slate-200 bg-white p-4 shadow-sm transition hover:border-teal-300"
           data-testid="lead-card-cssd" @click="go('/nurse')">
        <div class="flex items-start justify-between gap-2">
          <span class="text-sm text-slate-600">器械包</span>
          <span class="text-xs text-slate-400">待回收 {{ cssd.pending }}</span>
        </div>
        <p class="mt-2 flex items-baseline gap-1">
          <span class="text-3xl font-semibold text-slate-800"
                data-testid="lead-cssd-inflight">{{ cssd.inflight ?? '—' }}</span>
          <span class="text-sm text-slate-500">在制</span>
          <span :class="cssd.waitSign > 0 ? 'text-amber-600' : 'text-slate-400'" class="ml-auto text-sm">
            待签收 {{ cssd.waitSign }}
          </span>
        </p>
        <p class="mt-1 text-xs text-slate-500">本科室共 {{ cssd.total ?? '—' }} 个包</p>
        <p class="mt-1 text-xs text-slate-400">在制 = 已回收～已发放（1~5）</p>
      </div>
    </div>

    <!-- 两张名单：高危患者、在途器械包 -->
    <div class="mt-3 grid grid-cols-1 gap-3 2xl:grid-cols-2">
      <div class="rounded-lg border border-slate-200 bg-white shadow-sm">
        <div class="flex items-center gap-3 border-b border-slate-100 px-4 py-2.5">
          <span class="font-medium text-slate-700">高危患者</span>
          <span class="text-xs text-slate-400">未落实措施的排前面</span>
          <el-button class="ml-auto" data-testid="lead-risk-more" link size="small" type="primary"
                     @click="go('/vte-prevent')">全部</el-button>
        </div>
        <el-table v-loading="loading.risk" :data="riskRows" size="small">
          <el-table-column label="床号" prop="bedNo" width="80"/>
          <el-table-column label="患者" prop="patientName" min-width="90"/>
          <el-table-column label="风险" width="110">
            <template #default="{row}">
              <el-tag :type="riskTagType(row.riskLevel)" effect="plain" size="small">
                {{ row.riskLevelText || '未评估' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="Caprini" prop="capriniScore" width="80"/>
          <el-table-column label="措施" width="86">
            <template #default="{row}">{{ row.doneCount ?? 0 }}/{{ row.recommendCount ?? 0 }}</template>
          </el-table-column>
          <el-table-column label="评估护士" min-width="100">
            <template #default="{row}">{{ row.assessNurseName || '—' }}</template>
          </el-table-column>
        </el-table>
      </div>

      <div class="rounded-lg border border-slate-200 bg-white shadow-sm">
        <div class="flex items-center gap-3 border-b border-slate-100 px-4 py-2.5">
          <span class="font-medium text-slate-700">本科室器械包在途</span>
          <el-button class="ml-auto" data-testid="lead-cssd-more" link size="small" type="primary"
                     @click="go('/nurse')">去工作区</el-button>
        </div>
        <el-table v-loading="loading.cssd" :data="cssdRows" size="small">
          <el-table-column label="包号" prop="packNo" min-width="150"/>
          <el-table-column label="包名" prop="packName" min-width="130"/>
          <el-table-column label="状态" width="100">
            <template #default="{row}">
              <el-tag :type="cssdTagType(row.status)" effect="plain" size="small">
                {{ row.statusText || `状态 ${row.status}` }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="申请/登记" min-width="100">
            <template #default="{row}">{{ row.applyBy || row.createBy || '—' }}</template>
          </el-table-column>
          <el-table-column label="最近节点" min-width="150">
            <template #default="{row}">{{ fmtTime(row.lastNodeTime || row.createTime) }}</template>
          </el-table-column>
        </el-table>
      </div>
    </div>

    <!-- 病区运行明细弹窗（替代原卡片直接跳床位中心路由） -->
    <WardRunDialog v-model="wardDialogVisible"/>
  </div>
</template>

<script setup>
/**
 * 护士长手册（护理管理 → 护士长手册）
 *
 * 为什么要这一页：厂商（卫宁/东华）给护士长的入口都是「病区级管理视角」——
 * 人在哪、床位怎么用、质量掉没掉、高危患者落实没落实、器械包转到哪一步。
 * 这些散在床位管理/护理排班/护理质控/VTE 防控/消毒供应五个页里，护士长每天要点五遍。
 * 本页只做聚合与跳转，**不新增任何统计口径**：
 *   - 床位/在院/使用率 → /patient/inpatient/bedMap 的 summary（服务端按岗位科室收口）
 *   - 今日在岗/应配/告警 → /nursing/schedule/weekMatrix 的 staffing + publishSummary + warnings
 *   - 四条质量指标 → /nursing/qc/monthMetrics（未重算显示「未重算」，不编 0）
 *   - VTE 高危/未落实/漏评 → /patient/inpatient/vte/overview
 *   - 器械包在途 → /cssd/pack/myListPage（按岗位科室收口）
 * 每块独立 catch：一个接口抖动不能让整页空白，失败就留「—」并 console.error。
 */
import {computed, onMounted, reactive, ref} from 'vue'
import {useRouter} from 'vue-router'
import {ElMessage} from 'element-plus'
import {getBedMap} from '@/api/inpatient'
import {getNurseWeekMatrix} from '@/api/nurseSchedule'
import {getQcMonthMetrics} from '@/api/nursingQc'
import {getVteOverview, listVteRiskPage} from '@/api/vte'
import {cssdMyListPage} from '@/api/cssd'
import {fmtISO} from '@/lib/scheduleDate'
import {DEFAULT_PAGE_SIZE} from '@/lib/pagination'
import WardRunDialog from './WardRunDialog.vue'

const router = useRouter()

// 病区运行弹窗
const wardDialogVisible = ref(false)

const deptName = ref('')
const loading = reactive({bed: false, staff: false, qc: false, risk: false, cssd: false})
const bed = reactive({totalBeds: null, occupied: null, free: null, locked: null, usageRate: null, newToday: null, criticalCount: null, levelSpecial: null, levelOne: null})
const staff = reactive({today: null, required: null, gap: 0, published: null, pending: null, warnCount: 0})
const vte = reactive({})
const cssd = reactive({total: null, inflight: null, pending: 0, waitSign: 0})
const qcKpis = ref([])
const qcPendingAll = computed(() => qcKpis.value.length > 0 && qcKpis.value.every((k) => k.rateValue == null))
const riskRows = ref([])
const cssdRows = ref([])

const anyLoading = computed(() => Object.values(loading).some(Boolean))

// 本周周一（本地拼串，别用 toISOString：北京时间 0~8 点会取到昨天）
const today = fmtISO(new Date())
const weekStart = (() => {
  const d = new Date()
  const day = d.getDay() || 7
  d.setDate(d.getDate() - (day - 1))
  return fmtISO(d)
})()
const monthKey = today.slice(0, 7)
const monthLabel = `${monthKey.slice(0, 4)}-${monthKey.slice(5, 7)}`

const usageText = ref('—')
const fmt = (v) => (v == null ? '—' : Number(v).toFixed(1).replace(/\.0$/, ''))
const fmtTime = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '—')
// 指标名太长（如「基础护理合格率」），卡里只留主语
const shortName = (name) => (name || '').replace(/合格率|发生率|率$/, '')

const rateClass = (k) => {
  if (k.rateValue == null) return 'text-slate-400'
  if (k.targetValue == null) return 'text-slate-700'
  const reached = Number(k.higherIsBetter)
      ? Number(k.rateValue) >= Number(k.targetValue)
      : Number(k.rateValue) <= Number(k.targetValue)
  return reached ? 'text-emerald-700' : 'text-rose-600'
}

const riskTagType = (level) => (Number(level) >= 3 ? 'danger' : Number(level) === 2 ? 'warning' : 'info')
const cssdTagType = (status) => {
  const s = Number(status)
  if (s === 0 || s === 6) return 'warning'
  if (s === 7) return 'success'
  if (s === 2 || s === 4) return 'primary'
  return 'info'
}

const go = (path) => router.push(path)

async function loadBed() {
  loading.bed = true
  try {
    const res = await getBedMap({})
    const data = res?.data || {}
    const s = data.summary || {}
    Object.assign(bed, s)
    deptName.value = data.deptName || ''
    usageText.value = s.usageRate == null ? '—' : `${fmt(s.usageRate)}%`
    return data.wardOptions || []
  } catch (e) {
    console.error('护士长手册-床位图取数失败', e)
    return []
  } finally {
    loading.bed = false
  }
}

// 单个病区的今日人力汇总；各病区互不依赖，由 loadStaff 并发拉取，
// 不再 for 循环串行 await（N 个病区 = N 倍接口耗时叠加）。
async function fetchWardStaff(w) {
  const part = {today: 0, required: 0, published: 0, pending: 0, warnCount: 0, hasCellsToday: false}
  const res = await getNurseWeekMatrix({unitType: 1, wardId: String(w.wardId), weekStart})
  const m = res?.data || {}
  // 今天有没有排班格子，决定「没排」还是「排了但 0 人」——两者不能都显示 0
  if ((m.cells || []).some((c) => c.scheduleDate === today)) part.hasCellsToday = true
  // 病区合计行优先（后端按「在岗=WORK 的格子」逐日汇总）；没有合计行才退到按班次累加，并且排除休息班
  const rowsToday = (m.staffing || []).filter((row) => row.scheduleDate === today)
  const wardRow = rowsToday.find((row) => row.shiftName === '病区合计')
  if (wardRow) {
    part.today += Number(wardRow.staffCount) || 0
    part.required += Number(wardRow.minStaff) || 0
  } else {
    const shifts = new Map((m.shifts || []).map((s) => [String(s.shiftId), s]))
    rowsToday.forEach((row) => {
      const shift = shifts.get(String(row.shiftId))
      if (shift && /休/.test(shift.shiftName || '')) return
      part.today += Number(row.staffCount) || 0
      part.required += Number(row.minStaff) || 0
    })
  }
  part.published += Number(m.publishSummary?.published) || 0
  part.pending += Number(m.publishSummary?.pending) || 0
  part.warnCount += (m.warnings || []).filter((x) => Number(x.level) === 1 && x.scheduleDate === today).length
  return part
}

async function loadStaff(wardOptions) {
  loading.staff = true
  try {
    const wards = (wardOptions || []).filter((w) => w.wardId)
    if (!wards.length) return
    // 单个病区失败不拖垮其他病区：allSettled 后只汇总成功的部分
    const results = await Promise.allSettled(wards.map((w) => fetchWardStaff(w)))
    const parts = results
        .filter((r) => r.status === 'fulfilled')
        .map((r) => r.value)
    staff.today = parts.reduce((sum, p) => sum + p.today, 0)
    staff.required = parts.reduce((sum, p) => sum + p.required, 0)
    staff.published = parts.reduce((sum, p) => sum + p.published, 0)
    staff.pending = parts.reduce((sum, p) => sum + p.pending, 0)
    staff.warnCount = parts.reduce((sum, p) => sum + p.warnCount, 0)
    staff.gap = Math.max(0, (staff.required || 0) - (staff.today || 0))
    // 所有病区今天都没有排班格子：在岗留「—」并标「今日未排班」，但应配人数照常显示（该配几个人是真口径）
    if (!parts.some((p) => p.hasCellsToday)) {
      staff.today = null
      staff.gap = 0
    }
  } catch (e) {
    console.error('护士长手册-排班周矩阵取数失败', e)
  } finally {
    loading.staff = false
  }
}

async function loadQc() {
  loading.qc = true
  try {
    const res = await getQcMonthMetrics({statMonth: monthKey})
    qcKpis.value = res?.data || []
  } catch (e) {
    console.error('护士长手册-质控月度指标取数失败', e)
  } finally {
    loading.qc = false
  }
}

async function loadRisk() {
  loading.risk = true
  try {
    const overview = await getVteOverview()
    Object.assign(vte, overview?.data || {})
    const page = await listVteRiskPage({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, onlyHighRisk: true})
    const rows = page?.data?.records || page?.data?.list || []
    // 未落实措施的排前面：doneCount < recommendCount
    riskRows.value = rows.slice().sort((a, b) => {
      const da = Number(a.doneCount) < Number(a.recommendCount) ? 0 : 1
      const db = Number(b.doneCount) < Number(b.recommendCount) ? 0 : 1
      return da - db || Number(b.capriniScore) - Number(a.capriniScore)
    }).slice(0, 6)
  } catch (e) {
    console.error('护士长手册-VTE 看板取数失败', e)
  } finally {
    loading.risk = false
  }
}

async function loadCssd() {
  loading.cssd = true
  try {
    const res = await cssdMyListPage({pageNum: 1, pageSize: 100})
    const data = res?.data || {}
    const rows = data.records || data.list || []
    cssd.total = Number(data.total) || rows.length
    cssd.pending = rows.filter((r) => Number(r.status) === 0).length
    cssd.waitSign = rows.filter((r) => Number(r.status) === 6).length
    cssd.inflight = rows.filter((r) => Number(r.status) >= 1 && Number(r.status) <= 5).length
    cssdRows.value = rows.filter((r) => Number(r.status) >= 0 && Number(r.status) <= 6).slice(0, 6)
  } catch (e) {
    console.error('护士长手册-器械包列表取数失败', e)
  } finally {
    loading.cssd = false
  }
}

const loadAll = async () => {
  const wardOptions = await loadBed()
  await Promise.allSettled([loadStaff(wardOptions), loadQc(), loadRisk(), loadCssd()])
  if (!deptName.value) ElMessage.warning('当前岗位没有科室归属，床位/器械包可能按全院口径显示')
}

onMounted(loadAll)
</script>
