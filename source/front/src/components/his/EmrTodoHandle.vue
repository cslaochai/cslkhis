<template>
  <!-- 待办里就地处置门诊病历：补交 / 办结，一律不跳业务页。
       跳「病历列表 / 医生工作站」的老做法有两个硬伤：① 收件人常是科室上级、质控岗，
       他们没有医生站菜单，一跳就被守卫弹回工作台；② 病历可能早已提交（催办是快照），
       到了列表里根本查不到这张单——「点了处理，人说没东西可办」。
       所以这里把病历本身摊开：草稿就地补写并提交，已提交/已归档就地办结待办。 -->
  <div v-loading="loading" class="min-h-[140px]">
    <template v-if="record">
      <!-- 基本信息：一行放完，别做成四行 label-value 的白板 -->
      <div class="flex flex-wrap items-center gap-x-4 gap-y-1.5 rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-sm">
        <span class="font-semibold text-slate-800">{{ record.patientName }}</span>
        <span class="text-slate-500">
          {{ genderText }}{{ record.age != null ? ' · ' + record.age + '岁' : '' }}
        </span>
        <span class="text-slate-500">门诊号 {{ record.patientNo || '—' }}</span>
        <span class="text-slate-500">{{ record.visitDate || '—' }}</span>
        <span class="text-slate-500">{{ record.deptName || '—' }}</span>
        <span class="text-slate-500">经治 {{ record.doctorName || '—' }}</span>
        <span class="text-slate-500">病历号 {{ record.recordNo || '—' }}</span>
        <el-tag :type="recordStatusTagType(record.recordStatus)" effect="plain" size="small">
          {{ recordStatusText(record.recordStatus) }}
        </el-tag>
        <el-tag v-if="overdueDays" size="small" type="danger">超时 {{ overdueDays }} 天</el-tag>
      </div>

      <div v-if="reworkTip" class="mt-3 rounded-md border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-700">
        {{ reworkTip }}
      </div>

      <!-- 草稿且能补写：直接改、直接交。字段范围就是结诊必填那几项 + 门诊病历正文 -->
      <el-form v-if="editable" :model="form" class="mt-3" label-width="84px" size="small">
        <div class="grid grid-cols-2 gap-x-4">
          <el-form-item class="col-span-2" label="主诉" required>
            <el-input v-model="form.chiefComplaint" :rows="2" maxlength="500" show-word-limit type="textarea"/>
          </el-form-item>
          <el-form-item class="col-span-2" label="现病史" required>
            <el-input v-model="form.presentIllness" :rows="3" maxlength="2000" show-word-limit type="textarea"/>
          </el-form-item>
          <el-form-item label="过敏史" required>
            <el-input v-model="form.allergyHistory" maxlength="200"/>
          </el-form-item>
          <el-form-item label="既往史" required>
            <el-input v-model="form.pastHistory" maxlength="500"/>
          </el-form-item>
          <el-form-item label="个人史" required>
            <el-input v-model="form.personalHistory" maxlength="500"/>
          </el-form-item>
          <el-form-item label="家族史" required>
            <el-input v-model="form.familyHistory" maxlength="500"/>
          </el-form-item>
          <el-form-item label="婚育史">
            <el-input v-model="form.marriageHistory" maxlength="200"/>
          </el-form-item>
          <div class="flex gap-2">
            <el-form-item label="体温" required>
              <el-input v-model="form.temperature" placeholder="℃" style="width: 76px"/>
            </el-form-item>
            <el-form-item label="脉搏" label-width="52px">
              <el-input v-model="form.pulse" placeholder="次/分" style="width: 76px"/>
            </el-form-item>
            <el-form-item label="呼吸" label-width="52px">
              <el-input v-model="form.respiration" placeholder="次/分" style="width: 76px"/>
            </el-form-item>
          </div>
          <div class="flex gap-2">
            <el-form-item label="收缩压" required>
              <el-input v-model="form.systolicPressure" placeholder="mmHg" style="width: 76px"/>
            </el-form-item>
            <el-form-item label="舒张压" label-width="64px">
              <el-input v-model="form.diastolicPressure" placeholder="mmHg" style="width: 76px"/>
            </el-form-item>
          </div>
          <el-form-item class="col-span-2" label="专科检查">
            <el-input v-model="form.specialistExam" :rows="2" maxlength="1000" type="textarea"/>
          </el-form-item>
          <el-form-item class="col-span-2" label="辅助检查">
            <el-input v-model="form.auxiliaryExam" :rows="2" maxlength="1000" type="textarea"/>
          </el-form-item>
          <el-form-item class="col-span-2" label="诊断" required>
            <el-input v-model="form.diagnosis" maxlength="500"/>
          </el-form-item>
          <el-form-item label="诊断编码">
            <el-input v-model="form.diagnosisCode" maxlength="20" placeholder="ICD-10"/>
          </el-form-item>
          <el-form-item label="诊断名称">
            <el-input v-model="form.diagnosisName" maxlength="200"/>
          </el-form-item>
          <el-form-item class="col-span-2" label="处理意见">
            <el-input v-model="form.treatmentPlan" :rows="3" maxlength="1000" type="textarea"/>
          </el-form-item>
        </div>
      </el-form>

      <!-- 只读：不是经治医生（科室上级/质控岗看到的催办），或病历已定稿 -->
      <div v-else class="mt-3 space-y-2 text-sm">
        <div class="grid grid-cols-2 gap-x-4 gap-y-2">
          <p v-if="record.chiefComplaint" class="col-span-2"><strong>主诉：</strong>{{ record.chiefComplaint }}</p>
          <p v-if="record.presentIllness" class="col-span-2 break-words"><strong>现病史：</strong>{{ record.presentIllness }}</p>
          <p v-if="record.allergyHistory"><strong>过敏史：</strong>{{ record.allergyHistory }}</p>
          <p v-if="record.pastHistory"><strong>既往史：</strong>{{ record.pastHistory }}</p>
          <p v-if="record.personalHistory"><strong>个人史：</strong>{{ record.personalHistory }}</p>
          <p v-if="record.familyHistory"><strong>家族史：</strong>{{ record.familyHistory }}</p>
          <p v-if="vitalText"><strong>生命体征：</strong>{{ vitalText }}</p>
          <p v-if="record.diagnosis || record.diagnosisName"><strong>诊断：</strong>{{ record.diagnosis || record.diagnosisName }}</p>
          <p v-if="record.specialistExam" class="col-span-2 break-words"><strong>专科检查：</strong>{{ record.specialistExam }}</p>
          <p v-if="record.treatmentPlan" class="col-span-2 break-words"><strong>处理意见：</strong>{{ record.treatmentPlan }}</p>
          <p v-if="record.submitTime" class="col-span-2"><strong>定稿时间：</strong>{{ fmtTime(record.submitTime) }}</p>
        </div>
      </div>

      <!-- 状态说明：一句说清现在什么状态、下一步能不能办结（成因与归口归代码注释，不进界面） -->
      <p v-if="hint" class="mt-3 rounded border border-slate-200 bg-white px-3 py-2 text-xs text-slate-500">
        {{ hint }}
      </p>

      <div class="mt-3 flex items-center gap-3 border-t pt-3">
        <el-button v-if="editable" :loading="submitting" type="primary" @click="doSubmit">
          {{ submitLabel }}
        </el-button>
        <!-- 业务已在别处办完（已提交/已归档），这条催办只是存量：就地办结，不再让人跑去业务页找它 -->
        <el-button v-if="canCloseTodo" :loading="closing" type="primary" plain @click="doClose">
          办结本条待办
        </el-button>
        <span class="text-xs text-slate-400">{{ actionHint }}</span>
      </div>
    </template>

    <el-empty v-else-if="!loading" :description="emptyText" :image-size="70"/>

    <SignPinDialog ref="pinDialogRef" v-model="pinVisible"/>
  </div>
