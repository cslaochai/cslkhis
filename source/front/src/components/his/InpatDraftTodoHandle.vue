<!--
  住院文书草稿超时的就地处置面板（统一待办弹框内，无页面跳转）。

  以前「处理」跳住院病历工作台：收件人是书写医生，但催办是发送时快照，文书可能早已提交，
  到了工作台按病历号翻不到这张单；质控/科室上级更是连住院医生站菜单都没有。
  这里把这份文书摊开——已填要素只读、缺的必填要素就地补，补完全套走
  /patient/inpatient/record/save + /submit（签名 PIN、临床否决项 409 与工作台同一套）。
-->
<template>
  <div v-loading="loading" class="min-h-[140px]">
    <template v-if="record">
      <div class="flex flex-wrap items-center gap-x-4 gap-y-1.5 rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-sm">
        <span class="font-semibold text-slate-800">{{ record.patientName }}</span>
        <span class="text-slate-500">{{ record.genderText || '' }}{{ record.ageText ? ' · ' + record.ageText : '' }}</span>
        <span class="text-slate-500">{{ record.deptName || '—' }}{{ record.wardName ? ' / ' + record.wardName : '' }}{{ record.bedNo ? ' ' + record.bedNo + ' 床' : '' }}</span>
        <span class="text-slate-500">住院号 {{ record.admissionNo || '—' }}</span>
        <span class="text-slate-500">{{ record.recordTypeText || '' }} {{ record.recordNo || '' }}</span>
        <span class="text-slate-500">书写 {{ record.doctorName || '—' }}</span>
        <el-tag :type="statusTagType" effect="plain" size="small">{{ record.recordStatusText || '' }}</el-tag>
        <el-tag v-if="overdueHours" size="small" type="danger">超时 {{ overdueHours }} 小时</el-tag>
        <el-tag v-if="record.signStatusText && record.signStatus !== 0" size="small" type="warning">{{ record.signStatusText }}</el-tag>
      </div>

      <!-- 已填要素：只读摊开，收件人先看内容再决定补什么 -->
      <div v-if="filledElements.length" class="mt-3 space-y-1.5 text-sm">
        <div v-for="g in filledGroups" :key="g.group" class="rounded border border-slate-200 p-2">
          <p class="mb-1 text-xs text-slate-400">{{ g.groupLabel }}</p>
          <div class="grid grid-cols-2 gap-x-6 gap-y-1">
            <p v-for="e in g.items" :key="e.code" class="break-words">
              <span class="text-slate-400">{{ e.label }}：</span><span class="text-slate-700">{{ e.value }}</span>
            </p>
          </div>
        </div>
      </div>

      <!-- 缺的要素就地补：后端 elements 已标 filled=false，前端按同一份清单建表单，不另立必填口径 -->
      <el-form v-if="editable && missingElements.length" :model="form" class="mt-3" label-width="92px" size="small">
        <p class="mb-2 text-xs text-amber-600">还缺 {{ missingElements.length }} 项要素，补齐后才能提交</p>
        <div class="grid grid-cols-2 gap-x-4">
          <el-form-item
              v-for="e in missingElements"
              :key="e.code"
              :class="LONG_FIELDS.has(e.code) ? 'col-span-2' : ''"
              :label="e.label">
            <el-input
                v-if="LONG_FIELDS.has(e.code)"
                v-model="form[toCamel(e.code)]"
                :rows="2"
                :maxlength="1000"
                type="textarea"/>
            <el-input v-else v-model="form[toCamel(e.code)]" :placeholder="PLACEHOLDERS[e.code] || ''"/>
          </el-form-item>
        </div>
      </el-form>

      <!-- 要素齐了：给一个改口子（病程记录这类常要整段补写） -->
      <div v-else-if="editable" class="mt-3 rounded border border-slate-200 p-2">
        <p class="mb-1 text-xs text-slate-400">要素已齐，可直接提交；需要补写正文时在下面填写</p>
        <el-input v-model="form.courseNote" :rows="3" maxlength="4000" placeholder="病程记录 / 补充说明（选填）" type="textarea"/>
      </div>

      <p v-if="hint" class="mt-3 rounded border border-slate-200 bg-white px-3 py-2 text-xs text-slate-500">
        {{ hint }}
      </p>

      <div class="mt-3 flex items-center gap-3 border-t pt-3">
        <el-button v-if="editable" :loading="submitting" type="primary" @click="doSubmit">
          保存并提交
        </el-button>
        <el-button v-if="canCloseTodo" :loading="closing" type="primary" plain @click="doClose">
          办结本条待办
        </el-button>
        <span class="text-xs text-slate-400">{{ actionHint }}</span>
      </div>

      <SignPinDialog ref="pinDialogRef" v-model="pinVisible"/>
    </template>

    <el-empty v-else-if="!loading" description="未取到这份住院文书（可能已被删除）" :image-size="70"/>
  </div>
