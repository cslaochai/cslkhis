<template>
  <el-dialog v-model="visible" destroy-on-close title="急诊登记" width="760px">
    <!-- 患者来源切换 -->
    <div class="mb-4 flex rounded-lg border border-slate-200 bg-slate-50 p-1">
      <button
          :class="addMode === 'existing' ? 'bg-white text-blue-600 shadow-sm' : 'text-slate-500 hover:text-slate-700'"
          class="flex-1 rounded-md py-2 text-sm font-medium transition-colors"
          @click="addMode = 'existing'"
      >选择已有患者
      </button>
      <button
          :class="addMode === 'new' ? 'bg-white text-blue-600 shadow-sm' : 'text-slate-500 hover:text-slate-700'"
          class="flex-1 rounded-md py-2 text-sm font-medium transition-colors"
          @click="addMode = 'new'"
      >录入新患者
      </button>
    </div>

    <el-form :model="addForm" label-position="left" label-width="84px">
      <!-- 已有患者模式 -->
      <template v-if="addMode === 'existing'">
        <el-form-item label="选择患者" required>
          <PatientSelect
              v-model="addForm.patientId"
              placeholder="姓名开头 / 患者号 / 手机号 / 身份证号"
              @select="handlePatientSelect"
          />
        </el-form-item>
        <!-- 已选患者信息回显 -->
        <div v-if="addForm.patientId" class="mb-4 rounded-lg border border-blue-200 bg-blue-50 p-3">
          <div class="flex items-center gap-3 text-sm">
              <span :class="['inline-flex h-8 w-8 items-center justify-center rounded-full text-sm font-bold text-white',
                genderDot[patientAvatarTone(addForm.gender)]]">
            {{ patientGenderSymbol(addForm.gender) }}
          </span>
            <div>
              <span class="font-medium text-slate-900">{{ addForm.patientName }}</span>
              <span class="ml-2 text-xs text-slate-500">{{ addForm.patientNo }} · {{
                  addForm.age
                }}岁 · {{ addForm.phone }}</span>
            </div>
          </div>
        </div>
      </template>

      <!-- 新患者模式 -->
      <template v-else>
        <div class="grid grid-cols-2 gap-x-4">
          <el-form-item label="姓名" required>
            <el-input v-model="addForm.patientName" placeholder="请输入姓名"/>
          </el-form-item>
          <el-form-item label="性别" required>
            <el-radio-group v-model="addForm.gender">
              <el-radio v-for="g in PATIENT_GENDER_OPTIONS" :key="g.value" :value="g.value">{{ g.label }}</el-radio>
            </el-radio-group>
          </el-form-item>
        </div>
        <div class="grid grid-cols-2 gap-x-4">
          <el-form-item label="年龄" required>
            <el-input v-model.number="addForm.age" placeholder="请输入年龄" type="number"/>
          </el-form-item>
          <el-form-item label="电话">
            <el-input v-model="addForm.phone" placeholder="选填"/>
          </el-form-item>
        </div>
        <el-form-item label="身份证号">
          <el-input v-model="addForm.idCard" placeholder="选填"/>
        </el-form-item>
      </template>

      <!-- 共享字段 -->
      <el-form-item label="主诉" required>
        <!-- 主诉一改就作废旧建议：否则可能采纳一条针对别的主诉算出来的级别 -->
        <el-input v-model="addForm.chiefComplaint" :rows="2" placeholder="请输入主诉" type="textarea"
                  @input="triageSuggestion = null; addForm.greenChannel = '无'"/>
      </el-form-item>
      <div class="grid grid-cols-2 gap-x-4">
        <el-form-item label="分诊级别" required>
          <el-select v-model="addForm.triageLevel" class="w-full" placeholder="必选：按预检评估结果选择">
            <el-option v-for="(v, k) in triageLevelMap" :key="k" :label="v.label" :value="Number(k)"/>
          </el-select>
        </el-form-item>
        <el-form-item label="意识状态" required>
          <el-select v-model="addForm.consciousness" class="w-full" placeholder="请选择">
            <el-option v-for="c in CONSCIOUSNESS_OPTIONS" :key="c.value" :label="c.label" :value="c.value"/>
          </el-select>
        </el-form-item>
      </div>

      <div class="grid grid-cols-2 gap-x-4">
        <el-form-item label="绿色通道">
          <el-select v-model="addForm.greenChannel" class="w-full" placeholder="请选择">
            <el-option v-for="c in GREEN_CHANNEL_OPTIONS" :key="c.value" :label="c.label" :value="c.value"/>
          </el-select>
        </el-form-item>
        <el-form-item label="接诊科室">
          <!-- dept_type=6 急诊：分诊只能派到急诊内/外/儿科，不能把全院门诊科室都放进来 -->
          <DeptTreeSelect v-model="addForm.deptId" mode="LEAF" dept-type="6" node-type="2,7" width="100%"
                          placeholder="请选择" @change="handleDeptChange"/>
        </el-form-item>
      </div>

      <el-form-item label="接诊医生">
        <el-select v-model="addForm.doctorId" :disabled="!addForm.deptId" class="w-full"
                   clearable filterable
                   no-data-text="该科室此刻无在岗值班医生" placeholder="可留空，按科室当前排班自动派单">
          <el-option v-for="doc in employeeList" :key="doc.id" :label="doc.empName"
                     :value="doc.id">
            <div class="flex items-center justify-between">
              <span class="text-sm font-medium">{{ doc.empName }}</span>
              <span v-if="doc.startTime" class="text-xs text-slate-400">{{ doc.startTime }}-{{ doc.endTime }}</span>
            </div>
          </el-option>
        </el-select>
      </el-form-item>
      <el-form-item v-if="addForm.deptId && !addForm.doctorId && employeeList.length === 0"
                    data-testid="emg-unassigned-reason" label="未派单原因">
        <el-input v-model="addForm.unassignedReason" maxlength="200" placeholder="如：值班医生在抢救"
                  show-word-limit/>
      </el-form-item>
    </el-form>

      <!-- 生命体征：MEWS 规则算分与 AI 建议共用这一份数据，级别仍由人工定 -->
    <div class="rounded-lg border border-slate-200 bg-slate-50/60 p-3" data-testid="emg-mews-card">
      <div class="flex items-center justify-between">
        <span class="text-sm font-medium text-slate-700">生命体征</span>
        <div class="flex items-center gap-2">
          <span v-if="mews && !mews.consciousnessMissing"
                :class="['rounded border px-2 py-0.5 text-xs font-bold', mewsLevelClass(mews.levelText)]">
            MEWS {{ mews.score }} 分 · {{ mews.levelText }}
          </span>
          <span v-else class="text-xs text-slate-400">MEWS 待评分</span>
          <el-button
              :loading="triageSuggesting"
              plain
              size="small"
              type="primary"
              @click="runTriageSuggest"
          >
            AI 分诊建议
          </el-button>
        </div>
      </div>

      <div class="mt-2 grid grid-cols-3 gap-2">
        <el-input-number v-model="vitalForm.temperature" :max="45" :min="30" :precision="1" :step="0.1"
                         class="!w-full" controls-position="right" placeholder="体温℃" size="small"/>
        <el-input-number v-model="vitalForm.pulse" :max="300" :min="0" class="!w-full" controls-position="right"
                         placeholder="脉搏" size="small"/>
        <el-input-number v-model="vitalForm.respiratory" :max="100" :min="0" class="!w-full"
                         controls-position="right" placeholder="呼吸" size="small"/>
        <el-input-number v-model="vitalForm.systolic" :max="300" :min="0" class="!w-full" controls-position="right"
                         placeholder="收缩压" size="small"/>
        <el-input-number v-model="vitalForm.diastolic" :max="200" :min="0" class="!w-full"
                         controls-position="right" placeholder="舒张压" size="small"/>
        <el-input-number v-model="vitalForm.spo2" :max="100" :min="0" class="!w-full" controls-position="right"
                         placeholder="血氧%" size="small"/>
      </div>

      <div v-if="mewsItems.length" class="mt-2 flex flex-wrap gap-x-3 gap-y-1 text-xs">
        <span v-for="it in mewsItems" :key="it.name"
              :class="it.score >= 2 ? 'font-bold text-red-600' : it.score === 1 ? 'text-amber-600' : 'text-slate-500'">
          {{ it.name }} {{ it.valueText }} {{ it.score }}分
        </span>
      </div>

        <div v-if="triageSuggestion" class="mt-3 space-y-2">
          <el-alert
              v-if="triageSuggestion.degraded"
              :closable="false"
              show-icon
              title="本次未经过大模型，建议来自确定性规则"
              type="warning"
          >
            <template #default>
              <span class="text-xs">{{ triageSuggestion.degradeReason }}</span>
            </template>
          </el-alert>

          <div v-if="triageSuggestion.redFlags?.length" class="rounded border border-red-200 bg-red-50 p-2">
            <p class="mb-1 text-xs font-medium text-red-700">命中红旗征象</p>
            <ul class="list-disc pl-4 text-xs text-red-700">
              <li v-for="(f, i) in triageSuggestion.redFlags" :key="i">{{ f }}</li>
            </ul>
          </div>

          <div class="flex flex-wrap items-center gap-2 text-xs">
            <el-tag :type="levelBasisTag(triageSuggestion.levelBasis)" effect="plain" size="small">
              依据：{{ levelBasisText(triageSuggestion.levelBasis) }}
            </el-tag>
            <span class="text-slate-500">系统建议</span>
            <span
                :class="['rounded border px-2 py-0.5 font-medium',
                       triageLevelMap[triageSuggestion.suggestedLevel]?.color || '']">
              {{ triageSuggestion.suggestedLevelText }}
            </span>
            <span v-if="triageSuggestion.suggestedZone" class="text-slate-500">
              {{ triageSuggestion.suggestedZone }}
            </span>
            <el-tag v-if="triageSuggestion.suggestedGreenChannel" size="small" type="success">
              {{ triageSuggestion.suggestedGreenChannel }}
            </el-tag>
            <el-button
                v-if="triageSuggestion.suggestedGreenChannel && triageSuggestion.suggestedGreenChannel !== '无' && addForm.greenChannel !== triageSuggestion.suggestedGreenChannel"
                size="small" type="success" @click="addForm.greenChannel = triageSuggestion.suggestedGreenChannel">
              采纳绿通
            </el-button>
          </div>

          <div v-if="triageSuggestion.recommendActions?.length" class="rounded bg-white p-2">
            <p class="mb-1 text-xs font-medium text-slate-600">建议措施</p>
            <ul class="list-disc pl-4 text-xs text-slate-600">
              <li v-for="(a, i) in triageSuggestion.recommendActions" :key="i">{{ a }}</li>
            </ul>
          </div>

          <p v-if="triageSuggestion.reasoning" class="text-xs text-slate-500">
            {{ triageSuggestion.reasoning }}
          </p>

          <div class="flex items-center gap-2">
            <el-button v-if="canAdoptSuggestion" size="small" type="danger" @click="adoptSuggestion">
              采纳建议，提升为 {{ triageSuggestion.suggestedLevelText }}
            </el-button>
            <span v-else class="text-xs text-slate-500">建议不低于当前级别，不提供降级</span>
          </div>
        </div>
    </div>
    <template #footer>
      <el-button v-perm="'opd:emergency:add'" type="danger" @click="handleAddSubmit">确认登记</el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {getEmergencyDutySelectList, getEmergencyMewsScore, registerEmergency} from '@/api/emergency';
