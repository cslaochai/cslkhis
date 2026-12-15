<template>
  <el-dialog v-model="visible" :title="editing ? '修改术式码' : '新增术式码'" width="560px">
    <el-form label-width="110px">
      <el-form-item label="手术操作编码" required>
        <el-input
            v-model="form.opCode"
            :disabled="editing"
            :placeholder="editing ? '编码是手术申请的锚点，不允许修改' : 'ICD-9-CM-3 编码，如 47.0901'"
            data-testid="icd9-form-code"
            maxlength="32"
        />
      </el-form-item>
      <el-form-item label="手术操作名称" required>
        <el-input v-model="form.opName" data-testid="icd9-form-name" maxlength="300" placeholder="下拉里显示的名称"/>
      </el-form-item>
      <el-form-item label="章节">
        <el-input-number v-model="form.opCategory" :max="99" :min="0" class="!w-full" controls-position="right"
                         placeholder="ICD-9-CM-3 大类，如 47"/>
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
        title="编码不允许修改：手术申请单按编码回查术式，改码会让同一术式出现两条不同名称。要换码请停用这一条、再新增一条。"
        type="info"
    />
    <template #footer>
      <el-button :loading="saving" data-testid="icd9-submit" type="primary" @click="submit">保存</el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {upsertIcd9cm3} from '@/api/system';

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
  opCode: '',
  opName: '',
  opCategory: null,
  codeStd: 1,
  sortOrder: 0,
  status: 1,
  remark: '',
});
const reset = (row) => {
  form.id = row?.id || null;
  form.opCode = row?.opCode || '';
  form.opName = row?.opName || '';
  form.opCategory = row?.opCategory ?? null;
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
  if (!form.opCode.trim()) {
    ElMessage.warning('请填写手术操作编码');
    return;
  }
  if (!form.opName.trim()) {
    ElMessage.warning('请填写手术操作名称');
    return;
  }
  saving.value = true;
  try {
    await upsertIcd9cm3({
      id: form.id || undefined,
      opCode: form.opCode.trim(),
      opName: form.opName.trim(),
      opCategory: form.opCategory ?? undefined,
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
