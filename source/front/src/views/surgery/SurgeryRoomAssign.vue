<template>
  <!-- 排台 -->
  <el-dialog v-model="visible" data-testid="p4-op-schedule-dialog" title="手术室排台" width="620px">
    <div v-if="scheduleTarget" v-loading="candidatesLoading" class="space-y-3">
      <div class="rounded border border-slate-200 bg-slate-50 p-3 text-sm">
        <div class="text-slate-900">
          {{ text(scheduleTarget.patientName) }}（{{ text(scheduleTarget.admissionNo) }}）
          <el-tag v-if="scheduleTarget.isEmergency === 1" class="ml-2" size="small" type="danger">急诊</el-tag>
        </div>
        <div class="mt-1 text-slate-700">
          {{ text(scheduleTarget.plannedOperationName) }} ·
          {{ text(scheduleTarget.operationLevelText) }}手术 ·
          {{ text(scheduleTarget.anesthesiaTypeText) }}
        </div>
        <div class="text-[12px] text-slate-500">
          申请科室：{{ text(scheduleTarget.applyDeptName) }} · 术前诊断：{{ text(scheduleTarget.preopDiagnosis) }}
        </div>
      </div>
      <el-form label-width="100px">
        <el-form-item label="手术间" required>
          <!-- 禁 allow-create：手术间是主数据（sys_operation_room），自由输入会造出
               「【P4】1号手术间」「OR-3」这类对不上主数据的脏值，排台总表只能把它们
               全塞进「未登记手术间」兜底桶。历史脏值在本下拉里仍会原样显示（EP 找不到
               label 就显示 value），改期时顺手改成规范名称即可。 -->
          <el-select
              v-model="scheduleForm.operationRoom"
              class="!w-full"
              data-testid="p4-op-schedule-room"
              default-first-option
              filterable
              placeholder="选择手术间"
          >
            <el-option v-for="r in rooms" :key="r" :label="r" :value="r"/>
          </el-select>
        </el-form-item>
        <el-form-item label="计划开始" required>
          <el-date-picker
              v-model="scheduleForm.plannedStartTime"
              class="!w-full"
              data-testid="p4-op-schedule-start"
              placeholder="选择开始时间"
              type="datetime"
              value-format="YYYY-MM-DD HH:mm:ss"
          />
        </el-form-item>
        <el-form-item label="计划结束" required>
          <el-date-picker
              v-model="scheduleForm.plannedEndTime"
              class="!w-full"
              data-testid="p4-op-schedule-end"
              placeholder="选择结束时间"
              type="datetime"
              value-format="YYYY-MM-DD HH:mm:ss"
          />
        </el-form-item>
        <el-form-item label="主刀医师" required>
          <el-select
              v-model="scheduleForm.surgeonId"
              class="!w-full"
              data-testid="p4-op-schedule-surgeon"
              filterable
              :no-data-text="surgeonEmptyText"
              placeholder="选择主刀医师（申请科室 + 对应级别手术授权）"
          >
            <el-option
                v-for="e in surgeonList"
                :key="e.id"
                :label="staffLabel(e)"
                :value="String(e.id)"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="助手" :required="assistantRequired">
          <el-select
              v-model="scheduleForm.assistantIds"
              class="!w-full"
              clearable
              collapse-tags
              collapse-tags-tooltip
              data-testid="p4-op-schedule-assistant"
              filterable
              multiple
              :no-data-text="assistantEmptyText"
              :placeholder="assistantRequired ? '必选（三/四级手术至少 1 名助手）' : '可选（一/二级手术允许单人主刀）'"
          >
            <el-option
                v-for="e in assistantList"
                :key="e.id"
                :disabled="String(e.id) === String(scheduleForm.surgeonId)"
                :label="staffLabel(e)"
                :value="String(e.id)"
            />
          </el-select>
          <div v-if="legacyAssistantName" class="mt-1 text-[12px] text-slate-400">
            原记录为文本助手「{{ legacyAssistantName }}」，请改选具体医师
          </div>
        </el-form-item>
        <el-form-item label="麻醉医师">
          <el-select
              v-model="scheduleForm.anesthetistId"
              class="!w-full"
              clearable
              filterable
              :no-data-text="anesthetistEmptyText"
              placeholder="可空（麻醉医师 + 对应级别麻醉授权）"
          >
            <el-option v-for="e in anesthetistList" :key="e.id" :label="staffLabel(e)" :value="String(e.id)"/>
          </el-select>
        </el-form-item>
        <el-form-item label="巡回护士" required>
          <el-select
              v-model="scheduleForm.circulatingNurseId"
              class="!w-full"
              data-testid="p4-op-schedule-circulating"
              filterable
              placeholder="选择巡回护士（手术室护士，必选）"
          >
            <el-option
                v-for="e in nurseList"
                :key="e.id"
                :label="staffLabel(e)"
                :value="String(e.id)"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="洗手护士" required>
          <el-select
              v-model="scheduleForm.scrubNurseId"
              class="!w-full"
              data-testid="p4-op-schedule-scrub"
              filterable
              placeholder="选择洗手（器械）护士（手术室护士，必选）"
          >
            <el-option
                v-for="e in nurseList"
                :key="e.id"
                :label="staffLabel(e)"
                :value="String(e.id)"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="排台备注">
          <el-input v-model="scheduleForm.scheduleRemark" :rows="2" placeholder="可空" type="textarea"/>
        </el-form-item>
      </el-form>
    </div>
    <template #footer>
      <el-button v-perm="'ipd:surgery:schedule'" :loading="scheduleSubmitting" data-testid="p4-op-schedule-submit"
                 type="primary" @click="submitSchedule">
        确认排台
      </el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {getOperationScheduleCandidates, scheduleOperation} from '@/api/inpatientOperation';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 当前要排台/改期的那一条手术申请
  row: {type: Object, default: null},
  rooms: {type: Array, default: () => []},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const text = (v) => (v === null || v === undefined || v === '' ? '' : String(v));