</template>

<script setup>
/**
 * 统一待办 → 住院文书草稿超时（inpat-draft-overdue）的就地处置面板。
 *
 * 动作口径：
 *   · 保存并提交 = /patient/inpatient/record/save（补齐要素）+ /submit（签名 + 临床否决项校验），
 *     与住院病历工作台同一条后端路径，不是另开一个"快捷提交"；
 *   · 办结本条待办 = /system/message/closeTodo（只关本人名下这条待办，不动文书）。
 */
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {
  getInpatientRecordDetail,
  saveInpatientRecord,
  submitInpatientRecord
} from '@/api/inpatientRecord';
import {closeTodoMessage} from '@/api/system';
import {handleEmrSubmitVeto} from '@/lib/emrSubmit';
import {hasPermission} from '@/lib/permission';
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

/** 长文本要素走多行；其余单行 */
const LONG_FIELDS = new Set([
  'chief_complaint', 'present_illness', 'past_history', 'personal_history', 'family_history',
  'allergy_history', 'general_condition', 'skin_mucosa', 'head_neck', 'chest_lung', 'heart',
  'abdomen', 'spine_limbs', 'nervous_system', 'specialist_exam', 'auxiliary_exam',
  'treatment_plan', 'course_note', 'reason',
]);
const PLACEHOLDERS = {
  temperature: '℃',
  pulse: '次/分',
  respiration: '次/分',
  systolic_pressure: 'mmHg',
  diastolic_pressure: 'mmHg',
  height: 'cm',
  weight: 'kg',
  diagnosis_code: 'ICD-10',
};
const NUMERIC_FIELDS = new Set([
  'temperature', 'pulse', 'respiration', 'systolic_pressure', 'diastolic_pressure', 'height', 'weight',
]);

/** 要素 code 就是库列名（RecordStructuredFields），转成 DTO 的驼峰字段 */
const toCamel = (code) => String(code || '').replace(/_([a-z])/g, (_, c) => c.toUpperCase());

