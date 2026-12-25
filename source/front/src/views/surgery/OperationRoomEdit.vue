<template>
  <!-- 新增与编辑共用一张表单（后端同一个 upsert，row 为空走新增） -->
  <el-dialog v-model="visible" :title="form.id ? '编辑手术间' : '新增手术间'" width="560px">
    <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
      <el-form-item label="编码" prop="roomCode">
        <el-input v-model="form.roomCode" maxlength="32" placeholder="如 OR07"/>
      </el-form-item>
      <el-form-item label="名称" prop="roomName">
        <el-input v-model="form.roomName" maxlength="64" placeholder="如 7号手术间"/>
      </el-form-item>
      <el-form-item label="位置" prop="location">
        <el-input v-model="form.location" maxlength="100" placeholder="如 外科楼3层东区"/>
      </el-form-item>
      <el-form-item label="排序" prop="sortOrder">
        <el-input-number v-model="form.sortOrder" :max="999" :min="1" controls-position="right" style="width: 140px;"/>
        <span class="ml-2 text-[12px] text-slate-400">排台总表的列序，小的排前</span>
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-radio-group v-model="form.status">
          <el-radio :value="1">启用</el-radio>
          <el-radio :value="0">停用</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="备注" prop="remark">
        <el-input v-model="form.remark" :rows="2" placeholder="可空" type="textarea"/>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button v-perm="'ipd:surgery:roomMaintain'" :loading="submitting" type="primary" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, nextTick, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {saveOperationRoom} from '@/api/inpatientOperation';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 编辑传当前行；为空表示新增
  row: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const formRef = ref(null);
const submitting = ref(false);
const form = reactive({
  id: '',
  roomCode: '',
  roomName: '',
  location: '',
  sortOrder: 1,
  status: 1,
  remark: '',
});

const rules = {
  roomCode: [{required: true, message: '请输入手术间编码', trigger: 'blur'}],
  roomName: [{required: true, message: '请输入手术间名称', trigger: 'blur'}],
};

watch(visible, async (open) => {
  if (!open) return;
  const row = props.row;
  form.id = row?.id || '';
  form.roomCode = row?.roomCode || '';
  form.roomName = row?.roomName || '';
  form.location = row?.location || '';
  form.sortOrder = row?.sortOrder ?? 1;
  form.status = row?.status ?? 1;
  form.remark = row?.remark || '';
  await nextTick();
  formRef.value?.clearValidate();
});

const submit = async () => {
  try {
    await formRef.value.validate();
  } catch {
    return;
  }
  submitting.value = true;
  try {
    await saveOperationRoom({
      id: form.id || undefined,
      roomCode: form.roomCode.trim(),
      roomName: form.roomName.trim(),
      location: form.location.trim() || undefined,
      sortOrder: form.sortOrder,
      status: form.status,
      remark: form.remark.trim() || undefined,
    });
    ElMessage.success(form.id ? '手术间已保存' : '手术间已新增');
    visible.value = false;
    emit('saved');
  } catch (error) {
    console.error('保存手术间失败', error);
  } finally {
    submitting.value = false;
  }
};
</script>