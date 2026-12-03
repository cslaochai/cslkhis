<template>
  <el-dialog
      :model-value="modelValue"
      title="借出登记"
      width="560px"
      @update:model-value="(v) => emit('update:modelValue', v)"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
      <el-form-item label="物品类别" prop="itemType">
        <el-select v-model="form.itemType" class="!w-full" placeholder="请选择物品类别">
          <el-option v-for="t in ITEM_TYPES" :key="t.value" :label="t.label" :value="t.value"/>
        </el-select>
      </el-form-item>

      <el-form-item label="物品编号">
        <el-input v-model="form.itemName" maxlength="100" placeholder="如：3 号轮椅"/>
      </el-form-item>

      <el-form-item label="借用人" prop="borrowerName">
        <el-input v-model="form.borrowerName" maxlength="50" placeholder="借用人姓名"/>
      </el-form-item>

      <el-form-item label="手机号">
        <el-input v-model="form.borrowerPhone" maxlength="20" placeholder="选填，列表展示会脱敏"/>
      </el-form-item>

      <el-form-item label="证件号">
        <el-input v-model="form.borrowerCertNo" maxlength="40" placeholder="选填，列表展示会脱敏"/>
      </el-form-item>

      <el-form-item label="押金（元）">
        <el-input-number v-model="form.depositAmount" :min="0" :precision="2" :step="10" class="!w-full"/>
      </el-form-item>

      <el-form-item label="应归还">
        <el-date-picker v-model="form.dueTime" class="!w-full" placeholder="选填，超过即标记超期"
                        type="datetime" value-format="YYYY-MM-DD HH:mm:ss"/>
      </el-form-item>

      <el-form-item label="备注">
        <el-input v-model="form.remark" :rows="2" maxlength="500" placeholder="选填" show-word-limit
                  type="textarea"/>
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button :loading="saving" type="primary" @click="submit">确认借出</el-button>
      <el-button @click="emit('update:modelValue', false)">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {borrowLoan} from '@/api/frontdesk';

const ITEM_TYPES = [
  {value: 1, label: '轮椅'},
  {value: 2, label: '平车'},
  {value: 3, label: '拐杖'},
  {value: 4, label: '雨伞'},
  {value: 5, label: '充电宝'},
  {value: 6, label: '小件寄存'},
  {value: 9, label: '其他'},
];

const props = defineProps({
  modelValue: {type: Boolean, default: false},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const formRef = ref();
const saving = ref(false);
const form = reactive({});

const rules = {
  itemType: [{required: true, message: '请选择物品类别', trigger: 'change'}],
  borrowerName: [{required: true, message: '请填写借用人', trigger: 'blur'}],
};

const reset = () => {
  Object.assign(form, {
    itemType: null,
    itemName: '',
    borrowerName: '',
    borrowerPhone: '',
    borrowerCertNo: '',
    depositAmount: 0,
    dueTime: null,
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
    const res = await borrowLoan({
      itemType: form.itemType,
      itemName: form.itemName || undefined,
      borrowerName: form.borrowerName.trim(),
      borrowerPhone: form.borrowerPhone || undefined,
      borrowerCertNo: form.borrowerCertNo || undefined,
      depositAmount: form.depositAmount || 0,
      dueTime: form.dueTime || undefined,
      remark: form.remark || undefined,
    });
    ElMessage.success(res.message || '借出登记成功');
    emit('update:modelValue', false);
    emit('saved');
  } catch { /* 错误已由全局拦截器提示 */ } finally {
    saving.value = false;
  }
};
</script>
