<template>
  <el-dialog :model-value="modelValue" destroy-on-close title="配包" width="520px"
             @update:model-value="v => emit('update:modelValue', v)">
    <div v-if="row" class="mb-4 rounded-lg bg-slate-50 p-3 text-sm text-slate-600">
      <div>{{ row.patientName }} · {{ row.plannedOperationName }}</div>
      <div class="mt-1">{{ row.applyNo }} · {{ row.operationRoom || '未定手术间' }} · {{ row.packName }}</div>
    </div>
    <el-form ref="formRef" :model="form" label-width="90px">
      <el-form-item label="灭菌方式">
        <el-select v-model="form.sterilizeMethod" :fit-input-width="false" clearable class="w-full"
                   placeholder="按器械包模板默认">
          <el-option v-for="d in methodDict" :key="d.dictValue" :label="d.dictLabel" :value="Number(d.dictValue)"/>
        </el-select>
      </el-form-item>
      <el-form-item label="灭菌批次">
        <el-input v-model="form.batchNo" maxlength="32" placeholder="锅次批次，可后补"/>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="emit('update:modelValue', false)">取消</el-button>
      <el-button :loading="submitting" type="primary" @click="submit">确认配包</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 配包弹框：供应室把这只包装好、灭菌完成，等发往手术间。
 *
 * 灭菌方式与锅次批次只在这里填 —— 护士不选灭菌，包里装什么、怎么灭菌归供应室。
 */
import {ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {cssdDemandPrep} from '@/api/cssdDemand';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null},
  methodDict: {type: Array, default: () => []},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const formRef = ref(null);
const form = ref({sterilizeMethod: null, batchNo: ''});
const submitting = ref(false);

watch(() => props.modelValue, (v) => {
  if (v) {
    form.value = {sterilizeMethod: null, batchNo: ''};
  }
});

const submit = async () => {
  if (!props.row) return;
  submitting.value = true;
  try {
    const res = await cssdDemandPrep({
      id: props.row.id,
      sterilizeMethod: form.value.sterilizeMethod ?? undefined,
      batchNo: form.value.batchNo.trim() || undefined,
    });
    if (res.code === 200) {
      ElMessage.success('已配包，等待发放');
      emit('update:modelValue', false);
      emit('saved');
    }
  } catch (e) {
    console.error('配包失败', e);
  } finally {
    submitting.value = false;
  }
};
</script>
