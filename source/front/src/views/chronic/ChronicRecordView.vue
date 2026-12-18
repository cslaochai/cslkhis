<template>
  <div class="chronic-record-view" data-testid="chronic-record-view">
    <!-- 运营统计：把「有多少人认定、多少快到期、长处方开了多少」摆在一屏，公卫岗不用自己数 -->
    <el-card class="mb-3" data-testid="chronic-stats" shadow="never">
      <div class="grid grid-cols-3 gap-y-3 md:grid-cols-6">
        <div v-for="item in statItems" :key="item.label" class="px-3">
          <p class="text-xs text-slate-500">{{ item.label }}</p>
          <p class="mt-1 text-lg font-semibold" :class="item.valueClass || 'text-slate-800'"
             :data-testid="`chronic-stat-${item.key}`">
            {{ item.value }}<span v-if="item.unit" class="ml-1 text-xs font-normal text-slate-400">{{ item.unit }}</span>
          </p>
        </div>
      </div>
      <p v-if="stats.topDiseases.length" class="mt-3 border-t border-slate-100 pt-2 text-xs text-slate-500">
        近 180 天长处方病种：
        <span v-for="(d, i) in stats.topDiseases" :key="`${d.diseaseCode}-${i}`" class="mr-3">
          {{ d.diseaseName || d.diseaseCode }} <b class="text-slate-700">{{ d.count }}</b>
        </span>
      </p>
    </el-card>

    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <div class="flex items-start justify-between gap-4">
        <el-form :model="query" inline @submit.prevent>
          <el-form-item label="患者姓名">
            <el-input v-model="query.patientName" clearable data-testid="chronic-filter-name" placeholder="患者姓名"
                      style="width:140px" @keyup.enter="query.pageNum = 1; loadRows()"/>
          </el-form-item>
          <el-form-item label="档案编号">
            <el-input v-model="query.recordNo" clearable data-testid="chronic-filter-no" placeholder="档案编号"
                      style="width:150px"/>
          </el-form-item>
          <el-form-item label="慢病名称">
            <el-input v-model="query.diseaseKeyword" clearable data-testid="chronic-filter-disease" placeholder="慢病名称 / ICD-10"
                      style="width:170px"/>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="query.confirmStatus" clearable data-testid="chronic-filter-status" placeholder="全部状态"
                       style="width:120px">
              <el-option v-for="d in confirmStatusDict" :key="d.dictValue" :label="d.dictLabel"
                         :value="Number(d.dictValue)"/>
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button :icon="Search" data-testid="chronic-search-btn" type="primary"
                       @click="query.pageNum = 1; loadRows()">查询
            </el-button>
            <el-button :icon="Refresh" data-testid="chronic-reset-btn" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>
        <!-- 主操作区：新增/批量等动作统一靠右，与查询条件视觉分离 -->
        <div class="flex shrink-0 items-start gap-3">
          <span class="muted">本页有效档案 {{ activeInPage }} 条<template v-if="expiringInPage > 0"> · 30 天内到期 {{ expiringInPage }} 条</template></span>
          <!-- 常规建档在医生站/急诊站结诊就地完成；这里是补录（外院已确诊、历史病人入组）与复审 -->
          <el-tooltip content="常规路径：医生站/急诊站诊断命中慢病病种时点「去建档认定」就地完成；此处用于补录与复审" placement="bottom">
            <el-button v-perm="'opd:chronicRecord:add'" :icon="Plus" data-testid="chronic-create-btn" plain
                       @click="onCreate">补录建档
            </el-button>
          </el-tooltip>
        </div>
      </div>
    </el-card>

    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="rows" :height="tableMaxHeight" data-testid="chronic-table" stripe>
        <el-table-column label="档案编号" prop="recordNo" width="180"/>
        <el-table-column label="患者" prop="patientName" width="100"/>
        <el-table-column label="患者号" prop="patientNo" width="120"/>
        <el-table-column label="慢病名称" min-width="160" prop="diseaseName" show-overflow-tooltip/>
        <el-table-column label="ICD-10" prop="diseaseCode" width="90"/>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :data-testid="`chronic-status-${row.recordNo}`" :type="statusTagType(row.confirmStatus)"
                    size="small">
              {{ statusText(row.confirmStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="认定医生" prop="doctorName" width="100"/>
        <el-table-column label="认定科室" prop="deptName" show-overflow-tooltip width="130"/>
        <el-table-column label="认定时间" width="150">
          <template #default="{ row }">{{ fmtTime(row.confirmTime) }}</template>
        </el-table-column>
        <el-table-column label="有效期至" width="170">
          <template #default="{ row }">
            <span v-if="!row.validTo" class="muted">不限期</span>
            <template v-else>
              <span :class="expiryClass(row)">{{ row.validTo }}</span>
              <el-tag v-if="expiryTag(row)" :type="expiryTag(row).type" class="ml-1" size="small">
                {{ expiryTag(row).text }}
              </el-tag>
            </template>
          </template>
        </el-table-column>
        <el-table-column label="医保备案" width="120">
          <template #default="{ row }">
            <el-tooltip :content="ybTip(row)" placement="top">
              <el-tag :data-testid="`chronic-yb-${row.recordNo}`" :type="ybTag(row).type" size="small">
                {{ ybTag(row).text }}
              </el-tag>
            </el-tooltip>
          </template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="130">
          <template #default="{ row }">
            <el-button v-if="Number(row.confirmStatus) === 1" v-perm="'opd:chronicRecord:add'"
                       :data-testid="`chronic-review-${row.recordNo}`" :icon="RefreshRight" link type="primary"
                       @click.stop="doReview(row)">复审</el-button>
            <el-button v-if="Number(row.confirmStatus) === 1" v-perm="'opd:chronicRecord:cancel'" :data-testid="`chronic-cancel-${row.recordNo}`" :icon="CircleClose"
                       link
                       type="danger" @click.stop="doCancel(row)">作废
            </el-button>
            <span v-if="Number(row.confirmStatus) !== 1" class="muted">—</span>
          </template>
        </el-table-column>
        <template #empty><span class="muted">还没有慢病档案 —— 建档即认定，没有有效档案的患者开不出长处方</span>
        </template>
      </el-table>
      <div ref="footerRef" class="list-footer flex items-center justify-end">
        <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :page-sizes="PAGE_SIZES"
                       :total="total" data-testid="chronic-pagination"
                       layout="total, sizes, prev, pager, next" @current-change="loadRows"
                       @size-change="query.pageNum = 1; loadRows()"/>
      </div>
    </el-card>

    <!-- 建档（表单与提交已拆至 ChronicRecordAdd.vue） -->
    <ChronicRecordAdd v-model="openVisible" @saved="onSaved"/>
  </div>
</template>

<script setup>
/**
 * 慢病档案与长处方台账（菜单 208 / 路由 /chronic-record）
 *
 * 定位：**台账 + 复审**，不是建档的唯一入口。建档主路径在医生站/急诊站结诊
 * （诊断命中慢病病种且无有效档案时弹 ChronicRecordAdd），本页的「补录建档」只服务
 * 外院已确诊入组、历史病人补录这类场景。所以这个菜单的使用者是：
 *  - 认定医生：收「慢病档案到期复审」待办后进来复审续期（待办深链按档案编号预筛到这一行）；
 *  - 公卫医师（role 22）：看在管台账、到期与长处方统计，催各科复审；
 *  - 管理员：核对医保备案状态与档案口径。
 *
 * 口径（服务端为准，前端不自判）：
 *  - 建档即认定：保存就是 confirmStatus=1，认定医生=当前登录医生、科室=当前科室。
 *  - 同患者同一慢病编码只允许一条有效档案 —— 重复建档会被服务端拒绝，前端不拦、不静默。
 *  - 作废是单向的（已认定→已取消），作废后长处方资格立即失效；要恢复只能重新建档。
 *  - 慢病字典 his_chronic_disease 的 dict_value 就是 ICD-10 编码，选中即回填 code+name。
 */
import {computed, onMounted, reactive, ref} from 'vue'
import {useRoute} from 'vue-router'
import {ElMessage, ElMessageBox} from 'element-plus'
import {CircleClose, Plus, Refresh, RefreshRight, Search} from '@element-plus/icons-vue'
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination'
import {getDictDataMapList} from '@/api/system'
import {DICT_TYPE} from '@/lib/dict-cache'
import {dictLabelText} from '@/lib/utils'
import {cancelChronicRecord, getChronicRecordList, getChronicStatistics, reviewChronicRecord} from '@/api/chronic'
import {useTableMaxHeight} from '@/lib/useTableMaxHeight'
import ChronicRecordAdd from './ChronicRecordAdd.vue'

const fmtTime = (t) => (t ? String(t).replace('T', ' ').slice(0, 16) : '')
const route = useRoute()

// ---------------- 字典（建档病种字典已随弹框拆到 ChronicRecordAdd.vue 自加载） ----------------
const confirmStatusDict = ref([])
const loadDicts = async () => {
  try {
    const res = await getDictDataMapList(DICT_TYPE.CHRONIC_CONFIRM_STATUS)
    const d = res?.data || {}
    confirmStatusDict.value = d[DICT_TYPE.CHRONIC_CONFIRM_STATUS] || []
  } catch (e) {
    console.error('加载慢病字典失败', e)
  }
}
const statusText = (v) => dictLabelText(confirmStatusDict.value, v)
const statusTagType = (v) => ({0: 'info', 1: 'success', 2: 'info'}[v] || 'info')

// ---------------- 列表（条件下推后端，禁止前端切片） ----------------
const loading = ref(false)
const rows = ref([])
const total = ref(0)
const query = reactive({
  pageNum: 1, pageSize: DEFAULT_PAGE_SIZE,
  patientId: null, patientName: '', recordNo: '', diseaseKeyword: '', confirmStatus: null,
})
// 两卡式列表页：表格只设最大高度，超高内部滚动（口径参照 views/system/user/UserView.vue）
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight()
const loadRows = async () => {
  loading.value = true
  try {
    const res = await getChronicRecordList({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      patientId: query.patientId || undefined,
      patientName: query.patientName?.trim() || undefined,
      recordNo: query.recordNo?.trim() || undefined,
      diseaseKeyword: query.diseaseKeyword?.trim() || undefined,
      confirmStatus: query.confirmStatus === null || query.confirmStatus === '' ? undefined : Number(query.confirmStatus),
    })
    if (res.code === 200) {
      rows.value = res.data?.records || [];
      total.value = res.data?.total || 0
    } 
  } catch (e) {
    console.error(e);
    
  } finally {
    loading.value = false
  }
}
const resetQuery = () => {
  Object.assign(query, {
    patientId: null,
    patientName: '',
    recordNo: '',
    diseaseKeyword: '',
    confirmStatus: null,
    pageNum: 1
  })
  loadRows()
}

// ---------------- 建档（表单与提交已拆至 ChronicRecordAdd.vue，这里只管开关） ----------------
const openVisible = ref(false)
const onCreate = () => {
  openVisible.value = true
}
// 建档即认定：认定数会变，统计必须跟列表一起刷新
const onSaved = async () => {
  await Promise.all([loadRows(), loadStatistics()])
}

// ---------------- 有效期 / 复审 ----------------
// 到期判定按本地日期算（不做时区换算：validTo 是「日」口径，不是时刻）
const localToday = () => {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}
const plusDays = (days) => {
  const d = new Date()
  d.setDate(d.getDate() + days)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}
// 已过期（红）/ 30 天内到期（黄）/ 正常
const expiryTag = (row) => {
  if (!row.validTo || Number(row.confirmStatus) !== 1) return null
  if (row.validTo < localToday()) return {type: 'danger', text: '已过期'}
  if (row.validTo <= plusDays(30)) return {type: 'warning', text: '30天内到期'}
  return null
}
const expiryClass = (row) => {
  if (Number(row.confirmStatus) !== 1) return 'muted'
  if (row.validTo < localToday()) return 'text-red-600'
  if (row.validTo <= plusDays(30)) return 'text-amber-600'
  return ''
}

// ---------------- 医保慢特病备案（服务端已按病种匹配好，前端只翻译成标签） ----------------
// 认定是院内长处方资格，备案是医保待遇：两者不一致时患者结算会被拒，所以必须并排看得见
const ybTag = (row) => {
  const s = row.ybRegStatus === null || row.ybRegStatus === undefined ? null : Number(row.ybRegStatus)
  if (s === null) return {type: 'info', text: '未备案'}
  if (s === 1) return {type: 'success', text: '已备案'}
  if (s === 4) return {type: 'warning', text: '备案过期'}
  if (s === 2) return {type: 'info', text: '已注销'}
  return {type: 'danger', text: '已驳回'}
}
const ybTip = (row) => {
  const s = row.ybRegStatus === null || row.ybRegStatus === undefined ? null : Number(row.ybRegStatus)
  if (s === null) return '医保门诊慢特病未备案：患者目前只能自费，需到医保经办备案后享受待遇'
  const base = `备案单号 ${row.ybRegNo || '—'}`
  if (s === 1) return `${base}；待遇终止日 ${row.ybValidEnd || '长期'}`
  if (s === 4) return `${base}；待遇已于 ${row.ybValidEnd} 终止，需续备案`
  if (s === 2) return `${base}；已注销，需重新备案`
  return `${base}；已驳回，需查驳回原因后重申`
}

const doReview = async (row) => {
  try {
    await ElMessageBox.confirm(
        `复审通过后「${row.patientName}」的「${row.diseaseName}」有效期顺延 12 个月，长处方开方资格立即恢复。继续？`,
        '复审慢病档案', {type: 'info', confirmButtonText: '确认复审', cancelButtonText: '取消'}
    )
  } catch {
    return
  }
  try {
    const res = await reviewChronicRecord(String(row.id))
    if (res.code === 200) {
      ElMessage.success('已复审，有效期顺延 12 个月');
      await Promise.all([loadRows(), loadStatistics()])
    }
  } catch (e) {
    console.error(e)
  }
}

// ---------------- 作废（单向） ----------------
const doCancel = async (row) => {
  try {
    await ElMessageBox.confirm(
        `作废后「${row.patientName}」的「${row.diseaseName}」不再是有效慢病档案，长处方开方资格立即失效。继续？`,
        '作废慢病档案', {type: 'warning', confirmButtonText: '确认作废', cancelButtonText: '取消'}
    )
  } catch {
    return
  }
  try {
    const res = await cancelChronicRecord(String(row.id))
    if (res.code === 200) {
      ElMessage.success('已作废');
      await Promise.all([loadRows(), loadStatistics()])
    } 
  } catch (e) {
    console.error(e)
  }
}

// ---------------- 运营统计（服务端一次给全，前端只排格子） ----------------
const stats = reactive({
  activeTotal: 0, validCount: 0, expiringCount: 0, expiredCount: 0, monthNewCount: 0,
  rxTotal90d: 0, longRx90d: 0, longRxRatio90d: 0, longRxOver30d: 0, topDiseases: [],
})
const loadStatistics = async () => {
  try {
    const res = await getChronicStatistics()
    if (res.code === 200 && res.data) Object.assign(stats, res.data)
  } catch (e) {
    // 统计失败不影响列表：统计条留 0，不弹错打断建档操作
    console.error('加载慢病统计失败', e)
  }
}
const statItems = computed(() => [
  {key: 'activeTotal', label: '在管档案', value: stats.activeTotal || 0},
  {key: 'validCount', label: '资格有效', value: stats.validCount || 0, valueClass: 'text-emerald-600'},
  {key: 'expiringCount', label: '30 天内到期', value: stats.expiringCount || 0, valueClass: 'text-amber-600'},
  {key: 'expiredCount', label: '已过期', value: stats.expiredCount || 0, valueClass: 'text-red-600'},
  {key: 'monthNewCount', label: '本月新认定', value: stats.monthNewCount || 0},
  {
    key: 'longRx90d',
    label: '近 90 天长处方',
    value: stats.longRx90d || 0,
    unit: `/ ${stats.rxTotal90d || 0} 张 · ${stats.longRxRatio90d || 0}%`,
  },
])

// 统计卡：只按当前查询结果的有效行数，不冒充全院慢病人数
const activeInPage = computed(() => rows.value.filter((r) => Number(r.confirmStatus) === 1).length)
// 30 天内到期（含今天到期）：给公卫岗一个「这页有几条要续」的数，不是全院口径
const expiringInPage = computed(() => rows.value.filter((r) => {
  if (Number(r.confirmStatus) !== 1 || !r.validTo) return false
  return r.validTo >= localToday() && r.validTo <= plusDays(30)
}).length)

onMounted(async () => {
  // 从统一待办「慢病档案到期复审」跳进来时带 bizNo（档案编号）与患者名，先按它筛出一条，别让人在全院列表里翻
  const bizNo = String(route.query.bizNo || '').trim()
  const patientName = String(route.query.patientName || '').trim()
  if (bizNo) query.recordNo = bizNo
  if (patientName) query.patientName = patientName
  await loadDicts()
  await Promise.all([loadRows(), loadStatistics()])
})
</script>

<style scoped>
.muted {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
</style>
