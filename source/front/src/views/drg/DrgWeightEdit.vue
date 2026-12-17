<template>
  <el-dialog v-model="visible" data-testid="drg-weight-edit-dialog" destroy-on-close title="维护 DRG 权重" width="480px">
    <el-form label-width="100px">
      <el-form-item label="DRG 组">
        <span class="font-medium text-slate-800">{{ row?.drgCode }} · {{ row?.drgName }}</span>
      </el-form-item>
      <el-form-item label="ADRG / MDC">
        <span class="text-slate-600">{{ row?.adrgCode || '—' }} / {{ row?.mdcCode || '—' }}</span>
      </el-form-item>
      <el-form-item label="当前权重">
        <span class="text-slate-600">{{ row?.weight ?? '—' }}</span>
      </el-form-item>
      <el-form-item label="新权重 (RW)" required>
        <el-input-number
            v-model="weightInput"
            :min="0.0001"
            :precision="4"
            :step="0.01"
            controls-position="right"
            data-testid="drg-weight-input"
            style="width: 180px"
        />
      </el-form-item>
      <el-form-item label="支付标准">
        <span v-if="preview !== null" class="font-medium text-slate-800">{{ preview }} 元</span>
        <span v-else class="text-slate-400">费率未配置，保存后支付标准为空，结算金额不计算</span>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button :loading="saving" data-testid="drg-weight-save-btn" type="primary" @click="save">保存</el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * DRG 组权重维护弹框：只改 weight，支付标准由服务端按当前费率重算。
 */
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {upsertDrgWeight} from '@/api/drg';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null},
  rate: {type: String, default: ''},
});
const emit = defineEmits(['update:modelValue', 'saved']);
const visible = computed({get: () => props.modelValue, set: (v) => emit('update:modelValue', v)});

const weightInput = ref(0.0001);
const saving = ref(false);

watch(visible, (open) => {
  if (!open) return;
  const w = Number(props.row?.weight);
  weightInput.value = Number.isFinite(w) && w > 0 ? w : 0.0001;
});

const preview = computed(() => {
  const rate = Number(props.rate);
  const w = Number(weightInput.value);
  if (!Number.isFinite(rate) || rate <= 0) return null;
  if (!Number.isFinite(w) || w <= 0) return null;
  return (w * rate).toFixed(2);
});

const save = async () => {
  if (!props.row?.id) return;
  if (!(Number(weightInput.value) > 0)) {
    ElMessage.warning('请填写大于 0 的权重');
    return;
  }
  saving.value = true;
  try {
    await upsertDrgWeight({id: String(props.row.id), weight: Number(weightInput.value)});
    ElMessage.success('权重已保存，支付标准已重算');
    visible.value = false;
    emit('saved');
  } catch (e) {
    console.error(e);
  } finally {
    saving.value = false;
  }
};
</script>