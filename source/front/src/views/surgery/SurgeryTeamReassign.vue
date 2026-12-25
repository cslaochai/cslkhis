<template>
  <!-- 改派：只换人，不动手术间与时段 -->
  <el-dialog v-model="visible" data-testid="p4-op-reassign-dialog" title="改派手术人员" width="560px">
    <div v-if="row" v-loading="candidatesLoading" class="space-y-3">
      <div class="rounded border border-slate-200 bg-slate-50 p-3 text-sm">
        <div class="text-slate-900">
          {{ text(row.patientName) }}（{{ text(row.admissionNo) }}）
          <el-tag v-if="row.isEmergency === 1" class="ml-2" size="small" type="danger">急诊</el-tag>
        </div>
        <div class="mt-1 text-slate-700">
          {{ text(row.plannedOperationName) }} · {{ text(row.operationLevelText) }}手术
        </div>
        <div class="text-[12px] text-slate-500">
          {{ text(row.operationRoom) }} {{ fmtRange(row.plannedStartTime, row.plannedEndTime) }}
        </div>
      </div>

      <el-form label-width="96px">
        <el-form-item label="改派角色" required>
          <el-radio-group v-model="form.roleType" data-testid="p4-op-reassign-role">
            <el-radio v-for="r in roleOptions" :key="r.value" :value="r.value">{{ r.label }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="当前担任人">
          <span :class="currentName ? 'text-slate-900' : 'text-amber-600'"
                data-testid="p4-op-reassign-current">{{ currentName || '未派' }}</span>
        </el-form-item>
        <el-form-item v-if="form.roleType === 2 && assistantOptions.length" label="替换谁">
          <el-select v-model="form.oldEmployeeId" class="!w-full" clearable placeholder="不选则新增一名助手">
            <el-option v-for="a in assistantOptions" :key="a.id" :label="a.name" :value="a.id"/>
          </el-select>
        </el-form-item>
        <el-form-item label="改为" required>
          <el-select
              v-model="form.newEmployeeId"
              class="!w-full"
              data-testid="p4-op-reassign-new"
              filterable
              :no-data-text="poolEmptyText"
              :placeholder="poolPlaceholder"
          >
            <el-option
                v-for="e in pool"
                :key="e.id"
                :disabled="String(e.id) === String(currentId)"
                :label="staffLabel(e)"
                :value="String(e.id)"
            />
          </el-select>
        </el-form-item>
        <el-form-item v-if="consentRequired" label="患者知情同意" required>
          <el-checkbox v-model="form.consentReconfirmed" data-testid="p4-op-reassign-consent">
            已重新签署纸质手术同意书
          </el-checkbox>
          <div class="text-[12px] text-slate-500">换主刀即换术者，须重新取得患者或家属书面同意</div>
        </el-form-item>
        <el-form-item label="变更原因" required>
          <el-input
              v-model="form.reason"
              data-testid="p4-op-reassign-reason"
              :rows="3"
              maxlength="200"
              placeholder="例：临时急诊手术，不能上台"
              show-word-limit
              type="textarea"
          />
        </el-form-item>
      </el-form>
      <div class="text-[12px] text-slate-500">
        换人后本台术前核对作废，需重新核对；换主刀还需重新定版。
      </div>
    </div>
    <template #footer>
      <el-button v-perm="'ipd:surgery:reassign'" :loading="submitting" data-testid="p4-op-reassign-submit"
                 type="primary" @click="submit">
        确认改派
      </el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {getOperationScheduleCandidates, reassignOperationTeam} from '@/api/inpatientOperation';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const text = (v) => (v === null || v === undefined || v === '' ? '—' : v);
const fmtRange = (s, e) => {
  const f = (v) => (v ? String(v).slice(5, 16) : '');
  return s ? `${f(s)}~${f(e).slice(-5)}` : '';
};
// 只显示姓名 + 科室：sys_employee.title 目前铺的是码值（如「203」），拼进来等于把码值露给调度看
const staffLabel = (e) => (e.deptName ? `${e.empName}（${e.deptName}）` : e.empName);

/** 角色码值 = 后端 OperationTeamRoleEnum（1主刀 2助手 3麻醉 4巡回 5洗手） */
const roleOptions = [
  {value: 1, label: '主刀'},
  {value: 2, label: '助手'},
  {value: 3, label: '麻醉'},
  {value: 4, label: '巡回'},
  {value: 5, label: '洗手'},
];
const form = reactive({roleType: 1, newEmployeeId: '', oldEmployeeId: '', reason: '', consentReconfirmed: false});
const candidates = ref({surgeons: [], assistants: [], anesthetists: [], nurses: []});
const candidatesLoading = ref(false);
const submitting = ref(false);

/** 术前核对已完成（operationStatus=2）的台次换主刀，术中同意书已签，必须重新取得书面同意 */
const consentRequired = computed(() => form.roleType === 1 && Number(props.row?.operationStatus) === 2);

const currentName = computed(() => {
  const r = props.row || {};
  if (form.roleType === 1) return r.surgeonName;
  if (form.roleType === 2) return r.assistantName;
  if (form.roleType === 3) return r.anesthetistName;
  if (form.roleType === 4) return r.circulatingNurseName;
  return r.scrubNurseName;
});
const currentId = computed(() => {
  const r = props.row || {};
  if (form.roleType === 1) return r.surgeonId;
  if (form.roleType === 3) return r.anesthetistId;
  if (form.roleType === 4) return r.circulatingNurseId;
  if (form.roleType === 5) return r.scrubNurseId;
  return null;
});
const pool = computed(() => {
  if (form.roleType === 1) return candidates.value.surgeons || [];
  if (form.roleType === 2) return candidates.value.assistants || [];
  if (form.roleType === 3) return candidates.value.anesthetists || [];
  return candidates.value.nurses || [];
});
const poolPlaceholder = computed(() => {
  if (form.roleType === 1) return '选择主刀医师（本科室 + 术式/级别授权）';
  if (form.roleType === 2) return '选择助手（本科室 + 手术类授权）';
  if (form.roleType === 3) return '选择麻醉医师（麻醉授权覆盖本级别）';
  return '选择手术室护士';
});
const poolEmptyText = computed(() => {
  if (form.roleType === 1) return '本科室没有具备本术式授权的主刀候选人';
  if (form.roleType === 2) return '本科室没有取得手术类授权的医师';
  if (form.roleType === 3) return '没有覆盖本级别的麻醉医师';
  return '没有在岗手术室护士';
});
/** 助手名单是两条逗号串（id 与姓名逐位对应），替换时要先点人 */
const assistantOptions = computed(() => {
  const ids = String(props.row?.assistantIds || '').split(',').filter(Boolean);
  const names = String(props.row?.assistantName || '').split(',').filter(Boolean);
  return ids.map((id, i) => ({id, name: names[i] || id}));
});

const loadCandidates = async () => {
  if (!props.row?.id) return;
  candidatesLoading.value = true;
  try {
    const res = await getOperationScheduleCandidates(props.row.id);
    candidates.value = res.data || {surgeons: [], assistants: [], anesthetists: [], nurses: []};
  } catch (error) {
    // 业务错误已由全局拦截器提示
    console.error('加载改派候选人失败:', error);
  } finally {
    candidatesLoading.value = false;
  }
};

watch(() => props.modelValue, (open) => {
  if (!open) return;
  form.roleType = 1;
  form.newEmployeeId = '';
  form.oldEmployeeId = '';
  form.reason = '';
  form.consentReconfirmed = false;
  loadCandidates();
});
// 换角色要清空已选新人（候选人池整池换掉）
watch(() => form.roleType, () => {
  form.newEmployeeId = '';
  form.oldEmployeeId = '';
});

const submit = async () => {
  if (!form.newEmployeeId) {
    ElMessage.warning('请选择新的担任人');
    return;
  }
  if (!form.reason.trim()) {
    ElMessage.warning('请填写变更原因');
    return;
  }
  if (consentRequired.value && !form.consentReconfirmed) {
    ElMessage.warning('换主刀须先重新取得患者或家属书面同意并勾选');
    return;
  }
  submitting.value = true;
  try {
    const payload = {
      applyId: props.row.id,
      roleType: form.roleType,
      newEmployeeId: form.newEmployeeId,
      reason: form.reason.trim(),
    };
    if (form.roleType === 2 && form.oldEmployeeId) {
      payload.oldEmployeeId = form.oldEmployeeId;
    }
    if (form.consentReconfirmed) {
      payload.consentReconfirmed = 1;
    }
    const res = await reassignOperationTeam(payload);
    ElMessage.success(res.data || '已改派');
    visible.value = false;
    emit('saved');
  } catch (error) {
    // 业务错误已由全局拦截器提示
    console.error('改派失败:', error);
  } finally {
    submitting.value = false;
  }
};
</script>