</template>

<script setup>
/**
 * 统一待办 → 门诊病历类消息的就地处置面板（补交 / 办结）。
 *
 * 只做内容与动作，不自己开弹框：外层 MessageProcessDialog 提供弹框壳。
 *
 * 两条动作的口径：
 *   · 补交提交 = 后端 /medicalRecord/recordSupplementSubmit（不是结诊：不动挂号、收费、处方、队列）；
 *   · 办结本条待办 = 后端 /system/message/closeTodo（只改本人名下这一条，业务事实不动）。
 */
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {getRecordDetail, submitOverdueRecord} from '@/api/emr';
import {closeTodoMessage, getUserInfo} from '@/api/system';
import {handleEmrSubmitVeto} from '@/lib/emrSubmit';
import {recordStatusTagType, recordStatusText, RECORD_STATUS_DRAFT, RECORD_STATUS_REWORK} from '@/lib/recordStatus';
// 按钮码取自 /auth/info 的权限集（含 is_visible=0 的按钮菜单）；菜单树口径不含按钮，会把整改入口永久判成无权
import {hasPerm} from '@/lib/perm';
import SignPinDialog from '@/components/his/SignPinDialog.vue';

const props = defineProps({
  message: {type: Object, required: true},
});
const emit = defineEmits(['processed']);

