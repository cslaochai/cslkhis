<template>
  <div class="space-y-4">
    <el-card shadow="never">
      <div class="query-grid-wrap">
        <el-form class="query-grid" label-width="70px">
          <el-form-item label="账期">
            <el-date-picker v-model="searchForm.billDate" clearable placeholder="全部账期" type="date"
                            value-format="YYYY-MM-DD"/>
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
        <span>待处理 <b class="text-amber-600">{{ pendingCount }}</b> 条</span>
        <span>筛选结果 {{ total }} 条</span>
        <span class="ml-auto text-xs">对账差异按账期留存，重跑对账不会覆盖已处理结论</span>
      </div>
      <el-table v-loading="loading" :data="rows" border stripe>
        <el-table-column label="结算单号" min-width="160" prop="settleNo"/>
        <el-table-column label="医保交易号" min-width="185">
          <template #default="{row}">
            <span :class="row.tradeNo ? 'font-mono' : 'text-slate-300'">{{ row.tradeNo || '—' }}</span>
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
          <div class="py-6 text-sm text-slate-400">本账期暂无对账差异</div>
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
  {value: 4, label: '总账与明细不符'}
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

const searchForm = reactive({billDate: '', handleStatus: 'ALL', diffType: 'ALL', settleNo: ''})

const canHandle = computed(() => hasPerm('finance:insuranceReconcile:edit'))

const money = (val) => (val == null ? '—' : Number(val).toFixed(2))
const typeTag = (type) => ({1: 'danger', 2: 'warning', 3: 'info', 4: 'warning'}[type] || 'info')
const statusTag = (status) => ({0: 'warning', 1: 'success', 2: 'success', 3: 'info', 4: 'info'}[status] || 'info')

function buildParams() {
  return {
    billDate: searchForm.billDate || undefined,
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
  getReconcileDiffList({handleStatus: 0, pageNum: 1, pageSize: 1})
      .then((res) => {
        pendingCount.value = res.data?.total || 0
      })
      .catch(() => {
      })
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
  searchForm.handleStatus = 'ALL'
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

onMounted(handleSearch)
</script>
