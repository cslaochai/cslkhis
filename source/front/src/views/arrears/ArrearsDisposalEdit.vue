<template>
  <el-dialog :model-value="modelValue" append-to-body destroy-on-close title="发起欠费处置申请" width="640px"
             @update:model-value="emit('update:modelValue', $event)">
    <el-form ref="formRef" :model="form" :rules="rules" label-width="110px" v-loading="loading">
      <el-form-item label="患者">
        <div class="text-gray-700">
          {{ row.patientName || '' }}
          <span class="text-gray-400 ml-1">{{ row.patientNo || '' }}</span>
          <span class="text-gray-400 ml-2">{{ row.admissionNo || '' }}</span>
        </div>
      </el-form-item>
      <el-form-item label="科室">
        <div class="text-gray-700">{{ row.deptName || '—' }}</div>
      </el-form-item>
      <el-form-item label="当前欠费">
        <span class="text-red-600 font-semibold">¥{{ fmt(row.arrearsAmount) }}</span>
        <el-tag v-if="row.greenChannel" class="ml-2" size="small" type="success">{{ row.greenChannel }}·不停费</el-tag>
      </el-form-item>
      <el-form-item label="处置方式" prop="disposalType">
        <el-select v-model="form.disposalType" placeholder="请选择处置方式" style="width: 100%">
          <el-option v-for="item in disposalTypes" :key="item.value" :label="item.label" :value="item.value"/>
        </el-select>
      </el-form-item>
      <el-form-item label="申请金额" prop="applyAmount">
        <el-input-number v-model="form.applyAmount" :max="maxAmount" :min="0.01" :precision="2" class="!w-56"/>
        <span class="text-gray-400 text-xs ml-2">不得超过当前欠费额</span>
      </el-form-item>
      <el-form-item label="申请理由" prop="reason">
        <el-input v-model="form.reason" :rows="4" maxlength="500" placeholder="写清临床情况与费用处置依据（审批人据此判断合理性）"
                  show-word-limit type="textarea"/>
      </el-form-item>
      <el-alert :closable="false" show-icon type="info">
        <template #title>提交后进「统一待办」：先由医务科审核临床合理性，再由财务科审批金额；两级签完才可在欠费管控页核销</template>
      </el-alert>
    </el-form>
    <template #footer>
      <el-button @click="close">取消</el-button>
      <el-button :loading="submitting" type="primary" @click="submit">提交审批</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {upsertArrearsDisposal} from '@/api/inpatientSettlement';

// 处置方式文案以 ArrearsDisposalTypeEnum 为唯一来源（1 挂账待追缴 / 2 疾病应急救助基金 / 3 院内减免）
const disposalTypes = [
  {value: 1, label: '挂账待追缴'},
  {value: 2, label: '疾病应急救助基金'},
  {value: 3, label: '院内减免'},
];

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: () => ({})},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const formRef = ref(null);
const loading = ref(false);
const submitting = ref(false);
const form = reactive({disposalType: null, applyAmount: null, reason: ''});
const maxAmount = computed(() => Math.max(Number(props.row.arrearsAmount || 0), 0.01));
const rules = {
  disposalType: [{required: true, message: '请选择处置方式', trigger: 'change'}],
  applyAmount: [{required: true, message: '请填写申请金额', trigger: 'blur'}],
  reason: [{required: true, message: '请填写申请理由', trigger: 'blur'}],
};
const fmt = (v) => (v == null ? '0.00' : Number(v).toFixed(2));

watch(() => props.modelValue, (visible) => {
  if (!visible) {
    return;
  }
  // 默认整笔欠费处置，申请人可往下改（改大由后端按当前欠费额拦）
  Object.assign(form, {
    disposalType: props.row.greenChannel ? 2 : 1,
    applyAmount: Number(props.row.arrearsAmount || 0),
    reason: '',
  });
  formRef.value?.clearValidate();
});

const close = () => emit('update:modelValue', false);

const submit = async () => {
  await formRef.value.validate();
  if (Number(form.applyAmount) > maxAmount.value) {
    ElMessage.warning('申请金额不能超过当前欠费额');
    return;
  }
  submitting.value = true;
  try {
    const res = await upsertArrearsDisposal({
      admissionId: props.row.admissionId,
      applyAmount: form.applyAmount,
      disposalType: form.disposalType,
      reason: form.reason.trim(),
    });
    if (res.code === 200) {
      ElMessage.success('处置申请已提交审批');
      close();
      emit('saved');
    } else {
      ElMessage.error(res.message || '提交失败');
    }
  } catch (e) {
    console.error(e);
  } finally {
    submitting.value = false;
  }
};
</script>
