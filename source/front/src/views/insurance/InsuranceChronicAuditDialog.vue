<template>
  <InsuranceChronicDetail
      :model-value="modelValue"
      :id="id"
      :dicts="dicts"
      :status-tag-type="statusTagType"
      :status-text="statusText"
      :valid-period="validPeriod"
      @update:model-value="v => emit('update:modelValue', v)"
  >
    <template #extra="{detail}">
      <el-card v-if="Number(detail.regStatus) === 0" shadow="never" class="mt-4">
        <div class="mb-3 text-sm font-semibold text-slate-700">待遇登记</div>
        <el-form :model="approveForm" label-width="100px">
          <el-row :gutter="16">
            <el-col :span="8">
              <el-form-item label="备案日期" required>
                <el-date-picker v-model="approveForm.registerDate" type="date" value-format="YYYY-MM-DD"
                                style="width: 100%"/>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="生效日期" required>
                <el-date-picker v-model="approveForm.validStart" type="date" value-format="YYYY-MM-DD"
                                style="width: 100%"/>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="终止日期">
                <el-date-picker v-model="approveForm.validEnd" type="date" value-format="YYYY-MM-DD"
                                style="width: 100%" placeholder="长期留空"/>
              </el-form-item>
            </el-col>
          </el-row>
        </el-form>
      </el-card>
    </template>
    <template #actions="{detail}">
      <template v-if="Number(detail.regStatus) === 0">
        <el-button type="danger" plain :loading="submitting" @click="reject(detail)">驳回</el-button>
        <el-button type="primary" :loading="submitting" data-testid="chronic-approve-btn" @click="approve(detail)">
          通过并登记
        </el-button>
      </template>
    </template>
  </InsuranceChronicDetail>
</template>

<script setup>
import {reactive, ref, watch} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import InsuranceChronicDetail from './InsuranceChronicDetail.vue';
import {approveChronicApply, rejectChronicApply} from '@/api/insuranceChronic';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  id: {type: [String, Number], default: ''},
  dicts: {type: Object, default: () => ({})},
  statusTagType: {type: Function, default: () => 'info'},
  statusText: {type: Function, default: () => ''},
  validPeriod: {type: Function, default: () => ''},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const today = () => {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
};
const approveForm = reactive({registerDate: today(), validStart: today(), validEnd: null});
const submitting = ref(false);

watch(() => props.modelValue, (open) => {
  if (open) {
    approveForm.registerDate = today();
    approveForm.validStart = today();
    approveForm.validEnd = null;
  }
});

const approve = async (detail) => {
  if (!approveForm.registerDate || !approveForm.validStart) {
    ElMessage.warning('请选择备案日期和生效日期');
    return;
  }
  if (approveForm.validEnd && approveForm.validEnd < approveForm.validStart) {
    ElMessage.warning('终止日期不能早于生效日期');
    return;
  }
  submitting.value = true;
  try {
    await approveChronicApply({id: detail.id, ...approveForm});
    ElMessage.success('已通过');
    emit('update:modelValue', false);
    emit('saved');
  } catch (e) {
    console.error('审核通过失败', e);
  } finally {
    submitting.value = false;
  }
};

const reject = async (detail) => {
  try {
    const {value} = await ElMessageBox.prompt('请填写驳回原因', '驳回申请', {
      inputPlaceholder: '驳回原因（必填）',
      inputValidator: (v) => (v && v.trim() ? true : '驳回原因不能为空'),
      type: 'warning',
    });
    submitting.value = true;
    await rejectChronicApply({id: detail.id, reason: value.trim()});
    ElMessage.success('已驳回');
    emit('update:modelValue', false);
    emit('saved');
  } catch (e) {
    if (e !== 'cancel' && e?.code) console.error('驳回失败', e);
  } finally {
    submitting.value = false;
  }
};
</script>
