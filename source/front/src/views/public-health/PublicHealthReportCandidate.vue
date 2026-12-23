<template>
  <el-dialog v-model="visible" destroy-on-close title="慢病发现" top="6vh" width="min(1080px, 94vw)">
    <div class="mb-2 flex items-center justify-between gap-3">
      <div class="flex items-center gap-2">
        <el-input v-model="keyword" clearable data-testid="ph-cand-keyword" placeholder="患者姓名 / 患者号 / 诊断"
                  style="width:220px" @keyup.enter="reload(1)"/>
        <el-button :icon="Search" data-testid="ph-cand-search" @click="reload(1)">查询</el-button>
        <span class="muted text-xs">门诊已提交病历中诊断为高血压、2型糖尿病、1型糖尿病，且尚未上报的记录</span>
      </div>
      <div class="flex shrink-0 items-center gap-2">
        <el-button :disabled="!rows.length" @click="selectPage">全选本页</el-button>
        <el-button :disabled="!selected.length" :loading="submitting" data-testid="ph-cand-submit" type="primary"
                   @click="onSubmit">
          生成上报（{{ selected.length }}）
        </el-button>
      </div>
    </div>

    <el-table ref="tableRef" v-loading="loading" :data="rows" :height="420" data-testid="ph-cand-table"
              row-key="recordId" stripe @selection-change="onSelectionChange">
      <el-table-column reserve-selection type="selection" width="44"/>
      <el-table-column label="患者" min-width="90" prop="patientName"/>
      <el-table-column label="患者号" min-width="130" prop="patientNo"/>
      <el-table-column label="性别" width="60">
        <template #default="{ row }">{{ row.gender === 1 ? '男' : row.gender === 2 ? '女' : '—' }}</template>
      </el-table-column>
      <el-table-column label="年龄" prop="age" width="60"/>
      <el-table-column label="就诊日期" prop="visitDate" width="110"/>
      <el-table-column label="科室" min-width="100" prop="deptName"/>
      <el-table-column label="诊断" min-width="150" prop="diagnosis" show-overflow-tooltip/>
      <el-table-column label="ICD-10" min-width="110" prop="diagnosisCode"/>
      <el-table-column label="慢病口径" width="110">
        <template #default="{ row }">
          <el-tag size="small" type="info">{{ row.diseaseLabel || '—' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="接诊医生" min-width="90" prop="doctorName"/>
      <template #empty><span class="muted">没有待发现的慢病病历</span></template>
    </el-table>

    <div class="mt-2 flex items-center justify-end">
      <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :page-sizes="PAGE_SIZES"
                     :total="total" layout="total, sizes, prev, pager, next" @current-change="load"
                     @size-change="reload(1)"/>
    </div>
  </el-dialog>
</template>

<script setup>
/**
 * 慢病发现（公卫上报页的候选弹框）
 *
 * 上游是门诊病历的慢病诊断，下游是公卫条线的慢性病上报。中间这一层负责「发现」：
 * 按诊断编码前缀筛出应报未报的病历，勾选后由服务端按病历回查患者与诊断生成上报行，
 * 前端只传 recordId——姓名/诊断一律以病历为准，避免上报行与病历对不上。
 *
 * 已上报的不会出现在候选里（服务端按 record_id 排除），重复生成也会被服务端跳过。
 */
import {computed, nextTick, ref, watch} from 'vue'
import {ElMessage} from 'element-plus'
import {Search} from '@element-plus/icons-vue'
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination'
import {batchSubmitPublicHealthCandidate, getPublicHealthCandidateList} from '@/api/publicHealth'

const props = defineProps({
  modelValue: {type: Boolean, default: false},
})

const emit = defineEmits(['update:modelValue', 'saved'])

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
})

const loading = ref(false)
const submitting = ref(false)
const rows = ref([])
const total = ref(0)
const keyword = ref('')
const pageNum = ref(1)
const pageSize = ref(DEFAULT_PAGE_SIZE)
const selected = ref([])
const tableRef = ref(null)

const load = async () => {
  loading.value = true
  try {
    const res = await getPublicHealthCandidateList({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      keyword: keyword.value?.trim() || undefined,
    })
    if (res.code === 200) {
      rows.value = res.data?.records || []
      total.value = res.data?.total || 0
    }
  } catch (e) {
    console.error('load chronic candidates failed', e)
  } finally {
    loading.value = false
  }
}

const reload = async (page) => {
  pageNum.value = page || 1
  await load()
}

const onSelectionChange = (list) => {
  selected.value = list || []
}

const selectPage = async () => {
  await nextTick()
  const table = tableRef.value
  if (!table) return
  rows.value.forEach((row) => table.toggleRowSelection(row, true))
}

const onSubmit = async () => {
  if (!selected.value.length) return ElMessage.warning('请先勾选要上报的病历')
  submitting.value = true
  try {
    const res = await batchSubmitPublicHealthCandidate({
      recordIds: selected.value.map((row) => row.recordId),
    })
    if (res.code === 200) {
      ElMessage.success(res.message || '已生成上报')
      selected.value = []
      visible.value = false
      emit('saved')
    }
  } catch (e) {
    console.error('batch submit chronic candidates failed', e)
  } finally {
    submitting.value = false
  }
}

// 每次打开重置到第一页并清空跨页选择
watch(() => props.modelValue, (v) => {
  if (!v) return
  keyword.value = ''
  pageNum.value = 1
  selected.value = []
  rows.value = []
  total.value = 0
  nextTick(() => tableRef.value?.clearSelection())
  load()
})
</script>

<style scoped>
.muted {
  color: var(--el-text-color-secondary);
}
</style>