import {loadDeptTreeOptions, flattenDeptTree} from '@/lib/deptOptions';
import DeptTreeSelect from '@/components/his/DeptTreeSelect.vue';
import {suggestEmergencyTriage} from '@/api/ai';
import PatientSelect from '@/components/his/PatientSelect.vue';
import {resolvePatientDuplicate} from '@/lib/patientDuplicate';
import {
  isIdCardFormatLegal,
  isPatientGenderCollected,
  isPhoneLegal,
  PATIENT_GENDER_OPTIONS,
  patientAvatarTone,
  patientGenderSymbol
} from '@/lib/patientGender';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 分诊级别字典由主页面持有（查询条与表格「分诊」列也在用），子组件不许再拉一份
  triageLevelMap: {type: Object, default: () => ({})},
  genderDot: {type: Object, default: () => ({})},
  /**
   * 预填种子（从「待分诊」条点进来时用）：{registId, patientId, patientName, patientNo,
   * gender, age, deptId}。带 registId 表示患者已挂过急诊号 —— 本次只补体征与分级，
   * 后端复用那张挂号单，不再建第二条（否则同一患者两张急诊号、两份诊查费）。
   */
  seed: {type: Object, default: null},
});

const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const addMode = ref('existing'); // 选择已有患者 / 录入新患者

