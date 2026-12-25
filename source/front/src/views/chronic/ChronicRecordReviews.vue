<template>
  <el-dialog v-model="visible" destroy-on-close data-testid="chronic-reviews-dialog" title="历次复审" width="1100px">
    <p class="muted mb-2">
      {{ row?.patientName }} · {{ row?.diseaseName }} · 档案 {{ row?.recordNo }} · 共 {{ list.length }} 次复审
    </p>
    <el-table v-loading="loading" :data="list" :height="380" data-testid="chronic-reviews-table" size="small" stripe>
      <el-table-column label="复审时间" width="130">
        <template #default="{ row: r }">{{ fmtTime(r.reviewTime) }}</template>
      </el-table-column>
      <el-table-column label="复审人" width="140">
        <template #default="{ row: r }">
          {{ r.reviewBy }}<span class="muted ml-1">{{ r.reviewDeptName }}</span>
        </template>
      </el-table-column>
      <el-table-column label="依从性" prop="complianceLabel" width="76"/>
      <el-table-column label="病情控制" prop="controlStatusLabel" width="84"/>
      <el-table-column label="不良反应" prop="adverseLabel" width="76"/>
      <el-table-column label="方案调整" prop="planAdjustedLabel" width="84"/>
      <el-table-column label="结论" width="90">
        <template #default="{ row: r }">
          <el-tag :type="tagType(r.conclusion)" size="small">{{ r.conclusionLabel }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="有效期" width="190">
        <template #default="{ row: r }">
          {{ r.validBefore || '不限' }} → {{ r.validAfter || '—' }}
        </template>
      </el-table-column>
      <el-table-column label="意见" min-width="160" prop="remark" show-overflow-tooltip/>
      <template #empty><span class="muted">还没有复审记录</span></template>
    </el-table>
  </el-dialog>
</template>

<script setup>
/**
 * 历次复审明细（只读）：台账行「复审 N 次」点开。
 *
 * 展示的是 biz_chronic_review 明细，码值文案由服务端成对返回，前端不再复写映射。
 */
import {computed, ref, watch} from 'vue'
import {getChronicReviewList} from '@/api/chronic'

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null},
})
const emit = defineEmits(['update:modelValue'])

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
})

const fmtTime = (t) => (t ? String(t).replace('T', ' ').slice(0, 16) : '—')
const tagType = (c) => ({1: 'success', 2: 'warning', 3: 'info'}[Number(c)] || 'info')

const loading = ref(false)
const list = ref([])
const load = async () => {
  if (!props.row?.id) return
  loading.value = true
  try {
    const res = await getChronicReviewList(String(props.row.id))
    list.value = res.data || []
  } catch (e) {
    console.error('加载历次复审失败', e)
    list.value = []
  } finally {
    loading.value = false
  }
}

watch(() => props.modelValue, (v) => {
  if (v) load()
})
</script>

<style scoped>
.muted {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
</style>
