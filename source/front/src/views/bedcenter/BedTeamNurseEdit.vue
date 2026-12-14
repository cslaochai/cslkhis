<template>
  <el-dialog v-model="visible" title="指定责任护士" width="480px">
    <el-form ref="formRef" :model="form" :rules="rules" label-width="96px" size="small">
      <el-form-item label="床位">
        <span class="text-sm font-medium text-slate-700">{{ row?.wardName }} · {{ row?.bedNo }} 床</span>
      </el-form-item>
      <el-form-item label="责任护士" prop="nurseId">
        <el-select v-model="form.nurseId" class="!w-full" filterable placeholder="搜索护理岗姓名">
          <el-option v-for="e in nurses" :key="e.id" :label="staffOptionLabel(e.empName, e.deptName)" :value="e.id"/>
        </el-select>
      </el-form-item>
      <el-form-item label="班次">
        <el-radio-group v-model="form.shift">
          <el-radio :value="0">不限</el-radio>
          <el-radio :value="1">白班</el-radio>
          <el-radio :value="2">夜班</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="form.remark" maxlength="500" placeholder="交接说明等"/>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button :loading="submitting" type="primary" @click="submit">保存</el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 单张床指定责任护士（表单态与提交在本组件；候选护士只这里用，组件内自加载）
 */
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {getEmployeeList} from '@/api/system';
import {upsertNurseBed} from '@/api/bedTeam';
import {staffOptionLabel, STAFF_TYPE_NURSE} from '@/lib/staffLabel';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 床位对照行（含 bedId / bedNo / wardId / wardName）
  row: {type: Object, default: null},
  // 当前病区
  wardId: {type: [String, Number], default: null},
});

const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const formRef = ref();
const submitting = ref(false);
const nurses = ref([]);
const form = reactive({nurseId: null, shift: 0, remark: ''});

const rules = {
  nurseId: [{required: true, message: '请选择责任护士', trigger: 'change'}],
};

const loadNurses = async () => {
  if (nurses.value.length) return;
  try {
    const res = await getEmployeeList({staffType: STAFF_TYPE_NURSE, status: 1});
    nurses.value = res.data || [];
  } catch (e) {
    console.error('[医护包床] 加载护士失败', e);
  }
};

watch(visible, async (v) => {
  if (!v) return;
  Object.assign(form, {nurseId: null, shift: 0, remark: ''});
  formRef.value?.clearValidate();
  await loadNurses();
});

const submit = async () => {
  const ok = await formRef.value.validate().catch(() => false);
  if (!ok) return;
  const wardId = props.wardId || props.row?.wardId;
  if (!wardId || !props.row?.bedId) {
    ElMessage.warning('床位信息不完整，请刷新后重试');
    return;
  }
  submitting.value = true;
  try {
    await upsertNurseBed({
      wardId,
      bedIds: [props.row.bedId],
      nurseId: form.nurseId,
      shift: form.shift,
      remark: form.remark,
    });
    ElMessage.success('责任护士已保存');
    visible.value = false;
    emit('saved');
  } catch (e) {
    ElMessage.error(e?.message || '保存失败');
  } finally {
    submitting.value = false;
  }
};
</script>