/** 复用的急诊挂号单ID：来自「待分诊」条，非空表示本次只做分诊不定号 */
const registId = ref(null);
const addForm = ref({
  patientId: null,
  patientName: '',
  patientNo: '',
  // 不预设性别：默认成"男"等于静默编造性别（急诊也有性别专属判断）
  gender: null,
  age: 0,
  phone: '',
  idCard: '',
  chiefComplaint: '',
  // 不预设级别：默认 III 级等于「没评估也算评估过」——III 级是黄区、30 分钟时限，
  // 会直接决定队列优先级与超时统计。级别必须由护士按预检结果主动选。
  triageLevel: null,
  // 绿色通道：登记即落库，默认「无」。AI 建议识别到胸痛/卒中/创伤时会被自动采纳，护士可改。
  greenChannel: '无',
  // 意识是 MEWS 必采项：缺项按 0 分计会压低总分，所以登记侧必选（后端 @NotNull 同口径）
  consciousness: null,
  deptId: null,
  doctorId: null,
  // 只在「当前无在岗医生」时出现输入框；留空时后端兜底成「当日该科室无在岗排班医生」
  unassignedReason: '',
});

const CONSCIOUSNESS_OPTIONS = [
  {value: 1, label: '清楚'},
  {value: 2, label: '对声音有反应'},
  {value: 3, label: '对疼痛有反应'},
  {value: 4, label: '无反应'},
];
const GREEN_CHANNEL_OPTIONS = [
  {value: '胸痛中心', label: '胸痛中心'},
  {value: '卒中中心', label: '卒中中心'},
  {value: '创伤中心', label: '创伤中心'},
  {value: '无', label: '无'},
];
const departments = ref([]);
const employeeList = ref([]);

