<template>
  <!-- 纸质签名核验登记：医师无电子证书时的替代凭证，只登记核验事实，不改病历电子签名状态 -->
  <!-- 表单类弹框豁免「点遮罩可关」：件号与核验说明是手录，误点遮罩会直接丢输入 -->
  <el-dialog v-model="visible" :close-on-click-modal="false" title="纸质签名核验登记" width="560px">
    <el-alert :closable="false" show-icon type="warning">
      <template #title>
        登记的是纸质签名核验凭证，不会把病历改成「已电子签名」。登记后归档按「纸质签名已核验」放行，纸质原件或扫描件须随病案保存。
      </template>
    </el-alert>
    <el-form ref="formRef" :model="form" :rules="rules" class="mt-3" label-width="100px">
      <el-form-item label="患者/病历">
          <span class="text-sm text-slate-700">
            {{ row?.patientName || '' }} / {{ row?.recordNo || row?.archiveNo || '' }}
          </span>
      </el-form-item>
      <el-form-item label="纸质件编号" prop="paperCertNo">
        <el-input v-model="form.paperCertNo" maxlength="64" placeholder="纸质病历号/档案号"
                  show-word-limit/>
      </el-form-item>
      <el-form-item label="核验说明" prop="remark">
        <el-input v-model="form.remark" :rows="3" maxlength="500" placeholder="核对纸质签名与系统内容一致的范围和结论"
                  show-word-limit type="textarea"/>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button :loading="loading" type="primary" @click="submit">登记核验</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {verifyPaperSign} from '@/api/archive';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 主页面传当前行：登记只需要归档单 id 与患者/病历号展示，不再二次取数
  row: {type: Object, default: null},
});

const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const loading = ref(false);
const formRef = ref(null);
const form = reactive({paperCertNo: '', remark: ''});
const rules = {
  paperCertNo: [{required: true, message: '请填写纸质签名件编号', trigger: 'blur'}],
  remark: [{required: true, message: '请填写核验说明', trigger: 'blur'}],
};

// 每次打开清空上一次的输入与校验痕迹（同一弹框连续登记不同患者）
watch(() => props.modelValue, (open) => {
  if (!open)
    return;
  form.paperCertNo = '';
  form.remark = '';
  formRef.value?.clearValidate();
});

const submit = async () => {
  if (!formRef.value)
    return;
  try {
    await formRef.value.validate();
  } catch {
    return;
  }
  loading.value = true;
  try {
    const res = await verifyPaperSign({
      archiveId: props.row?.id,
      paperCertNo: form.paperCertNo,
      remark: form.remark,
    });
    if (res.code === 200) {
      ElMessage.success('纸质签名核验登记成功');
      visible.value = false;
      emit('saved');
    }
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
  } finally {
    loading.value = false;
  }
};
</script>