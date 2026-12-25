<template>
  <el-dialog
      :model-value="modelValue"
      :title="source === 'window' ? '窗口受理慢特病申请' : '慢特病待遇申请'"
      width="720px"
      data-testid="chronic-apply-dialog"
      @update:model-value="v => emit('update:modelValue', v)"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
      <el-row :gutter="16">
        <el-col :span="12">
          <el-form-item label="患者" prop="patientId">
            <PatientSelect
                v-model="form.patientId"
                :selected-patient="patientEcho"
                :disabled="!!fixedPatient"
                data-testid="chronic-apply-patient"
                @select="onPatientSelect"
            />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="病种" prop="catalogId">
            <el-select v-model="form.catalogId" filterable style="width: 100%" data-testid="chronic-apply-disease">
              <el-option
                  v-for="d in catalogs"
                  :key="d.id"
                  :label="`${d.diseaseName}（${d.diseaseCode}）`"
                  :value="d.id"
              />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="诊断日期" prop="certifyDate">
            <el-date-picker
                v-model="form.certifyDate"
                type="date"
                value-format="YYYY-MM-DD"
                style="width: 100%"
                data-testid="chronic-apply-date"
            />
          </el-form-item>
        </el-col>
        <template v-if="source === 'window'">
          <el-col :span="12">
            <el-form-item label="诊断科室">
              <el-input v-model="form.certifyDeptName" maxlength="100" data-testid="chronic-apply-dept"/>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="诊断医师">
              <el-input v-model="form.certifyDoctorName" maxlength="64" data-testid="chronic-apply-doctor"/>
            </el-form-item>
          </el-col>
        </template>
        <el-col :span="24">
          <el-form-item label="诊断依据" prop="certifyBasis">
            <el-input
                v-model="form.certifyBasis"
                type="textarea"
                :rows="4"
                placeholder="病历摘要、检验检查结果或出院小结"
                data-testid="chronic-apply-basis"
            />
          </el-form-item>
        </el-col>
        <el-col :span="24">
          <el-form-item label="备注">
            <el-input v-model="form.remark" type="textarea" :rows="2" data-testid="chronic-apply-remark"/>
          </el-form-item>
        </el-col>
      </el-row>
    </el-form>
    <template #footer>
      <el-button @click="emit('update:modelValue', false)">取消</el-button>
      <el-button type="primary" :loading="submitting" data-testid="chronic-apply-submit" @click="submit">提交</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import PatientSelect from './PatientSelect.vue';
import {
  getChronicCatalogSelectList,
  submitDoctorChronicApply,
  acceptWindowChronicApply
} from '@/api/insuranceChronic';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  source: {type: String, default: 'doctor'},
  patient: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const formRef = ref();
const submitting = ref(false);
const catalogs = ref([]);
const today = () => {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
};
const emptyForm = () => ({
  patientId: null,
  patientName: '',
  patientNo: '',
  catalogId: null,
  certifyDate: today(),
  certifyBasis: '',
  certifyDeptName: '',
  certifyDoctorName: '',
  remark: '',
});
const form = ref(emptyForm());
const rules = {
  patientId: [{required: true, message: '请选择患者', trigger: 'change'}],
  catalogId: [{required: true, message: '请选择病种', trigger: 'change'}],
  certifyDate: [{required: true, message: '请选择诊断日期', trigger: 'change'}],
  certifyBasis: [{required: true, message: '请填写诊断依据', trigger: 'blur'}],
};

const fixedPatient = computed(() => props.patient);
const patientEcho = computed(() => {
  const p = props.patient;
  if (!p?.patientId) return null;
  return {id: p.patientId, patientName: p.patientName, patientNo: p.patientNo};
});

watch(() => props.modelValue, async (open) => {
  if (!open) return;
  form.value = emptyForm();
  if (props.patient) {
    form.value.patientId = props.patient.patientId;
    form.value.patientName = props.patient.patientName;
    form.value.patientNo = props.patient.patientNo;
  }
  if (!catalogs.value.length) {
    try {
      const res = await getChronicCatalogSelectList();
      catalogs.value = res.data || [];
    } catch (e) {
      console.error('加载慢特病病种失败', e);
    }
  }
});

const onPatientSelect = (p) => {
  form.value.patientName = p?.patientName || '';
  form.value.patientNo = p?.patientNo || '';
};

const submit = async () => {
  const valid = await formRef.value.validate().catch(() => false);
  if (!valid) return;
  submitting.value = true;
  try {
    const payload = {
      patientId: form.value.patientId,
      catalogId: form.value.catalogId,
      certifyDate: form.value.certifyDate,
      certifyBasis: form.value.certifyBasis,
      remark: form.value.remark || undefined,
    };
    if (props.source === 'window') {
      payload.certifyDeptName = form.value.certifyDeptName || undefined;
      payload.certifyDoctorName = form.value.certifyDoctorName || undefined;
      await acceptWindowChronicApply(payload);
    } else {
      await submitDoctorChronicApply(payload);
    }
    ElMessage.success('已提交');
    emit('update:modelValue', false);
    emit('saved');
  } catch (e) {
    if (e?.code) console.error('慢特病申请提交失败', e);
  } finally {
    submitting.value = false;
  }
};
</script>