const loadDepartments = async () => {
  try {
    // 不传 scope → 默认按当前人过滤；deptType=6 只出急诊科室
    const tree = await loadDeptTreeOptions({deptType: '6', nodeType: '2,7', mode: 'LEAF'});
    departments.value = flattenDeptTree(tree);
  } catch (error) {
    console.error('加载科室失败:', error);
  }
};

const loadDoctors = async (deptId) => {
  try {
    // 用「此刻在岗的值班医生」而不是门诊可挂号排班：急诊值班表号源恒为 0（不该被前台挂上门诊号），
    // 走 availableList 永远是空 → 页面写死"无排班医生"，而后端派单却查得到人，两边各说一套。
    const res = await getEmergencyDutySelectList(deptId);
    employeeList.value = (res.data || []).map((d) => ({
      id: d.doctorId,
      empName: d.doctorName,
      startTime: d.startTime,
      endTime: d.endTime,
    }));
  } catch (error) {
    employeeList.value = [];
  }
};

const handleDeptChange = (deptId) => {
  addForm.value.doctorId = null;
  if (deptId)
    loadDoctors(deptId);
  else
    employeeList.value = [];
};

const handlePatientSelect = (patient) => {
  if (!patient)
    return;
  addForm.value.patientId = patient.id;
  addForm.value.patientName = patient.patientName;
  addForm.value.patientNo = patient.patientNo;
  addForm.value.gender = patient.gender;
  addForm.value.age = patient.age || 0;
  addForm.value.phone = patient.phone || '';
};

// ==================== AI 分诊建议 ====================
//
// 分工：SpO2<90、收缩压<90、GCS≤8 这类红旗征象由后端确定性规则判定（HARD_RULE），
// 模型只在没有红旗征象时补充严重程度的判断。
//
// 「只升不降」在这一步必须由前端守住：登记时患者还没建档，
// 后端不知道该分诊台当前选的是几级，所以采纳建议时只在
// 「建议级别比当前选的更严重」时才允许改（数字更小 = 更严重）。
const vitalForm = ref({
  temperature: null,
  pulse: null,
  respiratory: null,
  systolic: null,
  diastolic: null,
  spo2: null,
});
const triageSuggestion = ref(null);
const triageSuggesting = ref(false);

