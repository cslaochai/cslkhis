<template>
  <el-dialog v-model="visible" :title="editing ? '修改诊断码' : '新增诊断码'" width="560px">
    <el-form label-width="100px">
      <el-form-item label="ICD 编码" required>
        <el-input
            v-model="form.icdCode"
            :disabled="editing"
            :placeholder="editing ? '编码是诊断的锚点，不允许修改' : 'ICD-10 编码，如 J18.9'"
            data-testid="icd10-form-code"
            maxlength="20"
        />
      </el-form-item>
      <el-form-item label="疾病名称" required>
        <el-input v-model="form.icdName" data-testid="icd10-form-name" maxlength="200" placeholder="下拉里显示的病名"/>
      </el-form-item>
      <el-form-item label="分类">
        <el-input v-model="form.icdCategory" maxlength="100" placeholder="章节名，如 呼吸系统疾病"/>
      </el-form-item>
      <el-form-item label="编码口径">
        <el-radio-group v-model="form.codeStd">
          <el-radio :value="1">医保版贯标码</el-radio>
          <el-radio :value="0">历史缩写码</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="排序">
        <el-input-number v-model="form.sortOrder" :min="0" class="!w-full" controls-position="right"/>
      </el-form-item>
      <el-form-item label="状态">
        <el-radio-group v-model="form.status">
          <el-radio :value="1">正常</el-radio>
          <el-radio :value="0">停用</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="form.remark" :rows="2" maxlength="500" placeholder="选填" show-word-limit type="textarea"/>
      </el-form-item>
    </el-form>
    <el-alert
        v-if="editing"
        :closable="false"
        class="mt-2"
        show-icon
        title="编码不允许修改：诊断按编码回查病名，改码会让同一诊断出现两条不同名称。要换码请停用这一条、再新增一条。"
        type="info"
    />
    <template #footer>
      <el-button :loading="saving" data-testid="icd10-submit" type="primary" @click="submit">保存</el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {upsertIcd10} from '@/api/system';

const props = defineProps({
  // v-model 控制显隐
  modelValue: {type: Boolean, default: false},
  // 当前编辑行：为空走新增
  row: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});
const saving = ref(false);
const editing = computed(() => !!props.row);

const form = reactive({
  id: null,
  icdCode: '',
  icdName: '',
  icdCategory: '',
  codeStd: 1,
  sortOrder: 0,
  status: 1,
  remark: '',
});
const reset = (row) => {
  form.id = row?.id || null;
  form.icdCode = row?.icdCode || '';
  form.icdName = row?.icdName || '';
  form.icdCategory = row?.icdCategory || '';
  form.codeStd = row?.codeStd ?? 1;
  form.sortOrder = row?.sortOrder ?? 0;
  form.status = row?.status ?? 1;
  form.remark = row?.remark || '';
};
watch(visible, (open) => {
  if (open) {
    reset(props.row);
  }
});

const submit = async () => {
  if (!form.icdCode.trim()) {
    ElMessage.warning('请填写 ICD 编码');
    return;
  }
  if (!form.icdName.trim()) {
    ElMessage.warning('请填写疾病名称');
    return;
  }
  saving.value = true;
  try {
    await upsertIcd10({
      id: form.id || undefined,
      icdCode: form.icdCode.trim(),
      icdName: form.icdName.trim(),
      icdCategory: form.icdCategory || undefined,
      codeStd: form.codeStd,
      sortOrder: form.sortOrder ?? undefined,
      status: form.status,
      remark: form.remark || undefined,
    });
    ElMessage.success('已保存');
    visible.value = false;
    emit('saved');
  } catch (e) {
    // 错误已由全局拦截器统一提示
    console.error(e);
  } finally {
    saving.value = false;
  }
};
</script>
