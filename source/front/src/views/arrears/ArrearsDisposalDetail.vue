<template>
  <el-dialog :model-value="modelValue" append-to-body destroy-on-close title="欠费处置申请单" width="720px"
             @update:model-value="emit('update:modelValue', $event)">
    <div v-loading="loading">
      <el-descriptions v-if="detail" :column="2" border size="small">
        <el-descriptions-item label="申请单号" span="2">{{ detail.disposalNo }}</el-descriptions-item>
        <el-descriptions-item label="患者">{{ detail.patientName }}<span
            class="text-gray-400 ml-1">{{ detail.patientNo }}</span></el-descriptions-item>
        <el-descriptions-item label="住院号">{{ detail.admissionNo }}</el-descriptions-item>
        <el-descriptions-item label="科室">{{ detail.deptName || '—' }}</el-descriptions-item>
        <el-descriptions-item label="绿色通道">
          <el-tag v-if="detail.greenChannel" size="small" type="success">{{ detail.greenChannel }}</el-tag>
          <span v-else class="text-gray-400">普通患者</span>
        </el-descriptions-item>
        <el-descriptions-item label="申请时欠费">¥{{ fmt(detail.arrearsAmount) }}</el-descriptions-item>
        <el-descriptions-item label="申请处置金额">
          <span class="text-red-600 font-semibold">¥{{ fmt(detail.applyAmount) }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="处置方式">{{ detail.disposalTypeText }}</el-descriptions-item>
        <el-descriptions-item label="申请状态">
          <el-tag :type="statusType(detail.applyStatus)" size="small">{{ detail.applyStatusText }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="申请人">{{ detail.applyBy || '—' }}</el-descriptions-item>
        <el-descriptions-item label="申请时间">{{ detail.applyTime || '—' }}</el-descriptions-item>
        <el-descriptions-item label="申请理由" span="2">
          <div class="whitespace-pre-wrap">{{ detail.reason || '—' }}</div>
        </el-descriptions-item>
        <el-descriptions-item label="审批人">{{ detail.auditBy || '—' }}</el-descriptions-item>
        <el-descriptions-item label="审批时间">{{ detail.auditTime || '—' }}</el-descriptions-item>
        <el-descriptions-item label="审批意见" span="2">{{ detail.auditOpinion || '—' }}</el-descriptions-item>
        <el-descriptions-item v-if="detail.writeOffTime" label="核销人">{{ detail.writeOffBy }}</el-descriptions-item>
        <el-descriptions-item v-if="detail.writeOffTime" label="核销时间">{{ detail.writeOffTime }}</el-descriptions-item>
        <el-descriptions-item v-if="detail.cancelTime" label="作废人">{{ detail.cancelBy }}</el-descriptions-item>
        <el-descriptions-item v-if="detail.cancelTime" label="作废原因">{{ detail.cancelReason || '—' }}</el-descriptions-item>
      </el-descriptions>
      <el-empty v-else-if="!loading" description="申请单不存在"/>
    </div>
    <template v-if="$slots.actions" #footer>
      <slot name="actions"/>
    </template>
  </el-dialog>
</template>

<script setup>
import {ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {getArrearsDisposalDetail} from '@/api/inpatientSettlement';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  id: {type: [String, Number], default: null},
});
const emit = defineEmits(['update:modelValue']);

const loading = ref(false);
const detail = ref(null);

const fmt = (v) => (v == null ? '0.00' : Number(v).toFixed(2));
// 状态色：1 待审批(警告) 2 待核销(主色) 3 已核销(成功) 4 已驳回(危险) 5 已作废(信息)
const statusType = (code) => ({1: 'warning', 2: 'primary', 3: 'success', 4: 'danger', 5: 'info'}[code] || 'info');

const load = async () => {
  if (!props.id) {
    detail.value = null;
    return;
  }
  loading.value = true;
  try {
    const res = await getArrearsDisposalDetail(props.id);
    if (res.code === 200) {
      detail.value = res.data || null;
    } else {
      ElMessage.error(res.message || '读取申请单失败');
    }
  } catch (e) {
    console.error(e);
  } finally {
    loading.value = false;
  }
};

watch(() => [props.modelValue, props.id], ([visible]) => {
  if (visible) {
    load();
  }
}, {immediate: true});
</script>