// ==================== MEWS 实时评分 ====================
//
// 算分走后端接口（/emergency/mewsScore），前端不镜像规则：评分表改一格，
// 两边静默不一致的代价是分诊台上"分数不对但级别不高"的人被漏掉。
// 防抖 400ms：el-input-number 连续点加减不会把接口打满。
const mews = ref(null);
let mewsTimer = null;
// 已采到的分项才展示：全是「未采」的明细等于把空表摊在护士面前
const mewsItems = computed(() => (mews.value?.items || []).filter((it) => it.valueText && it.valueText !== '未采'));
const mewsLevelClass = (level) => {
  if (level === '极高危')
    return 'bg-red-100 text-red-700 border-red-300';
  if (level === '高危')
    return 'bg-amber-100 text-amber-700 border-amber-300';
  return 'bg-emerald-100 text-emerald-700 border-emerald-300';
};
const runMews = async () => {
  try {
    const res = await getEmergencyMewsScore({
      vitalSigns: buildVitalSigns(),
      consciousness: addForm.value.consciousness || undefined,
    });
    mews.value = res.data || null;
  } catch (error)  /* 算分失败不堵登记：分是辅助，级别由人工定 */{
    mews.value = null;
  }
};
watch([vitalForm, () => addForm.value.consciousness], () => {
  if (mewsTimer)
    clearTimeout(mewsTimer);
  mewsTimer = setTimeout(runMews, 400);
}, {deep: true});

const resetVitalForm = () => {
  vitalForm.value = {
    temperature: null, pulse: null, respiratory: null,
    systolic: null, diastolic: null, spo2: null,
  };
  triageSuggestion.value = null;
  mews.value = null;
};
/** 只把填了值的项放进 JSON，空值不能当成 0（0 是一个结论） */
const buildVitalSigns = () => {
  const src = vitalForm.value;
  const out = {};
  const keys = ['temperature', 'pulse', 'respiratory', 'systolic', 'diastolic', 'spo2'];
  for (const k of keys) {
    const v = src[k];
    if (v !== null && v !== undefined && !Number.isNaN(Number(v))) {
      out[k] = Number(v);
    }
  }
  return Object.keys(out).length > 0 ? JSON.stringify(out) : undefined;
};
const runTriageSuggest = async () => {
  if (!addForm.value.chiefComplaint?.trim()) {
    ElMessage.warning('请先填写主诉');
    return;
  }
  triageSuggesting.value = true;
  try {
    const res = await suggestEmergencyTriage({
      chiefComplaint: addForm.value.chiefComplaint,
      vitalSigns: buildVitalSigns(),
      gender: addForm.value.gender || undefined,
      age: addForm.value.age || undefined,
    });
    triageSuggestion.value = res.data;
    // 绿通由确定性关键词识别（不依赖 AI）：识别到胸痛/卒中/创伤时自动预填，护士可改
    if (res.data?.suggestedGreenChannel && res.data.suggestedGreenChannel !== '无') {
      addForm.value.greenChannel = res.data.suggestedGreenChannel;
    }
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    triageSuggesting.value = false;
  }
};
/** 建议比当前选的更严重才给「采纳」入口，绝不提供降级操作 */
const canAdoptSuggestion = computed(() => {
  const s = triageSuggestion.value;
  if (!s?.suggestedLevel)
    return false;
  return s.suggestedLevel < addForm.value.triageLevel;
});
const adoptSuggestion = () => {
  const s = triageSuggestion.value;
  if (!s?.suggestedLevel)
    return;
  if (s.suggestedLevel >= addForm.value.triageLevel) {
    ElMessage.warning('系统建议不会降低人工分级，请维持当前级别');
    return;
  }
  addForm.value.triageLevel = s.suggestedLevel;
  ElMessage.success(`已采纳建议：${s.suggestedLevelText}`);
};
const levelBasisText = (basis) => {
  if (basis === 'HARD_RULE')
    return '确定性红旗征象（硬规则）';
  if (basis === 'MANUAL')
    return '维持人工分级';
  if (basis === 'MODEL')
    return '大模型判断';
  return basis || '';
};
const levelBasisTag = (basis) => {
  if (basis === 'HARD_RULE')
    return 'danger';
  if (basis === 'MODEL')
    return 'warning';
  return 'info';
};

