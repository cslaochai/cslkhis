<template>
  <!-- 转住院：一次动作完成入院登记（途径=急诊）+ 急诊终态，不再"只翻状态不落入院"。
       床位不在分诊台选：急诊经常没床，床位由病区/床位中心后续分床，这里只定病区与入院医生。 -->
  <el-dialog v-model="visible" destroy-on-close title="急诊转住院（入院登记）" width="640px">
    <el-form :model="admitForm" label-position="left">
      <div class="grid grid-cols-2 gap-x-4">
        <el-form-item label="患者">
          <el-input :model-value="admitForm.patientName" disabled/>
        </el-form-item>
        <el-form-item label="入院途径">
          <el-input disabled model-value="急诊"/>
        </el-form-item>
        <el-form-item label="入院病区" required>
          <el-select v-model="admitForm.wardId" class="!w-full" filterable placeholder="选择病区">
            <el-option v-for="w in wards" :key="w.wardId" :label="w.wardName" :value="String(w.wardId)">
              <span>{{ w.wardName }}</span>
              <span :class="w.freeBeds > 0 ? 'text-emerald-500' : 'text-rose-500'" class="float-right text-xs">
                空闲 {{ w.freeBeds }}
              </span>
            </el-option>
          </el-select>
          <div v-if="isIcuWard" class="mt-1 text-xs text-amber-600 leading-5" data-testid="emg-admit-icu-hint">
            重症病区：此处只办入院登记（入院途径=急诊），床位先不占；提交后患者出现在「ICU 专科监护 → 待入科患者」，由 ICU 护士/医生分床入科。
          </div>
        </el-form-item>
        <el-form-item label="入院医生" required>
          <el-select v-model="admitForm.admitDoctorId" class="!w-full" filterable placeholder="搜索姓名或科室"
                      :fit-input-width="false">
            <el-option v-for="e in employees" :key="e.id" :label="staffOptionLabel(e.empName, e.deptName)"
                       :value="e.id"/>
          </el-select>
        </el-form-item>
      </div>
      <el-form-item label="入院诊断">
        <el-input v-model="admitForm.diagnosis" :rows="3" maxlength="500" placeholder="默认取急诊初步诊断，可修改"
                  show-word-limit type="textarea"/>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button :loading="admitSubmitting" type="success" @click="submitAdmit">确认入院登记</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {admitEmergency} from '@/api/emergency';
import {getEmployeeList} from '@/api/system';
import {staffOptionLabel, STAFF_TYPE_DOCTOR} from '@/lib/staffLabel';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null},
  // 病区名册由主页面加载一次（转入留观弹框共用同一份），子组件不许再拉一遍
  wards: {type: Array, default: () => []},
});

const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const admitSubmitting = ref(false);
const employees = ref([]);
const admitForm = ref({
  id: '',
  patientName: '',
  wardId: null,
  admitDoctorId: null,
  diagnosis: '',
});
const isIcuWard = computed(() => {
  const w = (props.wards || []).find((x) => String(x.wardId) === String(admitForm.value.wardId));
  return !!w && /ICU|重症/i.test(`${w.wardName || ''}${w.deptName || ''}`);
});

const loadEmployeesForAdmit = async () => {
  try {
    const res = await getEmployeeList({staffType: STAFF_TYPE_DOCTOR, status: 1});
    employees.value = (res.data?.records || res.data || []).map((e) => ({
      id: String(e.id),
      empName: e.empName,
      deptName: e.deptName || ''
    }));
  } catch {
    employees.value = [];
  }
};

watch(visible, async (open) => {
  if (!open)
    return;
  admitForm.value = {
    id: props.row?.id, patientName: props.row?.patientName, wardId: null,
    admitDoctorId: props.row?.doctorId || null, diagnosis: props.row?.diagnosis || '',
  };
  if (employees.value.length === 0)
    await loadEmployeesForAdmit();
});

const submitAdmit = async () => {
  if (!admitForm.value.wardId)
    return ElMessage.warning('请选择入院病区');
  if (!admitForm.value.admitDoctorId)
    return ElMessage.warning('请选择入院医生');
  admitSubmitting.value = true;
  try {
    // 不带 bedId：本次只办入院（病区 + 医生 + 诊断），床位留空由病区/床位中心分床
    const res = await admitEmergency({...admitForm.value});
    ElMessage.success(`转住院成功，入院登记已办理（入院ID ${res.data}）`);
    visible.value = false;
    emit('saved');
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    admitSubmitting.value = false;
  }
};
</script>