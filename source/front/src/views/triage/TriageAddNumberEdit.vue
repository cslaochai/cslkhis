<template>
  <el-dialog
      :model-value="modelValue"
      title="分诊加号"
      width="620px"
      @update:model-value="(v) => emit('update:modelValue', v)"
  >
    <el-alert class="mb-3" :closable="false" show-icon type="info">
      加号只作用于<strong>当日</strong>已排班次，需医生同意后操作；加号后患者到挂号收费窗口缴费，分诊台不收款。
    </el-alert>

    <el-form label-width="86px">
      <el-form-item label="科室" required>
        <DeptTreeSelect v-model="form.deptId" mode="LEAF" placeholder="选择科室" width="100%"
                        @change="onDeptChange"/>
      </el-form-item>

      <el-form-item label="号源" required>
        <el-select v-model="form.scheduleId" :disabled="!schedules.length" :loading="scheduleLoading"
                   class="!w-full" placeholder="请选择当日号源">
          <el-option
              v-for="s in schedules"
              :key="s.id"
              :label="`${s.doctorName} | ${s.roomName || '诊室待定'} | ${s.startTime}-${s.endTime} | 余号:${s.availableSource}`"
              :value="s.id"
          />
        </el-select>
        <div v-if="form.deptId && !schedules.length && !scheduleLoading" class="mt-1 text-xs text-slate-400">
          该科室今日无可加号班次
        </div>
      </el-form-item>

      <el-form-item label="时段">
        <el-select v-model="form.slotId" :disabled="!slots.length" clearable class="!w-full"
                   placeholder="可选：按半小时段占号">
          <el-option
              v-for="s in slots"
              :key="s.id"
              :disabled="s.status !== 1"
              :label="`${s.startTime}-${s.endTime}（余 ${s.availableSource}）`"
              :value="s.id"
          />
        </el-select>
      </el-form-item>

      <el-form-item label="患者" required>
        <AppointmentPatientSelect v-model="form.patientId" @select="onPatientSelect" @clear="onPatientClear"/>
      </el-form-item>

      <el-form-item label="加号原因" required>
        <el-input v-model="form.reason" maxlength="80" placeholder="如：医生同意加号 / 远道患者 / 复诊加号"
                  show-word-limit/>
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button :loading="saving" type="primary" @click="submit">确认加号</el-button>
      <el-button @click="emit('update:modelValue', false)">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import DeptTreeSelect from '@/components/his/DeptTreeSelect.vue';
import AppointmentPatientSelect from '@/components/his/AppointmentPatientSelect.vue';
import {createAddNumberRegistration, getAvailableSchedule, getScheduleSlots} from '@/api/appoint';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  /** 页面当前诊区/科室，作为弹框默认科室 */
  seedDeptId: {type: [String, Number], default: null},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const saving = ref(false);
const scheduleLoading = ref(false);
const schedules = ref([]);
const slots = ref([]);
const form = reactive({deptId: null, scheduleId: null, slotId: null, patientId: null, patientName: '', reason: ''});

const loadSchedules = async () => {
  schedules.value = [];
  form.scheduleId = null;
  slots.value = [];
  if (!form.deptId) return;
  scheduleLoading.value = true;
  try {
    const res = await getAvailableSchedule(form.deptId, today());
    // 只保留当日班次：加号不允许跨日，后端也会拦，前端先收窄候选
    schedules.value = (res.data || []).filter((s) => s.scheduleDate === today());
  } catch { /* 错误已由全局拦截器提示 */ } finally {
    scheduleLoading.value = false;
  }
};

const loadSlots = async (scheduleId) => {
  slots.value = [];
  form.slotId = null;
  if (!scheduleId) return;
  try {
    const res = await getScheduleSlots(scheduleId);
    slots.value = res.data || [];
  } catch { /* 忽略：无段排班走整班次加号 */ }
};

const onDeptChange = () => loadSchedules();
const onScheduleChange = (v) => loadSlots(v);
const onPatientSelect = (p) => {
  form.patientName = p?.patientName || '';
};
const onPatientClear = () => {
  form.patientName = '';
};

watch(() => form.scheduleId, (v) => onScheduleChange(v));

watch(() => props.modelValue, (v) => {
  if (!v) return;
  Object.assign(form, {deptId: props.seedDeptId || null, scheduleId: null, slotId: null, patientId: null, patientName: '', reason: ''});
  schedules.value = [];
  slots.value = [];
  if (form.deptId) loadSchedules();
});

function today() {
  const d = new Date();
  const p = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
}

const submit = async () => {
  if (!form.deptId) return ElMessage.warning('请选择科室');
  if (!form.scheduleId) return ElMessage.warning('请选择当日号源');
  if (!form.patientId) return ElMessage.warning('请选择患者');
  if (!form.reason.trim()) return ElMessage.warning('请填写加号原因');

  saving.value = true;
  try {
    const res = await createAddNumberRegistration({
      patientId: form.patientId,
      scheduleId: form.scheduleId,
      slotId: form.slotId || undefined,
      reason: form.reason.trim(),
    });
    ElMessage.success(res.message || '加号成功，请患者到收费窗口缴费');
    emit('update:modelValue', false);
    emit('saved');
  } catch { /* 错误已由全局拦截器统一提示 */ } finally {
    saving.value = false;
  }
};
</script>