const staffLabel = (e) => `${e.empName || e.id}${e.deptName ? '（' + e.deptName + '）' : ''}${e.outOfScope ? '·原记录' : ''}`;

const scheduleSubmitting = ref(false);
const candidatesLoading = ref(false);
const scheduleTarget = computed(() => props.row);
// 排台候选按当前申请单实时收口：主刀/助手=申请科室+手术授权，麻醉=角色10041+麻醉授权，护士=角色10042
const candidates = ref({surgeons: [], assistants: [], anesthetists: [], nurses: []});
const surgeonEmptyText = computed(() =>
    candidatesLoading.value ? '加载中…' : '申请科室暂无具备该级别手术授权的医师');
const assistantEmptyText = computed(() =>
    candidatesLoading.value ? '加载中…' : '申请科室暂无具备手术授权的医师');
const anesthetistEmptyText = computed(() =>
    candidatesLoading.value ? '加载中…' : '暂无具备该级别麻醉授权的麻醉医师');

const loadCandidates = async (applyId) => {
  candidatesLoading.value = true;
  try {
    const res = await getOperationScheduleCandidates(applyId);
    candidates.value = res.data || {surgeons: [], assistants: [], anesthetists: [], nurses: []};
  } catch (error) {
    console.error('加载排台人员候选失败:', error);
    candidates.value = {surgeons: [], assistants: [], anesthetists: [], nurses: []};
  } finally {
    candidatesLoading.value = false;
  }
};

/**
 * 候选收口后的历史值兜底：单据上原来是 A，而 A 不在当前候选里（调岗 / 授权到期），
 * 必须把 A 原样补进候选 —— 否则 el-select 找不到 label 会把一串雪花 id 显示出来，
 * 提交时仍原样回传，不会静默把人改掉。
 */
const withCurrent = (list, id, name) => {
  if (!id || !name) {
    return list;
  }
  if (list.some((e) => String(e.id) === String(id))) {
    return list;
  }
  return [{id: String(id), empName: name, outOfScope: true}, ...list];
};
const surgeonList = computed(() =>
    withCurrent(candidates.value.surgeons || [], scheduleTarget.value?.surgeonId, scheduleTarget.value?.surgeonName));
const anesthetistList = computed(() =>
    withCurrent(candidates.value.anesthetists || [], scheduleTarget.value?.anesthetistId, scheduleTarget.value?.anesthetistName));