const loading = ref(false);
const submitting = ref(false);
const closing = ref(false);
const pinVisible = ref(false);
const pinDialogRef = ref(null);
const record = ref(null);
const employeeId = ref(null);

const form = reactive({
  chiefComplaint: '', presentIllness: '', allergyHistory: '', pastHistory: '',
  personalHistory: '', familyHistory: '', marriageHistory: '',
  temperature: '', pulse: '', respiration: '', systolicPressure: '', diastolicPressure: '',
  specialistExam: '', auxiliaryExam: '',
  diagnosis: '', diagnosisCode: '', diagnosisName: '', treatmentPlan: '',
});

const payload = () => {
  const raw = props.message?.payload;
  if (!raw) return {};
  if (typeof raw === 'object') return raw;
  try {
    return JSON.parse(raw);
  } catch (e) {
    console.error('消息 payload 解析失败', e);
    return {};
  }
};

/** 来源页带过来的超期天数（payload.overdueDays），没有就不显示这个 chip */
const overdueDays = computed(() => Number(payload().overdueDays || 0) || null);

const genderText = computed(() => {
  const g = record.value?.gender;
  if (g === 1) return '男';
  if (g === 2) return '女';
  return '';
});

const vitalText = computed(() => {
  const r = record.value || {};
  const parts = [];
  if (r.temperature) parts.push(`T ${r.temperature}℃`);
  if (r.pulse) parts.push(`P ${r.pulse}次/分`);
  if (r.respiration) parts.push(`R ${r.respiration}次/分`);
  if (r.systolicPressure || r.diastolicPressure) {
    const pressure = [r.systolicPressure, r.diastolicPressure].filter(Boolean).join('/');
    if (pressure) parts.push(`BP ${pressure}mmHg`);
  }
  return parts.join('  ');
});

/** 经治医生本人，或该草稿待代补移交单的承接人（后端按同一口径复核） */
const isOwner = computed(() => {
  if (!record.value || employeeId.value == null) return false;
  return String(record.value.doctorId ?? '') === String(employeeId.value);
});
const isHandoverReceiver = computed(() => record.value?.handoverFlag === true);

const isRework = computed(() => Number(record.value?.recordStatus) === RECORD_STATUS_REWORK);

const editable = computed(() => {
  if (!hasPerm('opd:doctorWorkstation:add')) return false;
  // 待整改是质控给这份病历退回的，只有经治医生本人能改（移交代补只针对草稿）
  if (isRework.value) return isOwner.value;
  return Number(record.value?.recordStatus) === RECORD_STATUS_DRAFT
      && (isOwner.value || isHandoverReceiver.value);
});

/** 草稿但当前人不是经治医生：催办发给了科室上级/质控岗，他们只能看、只能督办 */
const othersDraft = computed(() => {
  const status = Number(record.value?.recordStatus);
  return (status === RECORD_STATUS_DRAFT || status === RECORD_STATUS_REWORK) && !editable.value;
});

/** 质控退回的要求与截止（payload 由 RecordQcFlowServiceImpl 退回时写入） */
const reworkTip = computed(() => {
  const p = payload();
  if (!p.requirement && !p.deadline) return '';
  const parts = [];
  if (p.requirement) parts.push(`整改要求：${p.requirement}`);
  if (p.deadline) parts.push(`截止 ${String(p.deadline).slice(0, 10)}`);
  return parts.join('，');
});