const form = reactive({
  chiefComplaint: '', presentIllness: '', pastHistory: '', personalHistory: '', familyHistory: '',
  allergyHistory: '', temperature: '', pulse: '', respiration: '', systolicPressure: '',
  diastolicPressure: '', height: '', weight: '', generalCondition: '', skinMucosa: '', headNeck: '',
  chestLung: '', heart: '', abdomen: '', spineLimbs: '', nervousSystem: '', specialistExam: '',
  auxiliaryExam: '', diagnosisName: '', diagnosisCode: '', treatmentPlan: '', courseNote: '', remark: '',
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

const overdueHours = computed(() => Number(payload().overdueHours || 0) || null);
const elements = computed(() => Array.isArray(record.value?.elements) ? record.value.elements : []);
const filledElements = computed(() => elements.value.filter((e) => e.filled));
const missingElements = computed(() => elements.value.filter((e) => !e.filled));

/** 已填要素按分组摊开（同一个 groupLabel 只出一个块） */
const filledGroups = computed(() => {
  const groups = [];
  for (const e of filledElements.value) {
    const group = e.group || 'other';
    let hit = groups.find((g) => g.group === group);
    if (!hit) {
      hit = {group, groupLabel: e.groupLabel || '', items: []};
      groups.push(hit);
    }
    hit.items.push(e);
  }
  return groups;
});

const statusTagType = computed(() => {
  const s = record.value?.recordStatus;
  if (s === 2) return 'success';
  if (s === 3) return 'info';
  return 'warning';
});

/** 草稿 + 后端认为可编辑 + 有住院文书书写权限，三者都满足才给表单 */
const editable = computed(() => Number(record.value?.recordStatus) === 1
    && record.value?.canEdit === true
    && hasPermission('ipd:record:add'));

const canCloseTodo = computed(() => props.message?.handleStatus === 0
    && record.value && Number(record.value?.recordStatus) !== 1);

const hint = computed(() => {
  if (!record.value) return '';
  if (Number(record.value.recordStatus) !== 1) {
    return '该文书已提交（催办发出时它还是草稿），这条待办是存量快照，直接办结即可。';
  }
  if (!editable.value) {
    return record.value.signLockHint
        || `本文书由「${record.value.doctorName || '书写医生'}」书写；当前账号无住院文书书写权限或文书已签名锁定，只能知情与督办。`;
  }
  return '';
});

const actionHint = computed(() => {
  if (editable.value) return '提交会走电子签名与临床规则校验；保存只写到这份文书，不动医嘱与费用。';
  if (canCloseTodo.value) return '办结只关掉本人名下这条待办，不改文书。';
  return '';
});

const fillForm = (r) => {
  Object.keys(form).forEach((k) => {
    const v = r?.[k];
    form[k] = v === null || v === undefined ? '' : v;
  });
};

const load = async () => {
  loading.value = true;
  record.value = null;
  try {
    const id = props.message?.bizId;
    if (!id) {
      ElMessage.warning('这条待办缺少文书ID，无法就地处理');
      return;
    }
    const res = await getInpatientRecordDetail(id);
    record.value = res?.data || null;
    fillForm(record.value);
  } catch (error) {
    console.error('加载住院文书详情失败', error);
  } finally {
    loading.value = false;
  }
};

watch(() => props.message?.bizId, (id) => {
  if (id) load();
}, {immediate: true});

const numOrNull = (key) => {
  const raw = String(form[key] ?? '').trim();
  if (!raw) return null;
  const n = Number(raw);
  return Number.isFinite(n) ? n : raw;
};

/** 提交体：文书身份字段原样回传，要素取表单当前值（后端按同一份必填口径复核）。
 *  recordTime 不回传：它是文书记录时间，补要素不该改它；更新分支里 null 会保留原值，
 *  也避开了 LocalDateTime 入参格式（ISO 与空格分隔）不一致的坑。 */
const buildSavePayload = () => {
  const body = {
    id: record.value.id,
    admissionId: record.value.admissionId,
    recordType: record.value.recordType,
    recordTitle: record.value.recordTitle,
  };
  for (const key of Object.keys(form)) {
    body[key] = form[key] === '' ? null : form[key];
  }
  for (const code of NUMERIC_FIELDS) {
    body[toCamel(code)] = numOrNull(code);
  }
  return body;
};

const submitWith = async (forceSubmit, knownPin, needSave) => {
  submitting.value = true;
  let pin = knownPin;
  try {
    if (needSave) {
      await saveInpatientRecord(buildSavePayload());
    }
    pin = pin ?? await pinDialogRef.value?.askPin();
    if (pin == null) {
      ElMessage.info('已取消签名，本次未提交');
      return;
    }
    await submitInpatientRecord({ids: [record.value.id], pin, forceSubmit}, {silent: true});
    ElMessage.success('已提交，文书进入待归档');
    emit('processed');
  } catch (error) {
    const message = String(error?.message || '');
    const vetoAction = await handleEmrSubmitVeto(error);
    if (vetoAction === 'force') {
      // 同一次提交复用刚输入的 PIN，不让医生为同一个动作输两遍口令
      await submitWith(true, pin, false);
      return;
    }
    if (vetoAction === 'cancel') return;
    ElMessage.error(message || '提交失败');
    console.error('提交住院文书失败', error);
  } finally {
    submitting.value = false;
  }
};

const doSubmit = () => {
  if (missingElements.value.length) {
    ElMessage.warning(`还缺 ${missingElements.value.length} 项要素，补齐后再提交`);
    return;
  }
  submitWith(false, null, true);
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
