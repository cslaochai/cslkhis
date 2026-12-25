<template>
  <el-dialog v-model="visible" append-to-body title="对账差异详情" width="640px">
    <el-descriptions :column="2" border size="small">
      <el-descriptions-item label="账期">{{ row?.billDate || '' }}</el-descriptions-item>
      <el-descriptions-item label="业务类别">
        <el-tag :type="row?.encounterType === 2 ? 'primary' : 'success'" effect="plain" size="small">
          {{ row?.encounterTypeText || '' }}
        </el-tag>
      </el-descriptions-item>
      <el-descriptions-item label="差异类型">
        <el-tag :type="typeTag(row?.diffType)" size="small">{{ row?.diffTypeText || '' }}</el-tag>
      </el-descriptions-item>
      <el-descriptions-item label="结算单号">{{ row?.settleNo || '' }}</el-descriptions-item>
      <el-descriptions-item label="医保交易号">{{ row?.tradeNo || '医保侧无此笔' }}</el-descriptions-item>
      <el-descriptions-item label="本地金额">{{ money(row?.localAmount) }}</el-descriptions-item>
      <el-descriptions-item label="医保侧金额">
        {{ row?.remoteAmount == null ? '医保侧无此笔' : money(row?.remoteAmount) }}
      </el-descriptions-item>
      <el-descriptions-item :span="2" label="差异说明">{{ row?.diffDesc || '' }}</el-descriptions-item>
      <el-descriptions-item label="处理状态">
        <el-tag :type="statusTag(row?.handleStatus)" effect="plain" size="small">
          {{ row?.handleStatusText || '' }}
        </el-tag>
      </el-descriptions-item>
      <el-descriptions-item label="处理人">{{ row?.handleBy || '' }}</el-descriptions-item>
      <el-descriptions-item label="处理时间">{{ fmtTime(row?.handleTime) }}</el-descriptions-item>
      <el-descriptions-item label="批次号">{{ row?.batchNo || '' }}</el-descriptions-item>
      <el-descriptions-item :span="2" label="处理说明">{{ row?.handleRemark || '' }}</el-descriptions-item>
    </el-descriptions>
    <template #footer>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 对账差异只读详情。
 *
 * 台账行本身带 VO 全字段，没有单独的详情接口，直接渲染选中行（不做二次请求）。
 * 只读：任何角色都看不到处置入口，处置走列表「处理」（需 finance:insuranceReconcile:edit）。
 */
import {computed} from 'vue'

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null}
})
const emit = defineEmits(['update:modelValue'])

const visible = computed({
  get: () => props.modelValue,
  set: (val) => emit('update:modelValue', val)
})

const money = (val) => (val == null ? '' : '¥' + Number(val).toFixed(2))
const fmtTime = (t) => (t ? String(t).replace('T', ' ').slice(0, 16) : '')
const typeTag = (type) => ({1: 'danger', 2: 'warning', 3: 'info', 4: 'warning'}[type] || 'info')
const statusTag = (status) => ({0: 'warning', 1: 'success', 2: 'success', 3: 'info', 4: 'info'}[status] || 'info')
</script>
