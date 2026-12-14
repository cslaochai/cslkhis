<template>
  <el-dialog v-model="visible" :title="form.id ? '编辑医疗组' : '新增医疗组'" width="760px">
    <el-form ref="formRef" :model="form" :rules="rules" label-width="96px" size="small">
      <div class="grid grid-cols-2 gap-x-4">
        <el-form-item label="组编码" prop="groupCode">
          <el-input v-model="form.groupCode" :disabled="!!form.id" maxlength="32" placeholder="如 CARD-A"/>
        </el-form-item>
        <el-form-item label="组名称" prop="groupName">
          <el-input v-model="form.groupName" maxlength="64" placeholder="如 心内一组"/>
        </el-form-item>
        <el-form-item label="科室" prop="deptId">
          <DeptTreeSelect v-model="form.deptId" mode="TREE" placeholder="选择科室" width="100%"/>
        </el-form-item>
        <el-form-item label="病区">
          <el-select v-model="form.wardId" class="!w-full" clearable placeholder="不选=跨病区收治" @change="onWardChange">
            <el-option v-for="w in wards" :key="w.wardId" :label="w.wardName" :value="w.wardId"/>
          </el-select>
        </el-form-item>
        <el-form-item label="主诊医师" prop="chiefDoctorId">
          <el-select v-model="form.chiefDoctorId" class="!w-full" filterable placeholder="搜索医生姓名">
            <el-option v-for="e in doctors" :key="e.id" :label="staffOptionLabel(e.empName, e.deptName)" :value="e.id"/>
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </div>

      <el-form-item label="包干床位">
        <div class="w-full rounded border border-slate-200 p-2">
          <p v-if="!form.wardId" class="py-2 text-center text-xs text-slate-400">先选择病区，再勾选该病区包干给本组的床位</p>
          <div v-else-if="!beds.length" class="py-2 text-center text-xs text-slate-400">该病区暂无床位</div>
          <el-checkbox-group v-else v-model="form.bedIds" class="flex flex-wrap gap-x-4 gap-y-1">
            <el-checkbox v-for="b in beds" :key="b.bedId" :value="b.bedId">{{ b.bedNo }} 床</el-checkbox>
          </el-checkbox-group>
        </div>
      </el-form-item>

      <el-form-item label="备注">
        <el-input v-model="form.remark" :rows="2" maxlength="500" show-word-limit type="textarea"/>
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
 * 医疗组编辑（新增与修改同一组件；表单态、校验、提交都在这里，父页面只控显隐）
 */
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import DeptTreeSelect from '@/components/his/DeptTreeSelect.vue';
import {getEmployeeList} from '@/api/system';
import {getInpatientBedList} from '@/api/inpatient';
import {getMedGroupDetail, upsertMedGroup} from '@/api/bedTeam';
import {staffOptionLabel, STAFF_TYPE_DOCTOR} from '@/lib/staffLabel';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 医疗组ID（空=新增）
  id: {type: [String, Number], default: null},
  // 默认病区（新增时带出当前查询的病区）
  wardId: {type: [String, Number], default: null},
  wards: {type: Array, default: () => []},
});

const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const formRef = ref();
const submitting = ref(false);
const doctors = ref([]);
const beds = ref([]);

const emptyForm = () => ({
  id: null,
  groupCode: '',
  groupName: '',
  deptId: null,
  wardId: props.wardId || null,
  chiefDoctorId: null,
  status: 1,
  bedIds: [],
  remark: '',
});
const form = reactive(emptyForm());

const rules = {
  groupCode: [{required: true, message: '请填写组编码', trigger: 'blur'}],
  groupName: [{required: true, message: '请填写组名称', trigger: 'blur'}],
  deptId: [{required: true, message: '请选择科室', trigger: 'change'}],
  chiefDoctorId: [{required: true, message: '请选择主诊医师', trigger: 'change'}],
};

const loadDoctors = async () => {
  if (doctors.value.length) return;
  try {
    const res = await getEmployeeList({staffType: STAFF_TYPE_DOCTOR, status: 1});
    doctors.value = res.data || [];
  } catch (e) {
    console.error('[医护包床] 加载医生失败', e);
  }
};

const loadBeds = async (wardId) => {
  beds.value = [];
  if (!wardId) return;
  try {
    const res = await getInpatientBedList({wardId});
    beds.value = res.data || [];
  } catch (e) {
    console.error('[医护包床] 加载床位失败', e);
  }
};

const onWardChange = (val) => {
  form.bedIds = [];
  loadBeds(val);
};

const reset = async () => {
  Object.assign(form, emptyForm());
  formRef.value?.clearValidate();
  await loadDoctors();
  await loadBeds(form.wardId);
  if (props.id) {
    const res = await getMedGroupDetail(props.id);
    const d = res.data || {};
    Object.assign(form, {
      id: d.id,
      groupCode: d.groupCode || '',
      groupName: d.groupName || '',
      deptId: d.deptId,
      wardId: d.wardId || null,
      chiefDoctorId: d.chiefDoctorId,
      status: d.status ?? 1,
      remark: d.remark || '',
      bedIds: [],
    });
    await loadBeds(form.wardId);
    form.bedIds = d.bedIds || [];
  }
};

watch(visible, (v) => {
  if (v) {
    reset().catch((e) => {
      console.error('[医护包床] 回显医疗组失败', e);
      ElMessage.error('加载医疗组失败');
    });
  }
});

const submit = async () => {
  const ok = await formRef.value.validate().catch(() => false);
  if (!ok) return;
  submitting.value = true;
  try {
    await upsertMedGroup({
      id: form.id,
      groupCode: form.groupCode,
      groupName: form.groupName,
      deptId: form.deptId,
      wardId: form.wardId,
      chiefDoctorId: form.chiefDoctorId,
      status: form.status,
      bedIds: form.bedIds,
      remark: form.remark,
    });
    ElMessage.success('医疗组已保存');
    visible.value = false;
    emit('saved');
  } catch (e) {
    ElMessage.error(e?.message || '保存失败');
  } finally {
    submitting.value = false;
  }
};
</script>