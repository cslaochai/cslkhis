<template>
  <div class="space-y-4">
    <el-card shadow="never">
      <div class="query-grid-wrap">
        <el-form class="query-grid" label-width="70px">
          <el-form-item label="账期">
            <el-date-picker v-model="billDate" placeholder="选择账期" type="date" value-format="YYYY-MM-DD"/>
          </el-form-item>
        </el-form>
        <div class="query-grid-ops">
          <el-button :loading="loading" type="primary" @click="load">核对</el-button>
        </div>
      </div>
    </el-card>

    <div class="grid grid-cols-1 gap-4 md:grid-cols-2">
      <el-card v-for="item in typeSums" :key="item.encounterType == null ? 'unknown' : item.encounterType" shadow="never">
        <template #header>
          <div class="flex items-center gap-2">
            <span class="font-medium">{{ item.encounterTypeText }}</span>
            <el-tag :type="item.matched ? 'success' : 'warning'" effect="light" size="small">
              {{ item.matched ? '笔数金额相符' : `差 ${item.diffCount} 笔` }}
            </el-tag>
            <el-tag v-if="item.unsettledCount" type="info" effect="plain" size="small">
              待补销账 {{ item.unsettledCount }} 笔
            </el-tag>
            <el-button class="ml-auto" link size="small" type="primary" @click="goDiff(item)">
              看差异
            </el-button>
          </div>
        </template>
        <div class="grid grid-cols-3 gap-3 text-sm">
          <div>
            <div class="text-xs text-slate-500">本地已开单</div>
            <div class="mt-1 text-slate-800">{{ item.localCount }} 笔</div>
            <div class="text-slate-500">¥{{ money(item.localTotal) }}</div>
          </div>
          <div>
            <div class="text-xs text-slate-500">医保侧回盘</div>
            <div class="mt-1 text-slate-800">{{ item.remoteCount }} 笔</div>
            <div class="text-slate-500">¥{{ money(item.remoteTotal) }}</div>
          </div>
          <div>
            <div class="text-xs text-slate-500">差异</div>
            <div class="mt-1" :class="item.diffCount ? 'text-amber-600' : 'text-slate-800'">{{ item.diffCount }} 笔</div>
            <div class="text-slate-500">¥{{ money(item.diffAmount) }}</div>
          </div>
        </div>
      </el-card>
    </div>

    <el-alert v-if="sumMismatch" :closable="false" :title="sumMismatch.diffDesc" show-icon type="warning"/>

    <el-card shadow="never">
      <div class="mb-2 flex items-center gap-3 text-sm text-slate-500">
        <span>{{ activeTypeText }}差异明细</span>
        <span>{{ detailTotal }} 条</span>
        <span class="ml-auto text-xs">明细与「对账差异」台账同一份数据</span>
      </div>
      <el-table v-loading="detailLoading" :data="detailRows" border stripe>
        <el-table-column label="结算单号" min-width="160" prop="settleNo"/>
        <el-table-column label="差异类型" width="120">
          <template #default="{row}">
            <el-tag :type="typeTag(row.diffType)" effect="light" size="small">{{ row.diffTypeText || '—' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column align="right" label="本地金额" width="96">
          <template #default="{row}">{{ row.localAmount == null ? '—' : '¥' + money(row.localAmount) }}</template>
        </el-table-column>
        <el-table-column align="right" label="医保侧金额" width="110">
          <template #default="{row}">{{ row.remoteAmount == null ? '—' : '¥' + money(row.remoteAmount) }}</template>
        </el-table-column>
        <el-table-column label="处理" width="96">
          <template #default="{row}">
            <el-tag :type="row.handleStatus === 0 ? 'warning' : 'info'" effect="plain" size="small">
              {{ row.handleStatusText || '—' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column align="center" fixed="right" label="操作" width="80">
          <template #default="{row}">
            <OpCell :actions="opActions(row)"/>
          </template>
        </el-table-column>
        <template #empty>
          <div class="py-6 text-sm text-slate-400">本类别本期无差异</div>
        </template>
      </el-table>
      <div v-if="detailTotal > detailRows.length" class="mt-3 text-right">
        <el-button link size="small" type="primary" @click="goDiff({encounterType: activeType})">去「对账差异」逐笔处理</el-button>
      </div>
    </el-card>

    <InsuranceReconcileDiffDetail v-model="detailVisible" :row="detailRow"/>
  </div>
</template>

<script setup>
import {computed, onMounted, ref} from 'vue'
import {useRouter} from 'vue-router'
import {View} from '@element-plus/icons-vue'
import {getReconcileDiffList, previewReconcile} from '@/api/settlement'
import OpCell from '@/components/his/OpCell.vue'
import InsuranceReconcileDiffDetail from './InsuranceReconcileDiffDetail.vue'

const router = useRouter()
const pad = (n) => String(n).padStart(2, '0')
const dayStr = (offset) => {
  const d = new Date(Date.now() + offset * 86400000)
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

const billDate = ref(dayStr(-1))
const loading = ref(false)
const typeSums = ref([])
const sumMismatch = ref(null)

const activeType = ref(1)
const detailRows = ref([])
const detailTotal = ref(0)
const detailLoading = ref(false)
const detailVisible = ref(false)
const detailRow = ref(null)

const money = (val) => (val == null ? '0.00' : Number(val).toFixed(2))
const typeTag = (type) => ({1: 'danger', 2: 'warning', 3: 'info', 4: 'warning'}[type] || 'info')
const activeTypeText = computed(() => (activeType.value === 1 ? '门诊' : activeType.value === 2 ? '住院' : '类别不明'))

function load() {
  if (!billDate.value) return
  loading.value = true
  previewReconcile(billDate.value)
      .then((res) => {
        const data = res.data || {}
        typeSums.value = data.typeSums || []
        sumMismatch.value = (data.diffs || []).find((d) => d.diffType === 4) || null
        // 默认看门诊：门诊日结的主问题是「门诊笔数金额是否与医保侧相符」
        if (!typeSums.value.some((t) => t.encounterType === activeType.value) && typeSums.value.length) {
          activeType.value = typeSums.value[0].encounterType
        }
      })
      .catch(() => {
      })
      .finally(() => {
        loading.value = false
        loadDetail()
      })
}

function loadDetail() {
  detailLoading.value = true
  getReconcileDiffList({
    billDate: billDate.value,
    encounterType: activeType.value == null ? undefined : activeType.value,
    handleStatus: 0,
    pageNum: 1,
    pageSize: 20
  })
      .then((res) => {
        detailRows.value = res.data?.records || []
        detailTotal.value = res.data?.total || 0
      })
      .catch(() => {
      })
      .finally(() => {
        detailLoading.value = false
      })
}

function focusType(type) {
  activeType.value = type
  loadDetail()
}

function openDetail(row) {
  detailRow.value = row
  detailVisible.value = true
}

// 跳到台账时把账期与类别一起带过去：日结说差 7 笔，台账却开在别的账期/住院，人会以为两处对不上
function goDiff(item) {
  const q = {tab: 'diff'}
  if (billDate.value) q.billDate = billDate.value
  if (item.encounterType != null) q.encounterType = item.encounterType
  router.push({path: '/insurance', query: q})
}

const opActions = (row) => [{key: 'detail', label: '详情', icon: View, on: () => openDetail(row)}]

onMounted(load)
</script>
