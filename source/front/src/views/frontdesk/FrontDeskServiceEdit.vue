<template>
  <el-dialog
      :model-value="modelValue"
      title="服务登记"
      width="580px"
      @update:model-value="(v) => emit('update:modelValue', v)"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
      <el-form-item label="服务类型" prop="serviceType">
        <el-radio-group v-model="form.serviceType">
          <el-radio v-for="t in SERVICE_TYPES" :key="t.value" :value="t.value">{{ t.label }}</el-radio>
        </el-radio-group>
      </el-form-item>

      <el-form-item :label="itemDescLabel" prop="itemDesc">
        <el-input v-model="form.itemDesc" :rows="2" maxlength="500" :placeholder="itemDescPlaceholder"
                  show-word-limit type="textarea"/>
      </el-form-item>

      <el-form-item label="联系人">
        <el-input v-model="form.contactName" maxlength="50" placeholder="患者/家属姓名"/>
      </el-form-item>

      <el-form-item label="手机号">
        <el-input v-model="form.contactPhone" maxlength="20" placeholder="选填，列表展示会脱敏"/>
      </el-form-item>

      <template v-if="form.serviceType === 2">
        <el-form-item label="证明类型">
          <el-select v-model="form.certType" allow-create class="!w-full" filterable placeholder="诊断证明/病假条/病历复印">
            <el-option v-for="t in CERT_TYPES" :key="t" :label="t" :value="t"/>
          </el-select>
        </el-form-item>
        <el-form-item label="份数">
          <el-input-number v-model="form.copies" :min="1" :max="99" class="!w-full"/>
        </el-form-item>
      </template>

      <template v-if="form.serviceType === 3">
        <el-form-item label="报告号">
          <el-input v-model="form.reportNo" maxlength="64" placeholder="检验/检查报告号"/>
        </el-form-item>
        <el-form-item label="快递公司">
          <el-input v-model="form.expressCompany" maxlength="50" placeholder="邮寄时填写"/>
        </el-form-item>
        <el-form-item label="快递单号">
          <el-input v-model="form.expressNo" maxlength="64" placeholder="邮寄时填写"/>
        </el-form-item>
      </template>

      <el-form-item label="发生时间">
        <el-date-picker v-model="form.occurTime" class="!w-full" placeholder="默认当前时间"
                        type="datetime" value-format="YYYY-MM-DD HH:mm:ss"/>
      </el-form-item>

      <el-form-item label="备注">
        <el-input v-model="form.remark" :rows="2" maxlength="500" placeholder="选填" show-word-limit
                  type="textarea"/>
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button :loading="saving" type="primary" @click="submit">确认登记</el-button>
      <el-button @click="emit('update:modelValue', false)">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {registerService} from '@/api/frontdesk';

const SERVICE_TYPES = [
  {value: 1, label: '失物招领'},
  {value: 2, label: '证明盖章'},
  {value: 3, label: '报告补打/邮寄'},
  {value: 4, label: '陪诊/志愿者'},
];

const CERT_TYPES = ['诊断证明', '病假条', '病历复印', '其他证明'];

const props = defineProps({
  modelValue: {type: Boolean, default: false},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const formRef = ref();
const saving = ref(false);
const form = reactive({});

const rules = {
  serviceType: [{required: true, message: '请选择服务类型', trigger: 'change'}],
  itemDesc: [{required: true, message: '请填写事项内容', trigger: 'blur'}],
};

const itemDescLabel = computed(() => ({
  1: '失物描述',
  2: '证明名称',
  3: '报告名称',
  4: '陪诊事由',
}[form.serviceType] || '事项内容'));

const itemDescPlaceholder = computed(() => ({
  1: '物品特征、拾获/丢失地点',
  2: '如：门诊诊断证明（需医生已开具）',
  3: '如：胸部 CT 报告补打',
  4: '如：高龄老人全程陪诊',
}[form.serviceType] || '请填写事项内容'));

const reset = () => {
  Object.assign(form, {
    serviceType: 1,
    itemDesc: '',
    contactName: '',
    contactPhone: '',
    certType: '',
    copies: 1,
    reportNo: '',
    expressCompany: '',
    expressNo: '',
    occurTime: null,
    remark: '',
  });
  formRef.value?.clearValidate();
};

watch(() => props.modelValue, (v) => {
  if (v) reset();
});

const submit = async () => {
  await formRef.value.validate();
  saving.value = true;
  try {
    const res = await registerService({
      serviceType: form.serviceType,
      itemDesc: form.itemDesc.trim(),
      contactName: form.contactName || undefined,
      contactPhone: form.contactPhone || undefined,
      certType: form.serviceType === 2 ? (form.certType || undefined) : undefined,
      copies: form.serviceType === 2 ? (form.copies || 1) : undefined,
      reportNo: form.serviceType === 3 ? (form.reportNo || undefined) : undefined,
      expressCompany: form.serviceType === 3 ? (form.expressCompany || undefined) : undefined,
      expressNo: form.serviceType === 3 ? (form.expressNo || undefined) : undefined,
      occurTime: form.occurTime || undefined,
      remark: form.remark || undefined,
    });
    ElMessage.success(res.message || '登记成功');
    emit('update:modelValue', false);
    emit('saved');
  } catch { /* 错误已由全局拦截器提示 */ } finally {
    saving.value = false;
  }
};
</script>