const hint = computed(() => {
  if (!record.value) return '';
  if (isRework.value) {
    return editable.value ? '改完提交后回到原级重审。' : `仅「${record.value.doctorName || '经治医生'}」本人可整改。`;
  }
  if (Number(record.value.recordStatus) === RECORD_STATUS_DRAFT) {
    if (editable.value) {
      return isHandoverReceiver.value && !isOwner.value ? '该草稿已移交本人代补，经治医生不变。' : '';
    }
    return `该草稿超时，仅「${record.value.doctorName || '经治医生'}」本人或移交承接人可补写提交。`;
  }
  if (Number(record.value.recordStatus) === 3) {
    return '该病历已归档，直接办结即可。';
  }
  return '该病历已提交定稿，直接办结即可。';
});

const canCloseTodo = computed(() => {
  if (props.message?.handleStatus !== 0 || !record.value) return false;
  const status = Number(record.value.recordStatus);
  // 待整改必须改完提交才算办完，不能只点办结把待办关掉
  return status !== RECORD_STATUS_DRAFT && status !== RECORD_STATUS_REWORK;
});

const submitLabel = computed(() => (isRework.value ? '提交整改' : '补交提交'));

const actionHint = computed(() => {
  if (editable.value) {
    return isRework.value ? '仅改病历内容，不动挂号、收费、处方。' : '仅定稿病历，不改挂号、收费、处方。';
  }
  if (canCloseTodo.value) return '仅办结本条待办。';
  return '';
});

const emptyText = computed(() => '未取到该病历');

const fmtTime = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '');

const fillForm = (r) => {
  Object.keys(form).forEach((k) => {
    form[k] = r?.[k] ?? '';
  });
};

const load = async () => {
  loading.value = true;
  record.value = null;
  try {
    const recordId = props.message?.bizId;
    if (!recordId) {
      ElMessage.warning('待办缺少病历ID');
      return;
    }
    // 当前登录人：判定「是不是经治医生」，只在界面上控制按钮显示，真闸门在后端
    if (employeeId.value == null) {
      const me = await getUserInfo();
      employeeId.value = me?.data?.employeeId ?? null;
    }
    const res = await getRecordDetail(recordId);
    record.value = res?.data?.record || null;
    fillForm(record.value);
  } catch (error) {
    console.error('加载病历详情失败', error);
  } finally {
    loading.value = false;
  }
};

watch(() => props.message?.bizId, (id) => {
  if (id) load();
}, {immediate: true});

/** 结诊必填口径（与后端 requireSubmitFields 逐字一致）：缺哪项就在界面上先说，别等后端 400 */
const REQUIRED_FIELDS = [
  ['chiefComplaint', '主诉'], ['presentIllness', '现病史'], ['allergyHistory', '过敏史'],
  ['pastHistory', '既往史'], ['personalHistory', '个人史'], ['familyHistory', '家族史'],
  ['temperature', '体温'], ['systolicPressure', '收缩压'], ['diagnosis', '诊断'],
];

const validate = () => {
  for (const [key, label] of REQUIRED_FIELDS) {
    if (!String(form[key] ?? '').trim()) {
      ElMessage.warning(`${label}不能为空`);
      return false;
    }
  }
  return true;
};

/** 补交提交：PIN 走签名板；否决项 409 由 handleEmrSubmitVeto 弹「改一改 / 仍要提交」 */
const submitWith = async (forceSubmit, knownPin) => {
  submitting.value = true;
  let pin = knownPin;
  try {
    pin = pin ?? await pinDialogRef.value?.askPin();
    if (pin == null) {
      ElMessage.info('已取消签名，本次补交未提交');
      return;
    }
    await submitOverdueRecord({recordId: props.message.bizId, ...form, forceSubmit, pin}, {silent: true});
    ElMessage.success('已补交');
    emit('processed');
  } catch (error) {
    const message = String(error?.message || '');
    const vetoAction = await handleEmrSubmitVeto(error);
    if (vetoAction === 'force') {
      // 同一次补交复用刚才的 PIN，不让医生为同一个动作输两遍口令
      await submitWith(true, pin);
      return;
    }
    if (vetoAction === 'cancel') return;
    ElMessage.error(message || '补交失败');
    console.error('补交病历失败', error);
  } finally {
    submitting.value = false;
  }
};

const doSubmit = () => {
  if (!validate()) return;
  submitWith(false, null);
};

const doClose = async () => {
  closing.value = true;
  try {
    await closeTodoMessage(props.message.messageId);
    ElMessage.success('已办结');
    emit('processed');
  } catch (error) {
    console.error('办结待办失败', error);
  } finally {
    closing.value = false;
  }
};
</script>
