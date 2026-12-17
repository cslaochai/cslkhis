<template>
  <!-- 手工补录：自带药/外院带药/紧急处置这类没有 HIS 处方的输液，患者与药名在这一步手录（不计输液费） -->
  <el-dialog v-model="visible" title="手工补录（无处方）" width="520px">
    <el-alert :closable="false" class="mb-3" title="这里不核对处方与缴费，只用于自带药/外院带药；有处方的患者请在「待接单」里签到。"
              type="warning"/>
    <el-form label-width="100px">
      <el-form-item label="座位">
        <el-select v-model="form.seatId" data-testid="ir-admit-seat" filterable placeholder="选空闲座位"
                   style="width:220px">
          <el-option v-for="s in freeSeats" :key="s.id" :label="`${s.seatNo}（${s.area}）`" :value="s.id"/>
        </el-select>
      </el-form-item>
      <el-form-item label="患者">
        <PatientSelect v-model="form.patientId" data-testid="ir-admit-patient" @select="onPatientSelect"/>
      </el-form-item>
      <el-form-item label="输注内容">
        <el-input v-model="form.drugSummary" :rows="2" data-testid="ir-admit-drug" placeholder="药名/规格/剂量"
                  type="textarea"/>
      </el-form-item>
      <el-form-item label="需要皮试">
        <el-switch v-model="form.needSkinTest" :active-value="1" :inactive-value="0"
                   data-testid="ir-admit-needtest"/>
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="form.remark"/>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button v-perm="'medtech:infusion:edit'" data-testid="ir-admit-save" type="primary" @click="saveAdmit">
        确认入座
      </el-button>
      <el-button data-testid="ir-admit-cancel" @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import PatientSelect from '@/components/his/PatientSelect.vue';
import {admitInfusion} from '@/api/infusionRoom';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 预选座位（可为空，弹框内自己选）
  seat: {type: Object, default: null},
  // 全部座位（组件内只取空闲的）
  seats: {type: Array, default: () => []},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});
const freeSeats = computed(() => (props.seats || []).filter((s) => s.seatStatus === 1));

const form = ref({});

watch(visible, (open) => {
  if (!open) return;
  form.value = {
    seatId: props.seat?.id || null,
    patientId: null,
    patientName: '',
    treatmentRecordId: null,
    drugSummary: '',
    needSkinTest: 0,
    remark: ''
  };
});

const onPatientSelect = (p) => {
  if (form.value)
    form.value.patientName = p?.patientName || '';
};

const saveAdmit = async () => {
  const f = form.value;
  if (!f.seatId) {
    ElMessage.warning('请选择座位');
    return;
  }
  if (!f.patientId) {
    ElMessage.warning('请先选患者');
    return;
  }
  if (!f.drugSummary.trim()) {
    ElMessage.warning('请填写输注内容摘要');
    return;
  }
  const res = await admitInfusion(f);
  if (res?.code === 200) {
    ElMessage.success(`已入座（单号 ${res.data?.infusionNo}）`);
    visible.value = false;
    emit('saved');
  }
};
</script>