const nurseList = computed(() => {
  const row = scheduleTarget.value;
  let list = candidates.value.nurses || [];
  list = withCurrent(list, row?.circulatingNurseId, row?.circulatingNurseName);
  list = withCurrent(list, row?.scrubNurseId, row?.scrubNurseName);
  return list;
});
// 助手：候选 + 当前已选但已不在候选里的历史 ID（姓名按顺序从快照取）
const assistantList = computed(() => {
  let list = candidates.value.assistants || [];
  const row = scheduleTarget.value;
  if (!row?.assistantIds) {
    return list;
  }
  const ids = String(row.assistantIds).split(',').filter(Boolean);
  const names = String(row.assistantName || '').split(',');
  ids.forEach((id, idx) => {
    if (!list.some((e) => String(e.id) === id)) {
      list = [{id, empName: names[idx] || id, outOfScope: true}, ...list];
    }
  });
  return list;
});
const legacyAssistantName = computed(() => {
  const row = scheduleTarget.value;
  return row && !row.assistantIds && row.assistantName ? row.assistantName : '';
});
// 三、四级手术必须有助手（后端 schedule 同口径校验）；一、二级允许单人主刀
const assistantRequired = computed(() => Number(scheduleTarget.value?.operationLevel) >= 3);

const scheduleForm = reactive({
  operationRoom: '',
  plannedStartTime: '',
  plannedEndTime: '',
  surgeonId: '',
  assistantIds: [],
  anesthetistId: '',
  circulatingNurseId: '',
  scrubNurseId: '',
  scheduleRemark: '',
});

watch(visible, async (open) => {
  if (!open || !props.row) return;
  const row = props.row;
  scheduleForm.operationRoom = row.operationRoom || '';
  scheduleForm.plannedStartTime = row.plannedStartTime || '';
  scheduleForm.plannedEndTime = row.plannedEndTime || '';
  scheduleForm.surgeonId = row.surgeonId || '';
  scheduleForm.assistantIds = row.assistantIds ? String(row.assistantIds).split(',').filter(Boolean) : [];
  // 四个排台人力字段必须**全部**回填：漏一个就是「改期时静默把那个人抹掉」——
  // 后端 schedule() 是整组覆盖写（setXxx(dto.getXxx())），不传就等于清空。
  scheduleForm.anesthetistId = row.anesthetistId || '';
  scheduleForm.circulatingNurseId = row.circulatingNurseId || '';
  scheduleForm.scrubNurseId = row.scrubNurseId || '';
  scheduleForm.scheduleRemark = row.scheduleRemark || '';
  await loadCandidates(row.id);
});

const submitSchedule = async () => {
  if (!scheduleTarget.value)
    return;
  if (!scheduleForm.operationRoom) {
    ElMessage.warning('请选择或输入手术间');
    return;
  }
  if (!scheduleForm.plannedStartTime || !scheduleForm.plannedEndTime) {
    ElMessage.warning('请选择计划开始与结束时间');
    return;
  }
  if (!scheduleForm.surgeonId) {
    ElMessage.warning('请选择主刀医师');
    return;
  }
  if (!scheduleForm.circulatingNurseId || !scheduleForm.scrubNurseId) {
    ElMessage.warning('巡回护士与洗手（器械）护士必须派人');
    return;
  }
  if (assistantRequired.value && !scheduleForm.assistantIds.length) {
    ElMessage.warning('三/四级手术至少需要 1 名助手');
    return;
  }
  scheduleSubmitting.value = true;
  try {
    await scheduleOperation({
      applyId: scheduleTarget.value.id,
      operationRoom: scheduleForm.operationRoom,
      plannedStartTime: scheduleForm.plannedStartTime,
      plannedEndTime: scheduleForm.plannedEndTime,
      surgeonId: scheduleForm.surgeonId,
      assistantIds: scheduleForm.assistantIds,
      anesthetistId: scheduleForm.anesthetistId || undefined,
      circulatingNurseId: scheduleForm.circulatingNurseId || undefined,
      scrubNurseId: scheduleForm.scrubNurseId || undefined,
      scheduleRemark: scheduleForm.scheduleRemark.trim() || undefined,
    });
    ElMessage.success('已占位：手术间与时段锁定，24 小时内需审批并定版');
    visible.value = false;
    emit('saved');
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    scheduleSubmitting.value = false;
  }
};
</script>