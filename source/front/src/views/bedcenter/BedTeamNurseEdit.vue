<template>
  <el-dialog v-model="visible" title="指定责任护士" width="480px">
    <el-form ref="formRef" :model="form" :rules="rules" label-width="96px" size="small">
      <el-form-item label="床位">
        <span class="text-sm font-medium text-slate-700">{{ row?.wardName }} · {{ row?.bedNo }} 床</span>
      </el-form-item>
      <el-form-item label="责任护士" prop="nurseId">
        <el-select v-model="form.nurseId" class="!w-full" filterable placeholder="搜索护理岗姓名">
          <el-option v-for="e in nurseOptions" :key="e.id" :label="staffOptionLabel(e.empName, e.deptName)" :value="e.id"/>
        </el-select>
      </el-form-item>
      <el-form-item label="班次">
        <el-radio-group v-model="form.shift" @change="onShiftChange">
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

/**
 * 该床某个班次已配的护士：列表行把三套班次摊成三组列，这里映射回班次
 */
const shiftNurse = (shift) => {
  if (shift === 1) return {id: props.row?.dayNurseId ?? null, name: props.row?.dayNurseName || ''};
  if (shift === 2) return {id: props.row?.nightNurseId ?? null, name: props.row?.nightNurseName || ''};
  return {id: props.row?.nurseId ?? null, name: props.row?.nurseName || ''};
};

/**
 * 打开时落在「已经配了人」的那一套：不限 → 白班 → 夜班。
 * 三套都空才停在「不限」的空表单 —— 那张床确实没有责任护士。
 */
const configuredShift = () => {
  const hit = [0, 1, 2].find((s) => shiftNurse(s).id != null);
  return hit == null ? 0 : hit;
};

/** 行数据与候选的 id 可能一个是数字一个是字符串，统一成候选里的那个值，否则下拉显示不出姓名 */
const adoptNurseId = (id) => {
  if (id == null) return null;
  const match = nurses.value.find((e) => String(e.id) === String(id));
  return match ? match.id : id;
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

/** 已配护士停用/转岗后不在候选里：补一条占位项，否则下拉会渲染成 ID 或空白 */
const currentNurseFallback = computed(() => {
  if (form.nurseId == null) return null;
  if (nurses.value.some((e) => String(e.id) === String(form.nurseId))) return null;
  return {id: form.nurseId, empName: shiftNurse(form.shift).name || '（原责任护士）', deptName: ''};
});

const nurseOptions = computed(() =>
    (currentNurseFallback.value ? [currentNurseFallback.value, ...nurses.value] : nurses.value));

/** 换班次即跟到该班次已配的人；该班次没人就清空，避免把上一套的人写进新班次 */
const onShiftChange = () => {
  form.nurseId = adoptNurseId(shiftNurse(form.shift).id);
};

watch(visible, async (v) => {
  if (!v) return;
  const shift = configuredShift();
  Object.assign(form, {nurseId: null, shift, remark: ''});
  formRef.value?.clearValidate();
  await loadNurses();
  form.nurseId = adoptNurseId(shiftNurse(shift).id);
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