<template>
  <div class="space-y-4">
    <el-card shadow="never">
      <div class="query-grid-wrap">
        <el-form class="query-grid" label-width="70px">
          <el-form-item label="账期">
            <el-date-picker v-model="searchForm.billDate" clearable placeholder="全部账期" type="date"
                            value-format="YYYY-MM-DD"/>
          </el-form-item>
          <el-form-item label="业务类别">
            <el-select v-model="searchForm.encounterType" placeholder="全部类别">
              <el-option label="全部" value="ALL"/>
              <el-option label="门诊" :value="1"/>
              <el-option label="住院" :value="2"/>
            </el-select>
          </el-form-item>
          <el-form-item label="处理状态">
            <el-select v-model="searchForm.handleStatus" placeholder="全部状态">
              <el-option label="全部" value="ALL"/>
              <el-option v-for="item in STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value"/>
            </el-select>
          </el-form-item>
          <el-form-item label="差异类型">
            <el-select v-model="searchForm.diffType" placeholder="全部类型">
              <el-option label="全部" value="ALL"/>
              <el-option v-for="item in TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value"/>
            </el-select>
          </el-form-item>
          <el-form-item label="结算单号">
            <el-input v-model="searchForm.settleNo" clearable placeholder="单号片段" @keyup.enter="handleSearch"/>
          </el-form-item>
        </el-form>
        <div class="query-grid-ops">
          <el-button type="primary" @click="handleSearch">查询</el-button>
          <el-button @click="handleReset">重置</el-button>
        </div>
      </div>
    </el-card>

    <el-card shadow="never">
      <div class="mb-2 flex items-center gap-4 text-sm text-slate-500">
        <span>{{ scopeText }}待处理 <b class="text-amber-600">{{ pendingCount }}</b> 条
          <template v-if="pendingUnsettled > 0">（本地未销账 <b class="text-slate-700">{{ pendingUnsettled }}</b> / 真差异 {{ pendingCount - pendingUnsettled }}）</template>
        </span>
        <span>筛选结果 {{ total }} 条</span>
        <el-button v-if="otherTypePending > 0" link size="small" type="primary" @click="switchType">
          {{ otherTypeLabel }}另有 {{ otherTypePending }} 条待处理
        </el-button>
        <span class="ml-auto text-xs">对账差异按账期留存，重跑对账不会覆盖已处理结论</span>
      </div>
      <el-table v-loading="loading" :data="rows" border stripe>
        <el-table-column label="结算单号" min-width="160" prop="settleNo"/>
        <el-table-column label="医保交易号" min-width="185">
          <template #default="{row}">
            <span :class="row.tradeNo ? 'font-mono' : 'text-slate-300'">{{ row.tradeNo || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="业务类别" width="86">
          <template #default="{row}">
            <el-tag :type="row.encounterType === 2 ? 'primary' : 'success'" effect="plain" size="small">
              {{ row.encounterTypeText || '—' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="差异类型" width="112">
          <template #default="{row}">
            <el-tag :type="typeTag(row.diffType)" effect="light" size="small">{{ row.diffTypeText || '—' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="差异说明" min-width="200" prop="diffDesc" show-overflow-tooltip/>
        <el-table-column align="right" label="本地金额" width="92">
          <template #default="{row}">
            <span :class="row.localAmount == null ? 'text-slate-300' : ''">{{ money(row.localAmount) }}</span>
          </template>
        </el-table-column>
        <el-table-column align="right" label="医保侧金额" width="106">
          <template #default="{row}">
            <span v-if="row.remoteAmount == null" class="text-slate-400">无此笔</span>
            <span v-else>{{ money(row.remoteAmount) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="处理" width="150">
          <template #default="{row}">
            <el-tag :type="statusTag(row.handleStatus)" effect="plain" size="small">
              {{ row.handleStatusText || '—' }}
            </el-tag>
            <div v-if="row.handleBy" class="mt-0.5 text-xs leading-tight text-slate-400">
              {{ row.handleBy }} {{ row.handleTime ? row.handleTime.slice(5, 16).replace('T', ' ') : '' }}
            </div>
          </template>
        </el-table-column>
        <el-table-column align="center" fixed="right" label="操作" width="110">
          <template #default="{row}">
            <OpCell :actions="opActions(row)"/>
          </template>
        </el-table-column>
        <template #empty>
          <div class="py-6 text-sm text-slate-400">本类别本账期无差异，可切换类别或到「门诊日结」看汇总</div>
        </template>
      </el-table>
      <div class="mt-3 flex justify-end">
        <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :page-sizes="PAGE_SIZES"
                       :total="total" background layout="total, sizes, prev, pager, next, jumper"
                       @current-change="loadData" @size-change="handleSearch"/>
      </div>
    </el-card>

    <InsuranceReconcileDiffDetail v-model="detailVisible" :row="detailRow"/>
    <InsuranceReconcileDiffEdit v-model="editVisible" :row="editRow" @saved="refreshAll"/>
  </div>
</template>

<script setup>
import {computed, onMounted, reactive, ref} from 'vue'
import {useRoute} from 'vue-router'
import {View} from '@element-plus/icons-vue'
import {getReconcileDiffList} from '@/api/settlement'
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination'
import {hasPerm} from '@/lib/perm'
import OpCell from '@/components/his/OpCell.vue'
import InsuranceReconcileDiffDetail from './InsuranceReconcileDiffDetail.vue'
import InsuranceReconcileDiffEdit from './InsuranceReconcileDiffEdit.vue'

const STATUS_OPTIONS = [
  {value: 0, label: '待处理'},
  {value: 1, label: '已补传'},
  {value: 2, label: '已冲正'},
  {value: 3, label: '无需处理'},
  {value: 4, label: '已消除'}
]
const TYPE_OPTIONS = [
  {value: 1, label: '本地有医保侧无'},
  {value: 2, label: '金额不符'},
  {value: 3, label: '医保侧多出'},
  {value: 4, label: '总账与明细不符'},
  {value: 5, label: '本地未销账'}
]

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const pendingCount = ref(0)
const pageNum = ref(1)
const pageSize = ref(DEFAULT_PAGE_SIZE)
const editVisible = ref(false)
const editRow = ref(null)
const detailVisible = ref(false)
const detailRow = ref(null)

// 默认只看待处理：已消除/已补传的行留在台账里可查，但不该一进来就占满屏（重跑对账会把上一轮没复现的行置已消除）
const searchForm = reactive({billDate: '', encounterType: 2, handleStatus: 0, diffType: 'ALL', settleNo: ''})

const canHandle = computed(() => hasPerm('finance:insuranceReconcile:edit'))
// 默认停在住院：住院差异笔数少、金额大，必须逐笔核；门诊几百条 9 元诊查费看「门诊日结」总账即可
const scopeText = computed(() => (searchForm.encounterType === 1 ? '门诊' : searchForm.encounterType === 2 ? '住院' : ''))
const otherTypePending = ref(0)
// 本地未销账：本地单在、医保已回盘、只差状态没销，账其实是平的，别让人当成真差异去追
const pendingUnsettled = ref(0)
const otherTypeLabel = computed(() => (searchForm.encounterType === 1 ? '住院' : '门诊'))

const money = (val) => (val == null ? '—' : Number(val).toFixed(2))
const typeTag = (type) => ({1: 'danger', 2: 'warning', 3: 'info', 4: 'warning', 5: 'warning'}[type] || 'info')
const statusTag = (status) => ({0: 'warning', 1: 'success', 2: 'success', 3: 'info', 4: 'info'}[status] || 'info')

function buildParams() {
  return {
    billDate: searchForm.billDate || undefined,
    encounterType: searchForm.encounterType === 'ALL' ? undefined : searchForm.encounterType,
    handleStatus: searchForm.handleStatus === 'ALL' ? undefined : searchForm.handleStatus,
    diffType: searchForm.diffType === 'ALL' ? undefined : searchForm.diffType,
    settleNo: searchForm.settleNo || undefined,
    pageNum: pageNum.value,
    pageSize: pageSize.value
  }
}

function loadData() {
  loading.value = true
  getReconcileDiffList(buildParams())
      .then((res) => {
        rows.value = res.data?.records || []
        total.value = res.data?.total || 0
      })
      .catch(() => {
      })
      .finally(() => {
        loading.value = false
      })
}

function loadPendingCount() {
  const type = searchForm.encounterType === 'ALL' ? undefined : searchForm.encounterType
  const billDate = searchForm.billDate || undefined
  getReconcileDiffList({handleStatus: 0, encounterType: type, billDate, pageNum: 1, pageSize: 1})
      .then((res) => {
        pendingCount.value = res.data?.total || 0
      })
      .catch(() => {
      })
  getReconcileDiffList({handleStatus: 0, encounterType: type, billDate, diffType: 5, pageNum: 1, pageSize: 1})
      .then((res) => {
        pendingUnsettled.value = res.data?.total || 0
      })
      .catch(() => {
      })
  // 另一类别还有多少待处理：默认看住院时，得让人知道门诊还压着多少，别以为账清了
  if (type === 1 || type === 2) {
    getReconcileDiffList({handleStatus: 0, encounterType: type === 1 ? 2 : 1, billDate, pageNum: 1, pageSize: 1})
        .then((res) => {
          otherTypePending.value = res.data?.total || 0
        })
        .catch(() => {
        })
  } else {
    otherTypePending.value = 0
  }
}

function switchType() {
  searchForm.encounterType = searchForm.encounterType === 1 ? 2 : 1
  handleSearch()
}

function handleSearch() {
  pageNum.value = 1
  loadData()
  loadPendingCount()
}

// 处理完一条：表格与待处理计数一起刷新（只刷表格会让页头数字停在旧值）
function refreshAll() {
  loadData()
  loadPendingCount()
}

function handleReset() {
  searchForm.billDate = ''
  searchForm.encounterType = 2
  searchForm.handleStatus = 0
  searchForm.diffType = 'ALL'
  searchForm.settleNo = ''
  handleSearch()
}

function openHandle(row) {
  editRow.value = row
  editVisible.value = true
}

function openDetail(row) {
  detailRow.value = row
  detailVisible.value = true
}

// 只读动作排最前：没有处置权的角色（如系统管理员）也必须有办法逐笔看清差异内容
const opActions = (row) => [
  {key: 'detail', label: '详情', icon: View, on: () => openDetail(row)},
  {
    key: 'handle',
    label: '处理',
    show: row.handleStatus === 0 && canHandle.value,
    on: () => openHandle(row)
  }
]

// 从「门诊日结」的看差异进来时带账期与类别：两处必须落在同一口径上，否则 7 笔对不上 649 条
const route = useRoute()

onMounted(() => {
  const qDate = route.query.billDate
  if (typeof qDate === 'string' && qDate) searchForm.billDate = qDate
  const qType = Number(route.query.encounterType)
  if (qType === 1 || qType === 2) searchForm.encounterType = qType
  handleSearch()
})
</script>

