<template>
  <el-dialog v-model="visible" append-to-body title="设备借用申请详情" width="760px">
    <template v-if="detail">
      <div class="text-[13px] space-y-1 mb-3">
        <div><span class="text-gray-400">单号：</span>{{ detail.orderNo }}</div>
        <div><span class="text-gray-400">申请人：</span>{{ detail.applicantDeptName }} · {{ detail.applicantName }}</div>
        <div><span class="text-gray-400">患者：</span>{{ detail.admissionId ? `${detail.patientName} · ${detail.bedNo}床` : '科室公用' }}</div>
        <div><span class="text-gray-400">原因：</span>{{ detail.purpose || '' }}</div>
        <div><span class="text-gray-400">送达：</span>{{ detail.deliveryPlace || '' }}</div>
        <div><span class="text-gray-400">状态：</span>{{ detail.statusText }}</div>
      </div>
      <el-table :data="detail.items || []" size="small">
        <el-table-column label="设备" prop="equipmentName" min-width="150"/>
        <el-table-column label="发放编号" prop="deviceNo" width="120">
          <template #default="{row}">{{ row.deviceNo || '待分配' }}</template>
        </el-table-column>
        <el-table-column label="状态" prop="statusText" width="90"/>
        <el-table-column label="备注" prop="remark" min-width="150" show-overflow-tooltip/>
      </el-table>
    </template>
    <template v-if="$slots.actions" #footer>
      <slot name="actions"/>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 设备借用申请详情（只读，自 DeviceRentalView.vue 原样搬出，字段与排版未变）。
 * 打开时按 id 自己取数：列表行点开与统一待办「单据」共用这一份，不再两处各写一遍。
 */
import {computed, ref, watch} from 'vue'
import {deviceRentalDetail} from '@/api/deviceRental'

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  id: {type: [String, Number], default: null},
})
const emit = defineEmits(['update:modelValue'])

const visible = computed({get: () => props.modelValue, set: (v) => emit('update:modelValue', v)})
const detail = ref(null)

watch(visible, async (open) => {
  if (!open || !props.id) {
    return
  }
  try {
    const res = await deviceRentalDetail(props.id)
    detail.value = res.data || null
  } catch (e) {
    console.error('设备借用单详情加载失败', e)
  }
})
</script>