watch(visible, async (open) => {
  if (!open)
    return;
  addForm.value = {
    patientId: null, patientName: '', patientNo: '', gender: null, age: 0,
    phone: '', idCard: '', chiefComplaint: '', triageLevel: null, consciousness: null,
    greenChannel: '无',
    deptId: null, doctorId: null, unassignedReason: '',
  };
  addMode.value = 'existing';
  registId.value = null;
  employeeList.value = [];
  resetVitalForm();
  if (departments.value.length === 0)
    await loadDepartments();
  // 从待分诊条进来：患者与科室已由挂号单定，护士只补主诉/体征/分级
  const seed = props.seed;
  if (seed?.registId) {
    registId.value = seed.registId;
    addForm.value.patientId = seed.patientId ?? null;
    addForm.value.patientName = seed.patientName || '';
    addForm.value.patientNo = seed.patientNo || '';
    addForm.value.gender = seed.gender ?? null;
    addForm.value.age = seed.age ?? 0;
    addForm.value.phone = seed.phone || '';
    addForm.value.deptId = seed.deptId ?? null;
    if (seed.deptId)
      loadDoctors(seed.deptId);
  }
});

const handleAddSubmit = async () => {
  // 校验患者信息
  if (addMode.value === 'existing') {
    if (!addForm.value.patientId) {
      ElMessage.warning('请选择患者');
      return;
    }
  } else {
    if (!addForm.value.patientName) {
      ElMessage.warning('请填写患者姓名');
      return;
    }
    // 性别必选（含「未知」）：急诊同样有性别专属判断（妊娠、前列腺等）
    if (!isPatientGenderCollected(addForm.value.gender)) {
      ElMessage.warning('请选择性别');
      return;
    }
    // 三无患者允许没有手机号/身份证；但填了就必须合法
    if (addForm.value.phone && !isPhoneLegal(addForm.value.phone)) {
      ElMessage.warning('手机号格式不正确：应为 11 位手机号');
      return;
    }
    if (addForm.value.idCard && !isIdCardFormatLegal(addForm.value.idCard)) {
      ElMessage.warning('身份证号格式不正确');
      return;
    }
  }
  if (!addForm.value.chiefComplaint) {
    ElMessage.warning('请填写主诉');
    return;
  }
  // 级别必须显式选：默认 3 级会让「没评估」在台账上伪装成「已评估为 III 级」
  if (!addForm.value.triageLevel) {
    ElMessage.warning('请选择分诊级别');
    return;
  }
  // 意识必选（两种患者来源都一样）：MEWS 缺项按 0 分计会压低总分，
  // 「没注意」和「评估过是清楚的」在台账上必须是两件事
  if (!addForm.value.consciousness) {
    ElMessage.warning('请选择意识状态');
    return;
  }
  // 建档查重：同证已有档案就问一句，别再造第二份 —— 既往过敏史/检验检查会挂在新档上看不到，
  // 分诊台看不到既往是这个入口最贵的错。命中且选择沿用 → 直接按既有患者登记。
  if (addMode.value === 'new' && addForm.value.idCard) {
    const dup = await resolvePatientDuplicate(addForm.value.idCard);
    if (dup.cancel)
      return;
    if (dup.reuse) {
      addForm.value.patientId = dup.patient.id;
      addForm.value.patientNo = dup.patient.patientNo;
      addForm.value.patientName = dup.patient.patientName;
      addForm.value.gender = dup.patient.gender;
      addForm.value.age = dup.patient.age ?? addForm.value.age;
      addForm.value.phone = dup.patient.phoneMasked || '';
      addMode.value = 'existing';
      ElMessage.info(`已匹配既有档案 ${dup.patient.patientNo}，本次按该患者登记`);
    }
  }
  try {
    const dept = departments.value.find((d) => String(d.id) === String(addForm.value.deptId));
    const doc = employeeList.value.find((e) => e.id === addForm.value.doctorId);
    const data = {...addForm.value};
    if (!data)
      return;
    // 新患者模式下清空patientId，让后端知道这是急诊直录
    if (addMode.value === 'new') {
      data.patientId = null;
      data.patientNo = '';
    }
    if (dept)
      data.deptName = dept.deptName;
    if (doc)
      data.doctorName = doc.empName;
    // 复用已挂的急诊号：后端只建分诊记录并沿用这张挂号单，不再新建挂号/不再收费
    if (registId.value)
      data.registId = registId.value;
    await registerEmergency(data);
    // 派单结果要说清楚：登记成功不等于有人负责，用户必须知道自己刚才是不是把患者扔进了池子
    ElMessage.success(addForm.value.doctorId
        ? '急诊登记成功，已按所选医生派单'
        : (employeeList.value.length
            ? '急诊登记成功，已按当前在岗排班自动派单'
            : '急诊登记成功，该科室此刻无在岗医生，已进待派单池'));
    visible.value = false;
    emit('saved');
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
</script>
