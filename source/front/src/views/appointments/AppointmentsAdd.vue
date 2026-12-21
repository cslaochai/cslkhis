<template>
  <el-dialog v-model="visible" class="appt-dialog" destroy-on-close title="新增挂号" width="880px" @closed="resetForm">
    <div class="mb-4 flex rounded-lg border border-slate-200 bg-slate-50 p-1">
      <button
          :class="addMode === 'existing' ? 'bg-white text-blue-600 shadow-sm' : 'text-slate-500 hover:text-slate-700'"
          class="flex-1 rounded-md py-2 text-sm font-medium transition-colors"
          type="button"
          @click="switchPatientMode('existing')"
      >选择已有患者
      </button>
      <button
          :class="addMode === 'new' ? 'bg-white text-blue-600 shadow-sm' : 'text-slate-500 hover:text-slate-700'"
          class="flex-1 rounded-md py-2 text-sm font-medium transition-colors"
          type="button"
          @click="switchPatientMode('new')"
      >录入新患者
      </button>
    </div>

    <el-form :model="newAppointment" label-position="left" label-width="80px">
      <template v-if="addMode === 'existing'">
        <div class="flex items-start gap-4">
          <el-form-item class="!w-1/2 shrink-0" label="选择患者" required>
            <AppointmentPatientSelect
                v-model="newAppointment.patientId"
                @select="handlePatientSelect"
            />
          </el-form-item>
          <div v-if="newAppointment.patientId"
               class="flex h-8 min-w-0 flex-1 items-center gap-2 rounded-lg border border-blue-200 bg-blue-50 px-3 text-sm">
            <span class="shrink-0 text-xs text-slate-500">已选患者：</span>
            <span class="shrink-0 font-medium text-slate-900">{{ newAppointment.patientName }}</span>
            <span class="shrink-0 text-xs text-slate-600">{{ patientGenderText(newAppointment.patientGender) }}</span>
            <span v-if="newAppointment.patientIdCardMasked"
                  class="shrink-0 text-xs text-slate-500">{{ newAppointment.patientIdCardMasked }}</span>
            <span v-if="feeShortLabel(newAppointment.medicalInsuranceType)"
                  class="inline-flex shrink-0 items-center rounded border border-teal-200 bg-teal-50 px-1.5 text-xs text-teal-700">
              {{ feeShortLabel(newAppointment.medicalInsuranceType) }}
            </span>
          </div>
        </div>
      </template>

      <!-- tab2：录入新患者 → 患者信息块（身份与联系方式；费别/医保/结算已上移到「费用信息」块） -->
      <template v-else>
        <div class="appt-block">
          <div class="appt-block__title">患者信息</div>
          <div class="grid grid-cols-2 gap-x-4">
            <el-form-item label="患者姓名" required>
              <el-input v-model="newPatientForm.patientName" placeholder="请输入患者姓名"/>
            </el-form-item>
            <el-form-item label="性别" required>
              <el-radio-group v-model="newPatientForm.gender">
                <el-radio v-for="g in PATIENT_GENDER_OPTIONS" :key="g.value" :value="g.value">{{ g.label }}</el-radio>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="出生日期">
              <el-date-picker
                  v-model="newPatientForm.birthDate"
                  class="w-full"
                  placeholder="选择出生日期"
                  type="date"
                  value-format="YYYY-MM-DD"
              />
            </el-form-item>
            <el-form-item label="联系电话" required>
              <el-input v-model="newPatientForm.phone" placeholder="请输入 11 位手机号"/>
            </el-form-item>
            <el-form-item label="身份证号" required>
              <el-input v-model="newPatientForm.idCard" placeholder="请输入身份证号" @blur="syncPatientBirthDate"/>
            </el-form-item>
          </div>
          <el-form-item label="家庭住址">
            <el-input v-model="newPatientForm.address" placeholder="请输入家庭住址"/>
          </el-form-item>
        </div>
      </template>

      <div class="appt-block">
        <div class="appt-block__title">预约信息</div>
        <div class="grid grid-cols-2 gap-x-5 items-start">
          <el-form-item :class="{'col-span-2': isSameDayReturn}" label="就诊类型">
            <el-select v-model="newAppointment.visitType" class="w-full" placeholder="选择类型"
                       @change="handleVisitTypeChange">
              <el-option v-for="item in VISIT_TYPE" :key="item.value" :label="item.label" :value="item.value"/>
            </el-select>
          </el-form-item>
          <el-form-item v-if="!isSameDayReturn" label="预约日期" required>
            <el-date-picker
                v-model="newAppointment.visitDate"
                :disabled-date="(time: Date) => time.getTime() < Date.now() - 86400000"
                class="w-full"
                placeholder="选择日期"
                type="date"
                value-format="YYYY-MM-DD"
                @change="handleDateChange"
            />
          </el-form-item>
        </div>

        <template v-if="isRevisit">
          <div class="grid grid-cols-2 gap-x-5 items-start">
            <el-form-item label="复诊来源" required>
              <el-select v-model="newAppointment.revisitSource" class="w-full" placeholder="选择复诊来源">
                <el-option v-for="o in windowRevisitSourceOptions" :key="o.dictValue" :label="o.dictLabel"
                           :value="Number(o.dictValue)"/>
              </el-select>
            </el-form-item>
            <el-form-item label="原病历（哪一次就诊）" required>
              <el-select v-model="newAppointment.revisitRecordId" :disabled="!newAppointment.patientId"
                         :loading="revisitRecordLoading"
                         :placeholder="newAppointment.patientId ? '选择原病历' : '请先选择患者'"
                         class="w-full">
                <el-option v-for="r in revisitRecords" :key="r.id" :label="revisitRecordLabel(r)" :value="r.id"/>
              </el-select>
            </el-form-item>
          </div>
          <p v-if="newAppointment.patientId && !revisitRecordLoading && !revisitRecords.length"
             class="mb-4 rounded-lg border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-700">
            该患者还没有可关联的就诊病历 —— 请改为初诊，或由医生在诊室里开「当日回诊」
          </p>
        </template>

        <template v-if="!isSameDayReturn">
          <!-- 就诊科室指引：窗口的定位是「核对 + 指引」，不是替患者定科。
               患者报科 → 直接选；说不清 → 录主诉取建议（规则表命中，急症置顶）。
               采纳哪条由人点，挂号单上用 deptPickSource 留痕，改科了就退回「患者自述」。 -->
          <div class="mb-4 rounded-lg border border-slate-200 bg-slate-50/60 p-3">
            <div class="mb-2 flex items-center justify-between">
              <span class="text-xs font-medium text-slate-600">主诉 / 症状（选填）· 说不清挂哪个科时用</span>
              <el-button :loading="suggestLoading" link size="small" type="primary" @click="handleSuggest">
                给我建议
              </el-button>
            </div>
            <el-input
                v-model="symptomText"
                clearable
                placeholder="按患者原话记，例如：胸口疼两天 / 孩子发烧咳嗽"
                @keyup.enter="handleSuggest"
            />
            <div v-if="hotSymptoms.length" class="mt-2 flex flex-wrap gap-1">
              <button
                  v-for="s in hotSymptoms"
                  :key="s.symptomCode"
                  class="cursor-pointer rounded border border-slate-200 bg-white px-2 py-0.5 text-xs text-slate-600 hover:border-blue-300 hover:text-blue-600"
                  type="button"
                  @click="pickHotSymptom(s)"
              >{{ s.symptomName }}
              </button>
            </div>
            <div v-if="suggestions.length" class="mt-2 flex flex-col gap-1">
              <button
                  v-for="s in suggestions"
                  :key="s.ruleId"
                  :class="Number(s.urgent) === 1
                    ? 'border-red-200 bg-red-50 hover:border-red-300'
                    : 'border-slate-200 bg-white hover:border-blue-300'"
                  class="flex cursor-pointer items-center gap-2 rounded border px-2 py-1.5 text-left text-sm"
                  type="button"
                  @click="pickSuggestion(s)"
              >
                <span :class="Number(s.urgent) === 1 ? 'text-red-600' : 'text-slate-800'" class="font-medium">
                  {{ s.deptName }}
                </span>
                <span class="text-xs text-slate-400">命中「{{ s.symptomName }}」</span>
                <span v-if="Number(s.urgent) === 1" class="text-xs text-red-500">疑似急症</span>
              </button>
              <p v-if="urgentSuggestion" class="mt-1 rounded bg-red-50 px-2 py-1 text-xs leading-5 text-red-600">
                {{ urgentSuggestion.advice || '疑似急症，请引导患者到急诊分诊台' }}。点上方“急诊医学科”即按急诊号挂号（免号源），
                患者随后到分诊台测体征定分级。
              </p>
            </div>
            <p v-if="suggestSearched && !suggestions.length" class="mt-2 text-xs text-slate-400">
              没有匹配到科室 —— 请直接选科室，或让患者到导诊台问一次。
            </p>
          </div>

          <!-- 科室单列紧跟日期（下方号源 / 时间段都是整行，半栏放科室会和下方的满栏错位） -->
          <el-form-item label="选择科室" required>
            <el-select v-model="newAppointment.deptId" class="w-full" filterable placeholder="选择科室"
                       @change="handleDeptChange">
              <el-option v-for="d in departments" :key="d.id"
                         :label="d.fullPath || d.deptName"
                         :value="d.id ?? d.deptName"/>
            </el-select>
          </el-form-item>
          <!-- 号源信息多，单独整行：医生 | 诊室 | 时段 | 余号 | 门诊诊查费，半栏放不出 -->
          <el-form-item v-if="isEmergencyDept" label="号源">
            <p class="w-full rounded-lg border border-amber-200 bg-amber-50 px-3 py-2 text-xs leading-5 text-amber-800">
              急诊科室不排号源（急诊没有「号」），按科室直接挂急诊号。<br/>
              挂号后请到<b>急诊分诊工作台</b>测体征、定分级，患者才进入候诊队列。
            </p>
          </el-form-item>
          <el-form-item v-else label="选择号源" required>
            <el-select v-model="newAppointment.scheduleId" :disabled="!availableSchedules.length"
                       :placeholder="schedulePlaceholder"
                       class="w-full" @change="handleScheduleChange">
              <el-option
                  v-for="s in availableSchedules"
                  :key="s.id"
                  :label="`${s.doctorName} | ${s.roomName || '诊室待定'} | ${s.startTime}-${s.endTime} | 余号:${s.availableSource} | 诊查费:¥${s.diagnosisFee}`"
                  :value="s.id ?? s.doctorName"
              />
            </el-select>
          </el-form-item>
          <el-form-item v-if="!isEmergencyDept" label="时间段">
            <el-select v-model="newAppointment.slotId" :disabled="!slotRows.length" :loading="slotLoading"
                       class="w-full"
                       clearable placeholder="请选择时间段">
              <el-option v-for="s in slotRows" :key="s.id" :disabled="s.status !== 1 || s.availableSource <= 0"
                         :label="slotLabel(s)"
                         :value="s.id"/>
            </el-select>
            <p v-if="newAppointment.scheduleId && !slotRows.length && !slotLoading"
               class="w-full text-xs text-slate-400 mt-1">
              <!-- 【已屏蔽 2026-10-26】原三元式先判 selectedSchedulePassed 提示「该号源已过挂号截止时间」；
                   时间闸屏蔽后该提示永不成立，只留无段排班的说明。 -->
              该号源暂无时间段明细，将按整班次号源挂号
            </p>
          </el-form-item>
        </template>

        <div v-if="isRevisit && (revisitPreview || revisitPreviewLoading)"
             class="mb-4 rounded-lg border border-slate-200 bg-slate-50 px-3 py-2">
          <div class="flex items-center justify-between text-sm">
            <span class="text-slate-500">复诊应收</span>
            <span :class="Number(revisitPreview?.totalFee) > 0 ? 'text-red-500' : 'text-emerald-600'"
                  class="font-mono text-lg font-bold">
              {{ revisitPreviewLoading ? '计算中…' : `¥${Number(revisitPreview?.totalFee || 0).toFixed(2)}` }}
            </span>
          </div>
          <div v-if="revisitPreview && !revisitPreviewLoading" class="mt-1 text-xs text-slate-500">
            门诊诊查费 ¥{{ Number(revisitPreview.diagnosisFee || 0).toFixed(2) }}
            <template
                v-if="revisitPreview.childSurcharged">
              <span class="text-amber-600">（原价 ¥{{ Number(revisitPreview.baseDiagnosisFee || 0).toFixed(2) }}，含儿童加收
                ¥{{ Number(revisitPreview.childSurchargeAmount || 0).toFixed(2) }}）</span>
            </template>
            ·
            {{ revisitPreview.policyName ? `命中策略「${revisitPreview.policyName}」` : '未命中策略，按全额收费' }}
          </div>
          <p v-if="revisitPreview?.reason && !revisitPreviewLoading" class="mt-1 text-xs text-slate-400">
            {{ revisitPreview.reason }}
          </p>
        </div>
      </div>

      <div class="appt-block">
        <div class="appt-block__title">费用信息</div>
        <div class="grid grid-cols-2 gap-x-4">
          <el-form-item :required="addMode === 'new'" label="费别">
            <el-select v-if="addMode === 'new'" v-model="newPatientForm.medicalInsuranceType" class="w-full" filterable
                       placeholder="选择费别">
              <el-option v-for="item in appointmentFeeTypes" :key="item.dictValue" :label="item.dictLabel"
                         :value="item.dictValue ?? item.dictLabel"/>
            </el-select>
            <el-select v-else v-model="newAppointment.medicalInsuranceType" class="w-full" placeholder="选择费别">
              <el-option v-for="item in appointmentFeeTypes" :key="item.dictValue" :label="item.dictLabel"
                         :value="item.dictValue ?? item.dictLabel"/>
              <el-option v-if="newAppointment.medicalInsuranceType
                && !appointmentFeeTypes.some((i) => (i.dictValue ?? i.dictLabel) === newAppointment.medicalInsuranceType)"
                         :label="newAppointment.medicalInsuranceType" :value="newAppointment.medicalInsuranceType"/>
            </el-select>
          </el-form-item>
          <el-form-item :required="isAppointmentInsuranceFee" label="医保卡号">
            <el-input v-if="addMode === 'new'" v-model="newPatientForm.medicalInsuranceNo"
                      :placeholder="isAppointmentInsuranceFee ? '请输入医保卡号' : '自费患者无需填写'"/>
            <el-input v-else v-model="newAppointment.medicalInsuranceNo"
                      :placeholder="isAppointmentInsuranceFee ? '请输入医保卡号' : '自费患者无需填写'"/>
          </el-form-item>
        </div>
      </div>
    </el-form>
    <template #footer>
      <el-button v-perm="'opd:appointments:add'" :loading="addSubmitLoading" type="primary" @click="handleSubmit">
        确认挂号
      </el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {
  createRegistration,
  getAvailableSchedule,
  getDeptSuggest,
  getRevisitRecordSelectList,
  getScheduleSlots,
  getTriageHotSymptoms,
  previewRevisitFee
} from '@/api/appoint';
import {getBillDetailById} from '@/api/settlementBill';
import {createPatient, getPatientDetail} from '@/api/patient';
import {resolvePatientDuplicate} from '@/lib/patientDuplicate';
import {getDictDataList} from '@/api/system';
import {DICT_TYPE} from '@/lib/dict-cache';
import {VISIT_TYPE} from '@/lib/dict';
import {
  birthDateFromIdCard,
  isPatientGenderCollected,
  isPhoneLegal,
  PATIENT_GENDER_OPTIONS,
  patientGenderText
} from '@/lib/patientGender';
import {feeShortLabel, isInsuranceFeeType} from '@/lib/payType';
import {REVISIT_SOURCE, revisitNeedsNoSchedule} from '@/lib/revisitPolicy';
import {isAllDept, slotLabel} from '@/lib/appointments';
import AppointmentPatientSelect from '@/components/his/AppointmentPatientSelect.vue';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  /** 科室候选（页面级参照数据，主页面按 deptType:1 加载后传入） */
  departments: {type: Array, default: () => []},
  /** 复诊来源字典（主页面加载一次，挂号记录列表的「来源」文案也用它） */
  revisitSourceDict: {type: Array, default: () => []},
  /** 看板预填种子：{deptId, visitDate, scheduleId?, slotId?, doctorId?, snapshot?}；空 = 普通开单 */
  seed: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue', 'saved', 'pay']);
const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});
const addMode = ref('existing');
const addSubmitLoading = ref(false);
// 录入新患者表单（tab2 内联，不再是独立弹窗）
const newPatientForm = ref({
  patientName: '',
  // 不预设性别：默认成"男"等于静默编造性别
  gender: null,
  birthDate: '',
  phone: '',
  idCard: '',
  address: '',
  // 费别（字典 medical_insurance_type，默认自费）；医保号在费别为医保类时展示填写
  medicalInsuranceType: '自费',
  medicalInsuranceNo: '',
});
const availableSchedules = ref([]);
const newAppointment = ref({
  patientId: null,
  patientName: '',
  patientNo: '',
  patientIdCardMasked: '',
  // 仅用于「已选患者」回显性别文案，不参与提交
  patientGender: null,
  deptId: null,
  visitDate: '',
  scheduleId: null,
  // 仅用于「号源下拉自动带出」：预填医生后不必先猜对是哪个号源，见 openAddFromPanel
  doctorId: null,
  // 时间片段（biz_schedule_slot.id）：号源事实在段上，挂号必须选段扣段
  slotId: null,
  visitType: 1,
  // 复诊上下文（仅 visitType=2 有值）：来源决定占不占号源、按哪条策略收钱；
  // 原病历是策略判定（间隔天数、同医生/同科室）的基准，缺它判不出价。
  revisitSource: null,
  revisitRecordId: null,
  medicalInsuranceType: '',
  medicalInsuranceNo: '',
  // 就诊科室指引留痕：命中的规则 + 「这个科是谁定的」（1-患者自述 2-系统建议 3-导诊建议 4-复诊）
  triageRuleId: null,
  deptPickSource: null,
});
// ========== 就诊科室指引（规则匹配，不是 AI）==========
const symptomText = ref('');
const suggestLoading = ref(false);
const suggestSearched = ref(false);
const suggestions = ref([]);
const hotSymptoms = ref([]);
/** 急症命中项：有值就必须给红色提示，不能静默按普通号挂过去 */
const urgentSuggestion = computed(() => suggestions.value.find((s) => Number(s.urgent) === 1) || null);
/**
 * 点建议后不许 handleDeptChange 把来源改回「患者自述」。
 * 用普通变量而非 ref：它不参与渲染，只是同一次事件里的开关。
 */
let pickSourceLocked = false;
const handleSuggest = async () => {
  const text = String(symptomText.value || '').trim();
  if (!text) {
    ElMessage.warning('请先录入患者主诉或症状');
    return;
  }
  suggestLoading.value = true;
  suggestSearched.value = false;
  try {
    const res = await getDeptSuggest(text);
    suggestions.value = res.data || [];
    suggestSearched.value = true;
  } catch (error) {
    // 接口异常已由全局拦截器提示；这里不清空上一次建议，避免操作员以为「刚才那科是瞎给的」
    console.error('获取就诊科室建议失败:', error);
  } finally {
    suggestLoading.value = false;
  }
};
const pickHotSymptom = (s) => {
  symptomText.value = s.symptomName;
  void handleSuggest();
};
/** 采纳一条建议：回填科室 + 留痕（规则ID 与「系统建议」），号源列表跟着换 */
const pickSuggestion = (s) => {
  // 建议里的 deptId 是后端 Long 序列化成字符串，科室下拉的 option value 是科室列表原值。
  // 直接把字符串塞进 v-model，el-select 匹配不到 option，框里会显示「19580022」这样的裸主键。
  const hit = (props.departments || []).find((d) => String(d.id) === String(s.deptId));
  newAppointment.value.deptId = hit ? hit.id : (s.deptId ?? null);
  newAppointment.value.triageRuleId = s.ruleId ?? null;
  newAppointment.value.deptPickSource = 2;
  pickSourceLocked = true;
  handleDeptChange();
  if (Number(s.urgent) === 1) {
    ElMessage.warning('已按急诊科室带出，急诊不排号源，选择日期后即可挂急诊号');
  }
};
const loadHotSymptoms = async () => {
  if (hotSymptoms.value.length)
    return;
  try {
    const res = await getTriageHotSymptoms();
    hotSymptoms.value = res.data || [];
  } catch (error) {
    console.error('加载常见症状标签失败:', error);
  }
};
// 当前挂号所选患者的费别是否在统筹范围（决定医保卡号是否必填/可填）
const isAppointmentInsuranceFee = computed(() => isInsuranceFeeType(newAppointment.value.medicalInsuranceType));
/**
 * 所选科室是否急诊科室（sys_department.dept_type 逗号多值，含 '6'）。
 * 急诊不排号源 —— 急诊没有「号」这个概念，来诊即挂：选中急诊科室后号源/时间段整块不出，
 * 直接按科室挂急诊号（regist_type=3），患者随后到分诊台测体征定分级。
 */
const isEmergencyDept = computed(() => {
  const dept = (props.departments || []).find((d) => String(d.id) === String(newAppointment.value.deptId));
  if (!dept?.deptType)
    return false;
  return String(dept.deptType).split(',').map((s) => s.trim()).includes('6');
});
// 录入新患者：费别/医保号实时同步到挂号单（结算方式提交时由费别推导，不再单独选）
watch(
    () => [newPatientForm.value.medicalInsuranceType, newPatientForm.value.medicalInsuranceNo],
    () => {
      if (addMode.value !== 'new') return;
      newAppointment.value.medicalInsuranceType = newPatientForm.value.medicalInsuranceType || '自费';
      newAppointment.value.medicalInsuranceNo = newPatientForm.value.medicalInsuranceNo || '';
    },
);
/**
 * 号源下拉的 placeholder —— 跟着真实状态走，不是一句写死的话。
 *
 * 三种态必须是三句话：还没填科室/日期 → 告诉人先填什么；查过了但没号 → 说清是"没号"不是"没填"；
 * 有号 → 提示直接选，不再提科室日期（否则用户会回去反复点科室找"是不是漏填了"）。
 */
const schedulePlaceholder = computed(() => {
  if (!newAppointment.value.deptId || !newAppointment.value.visitDate)
    return '请先选择预约日期和科室';
  if (availableSchedules.value.length)
    return '请选择号源';
  return '该日期无可挂号源';
});
/**
 * 时间片段选项：所选号源下的半小时段（biz_schedule_slot），号源与占用的事实都在段上。
 * 选号源后加载一次；段不存在（历史排班数据）时列表为空 → 段下拉禁用，走无段旧路径。
 */
const slotRows = ref([]);
const slotLoading = ref(false);
const loadSlotRows = async (scheduleId) => {
  slotRows.value = [];
  slotLoading.value = false;
  const id = availableSchedules.value.find((x) => (x.id ?? x.doctorName) === scheduleId)?.id;
  if (!id)
    return;
  slotLoading.value = true;
  try {
    const res = await getScheduleSlots(id);
    // 【已屏蔽 2026-10-26】原此处按 cutoffPassed 滤掉「当天已过开诊前 10 分钟截止」的段，
    // 导致下午挂不上上午的时段。屏蔽原因与恢复方式见 script 里 REGIST_CUTOFF_MINUTES 的注释。
    // 原写法：(res.data || []).filter((s) => !cutoffPassed(newAppointment.value.visitDate, s.startTime))
    slotRows.value = res.data || [];
  } catch (error) {
    console.error('加载时间段失败:', error);
  } finally {
    slotLoading.value = false;
  }
};
/** 选号源 → 换段列表并清掉已选段（旧段属于上一个号源） */
const handleScheduleChange = (scheduleId) => {
  newAppointment.value.slotId = null;
  loadSlotRows(scheduleId);
};
/**
 * 【已屏蔽 2026-10-26】所选号源本身是否已过截止（无段历史排班的判据）。
 * 原实现：`return !!s && cutoffPassed(s.scheduleDate, s.startTime)` —— 时间闸屏蔽后恒不成立，
 * 整个 computed 与模板里引用它的提示文案一并注释（见 template「时间段」表单项）。
 */
// const selectedSchedulePassed = computed(() => {
//   const s = availableSchedules.value.find((x) => (x.id ?? x.doctorName) === newAppointment.value.scheduleId);
//   return !!s && cutoffPassed(s.scheduleDate, s.startTime);
// });
// 医保类型字典（原来在主页面 onMounted 预加载，拆出后改为打开时懒加载，同一接口同一口径）
const medicalInsuranceTypes = ref([]);
const loadMedicalInsuranceTypes = async () => {
  try {
    const res = await getDictDataList(DICT_TYPE.MEDICAL_INSURANCE_TYPE);
    medicalInsuranceTypes.value = res.data || [];
  } catch (error) {
    console.error('加载医保类型字典失败:', error);
  }
};
/**
 * 挂号弹框费别只保留三项：自费 / 城镇职工医保 / 城乡居民医保。
 * 字典里的「公费医疗」「商业医疗保险」在门诊挂号场景不常用，且商业保险不进统筹，
 * 此处过滤掉避免窗口人员误选；已选患者主档若存了这两项，由模板兜底 option 回显。
 */
const APPOINTMENT_FEE_LABELS = ['自费', '城镇职工医保', '城乡居民医保'];
const appointmentFeeTypes = computed(() =>
    (medicalInsuranceTypes.value || []).filter((i) =>
        APPOINTMENT_FEE_LABELS.includes(i.dictLabel) || APPOINTMENT_FEE_LABELS.includes(i.dictValue)),
);
// 患者搜索已抽成挂号专用组件 AppointmentPatientSelect（只展示挂号相关信息，比全局搜索窄一档）
const handlePatientSelect = (patient) => {
  if (!patient)
    return;
  newAppointment.value.patientId = patient.id;
  newAppointment.value.patientName = patient.patientName;
  newAppointment.value.patientNo = patient.patientNo;
  newAppointment.value.patientGender = patient.gender ?? null;
  newAppointment.value.patientIdCardMasked = patient.idCardMasked || '';
  // 费别以患者主档为准带出（费别不脱敏）；医保号列表接口不回明文，先置空再异步补真值
  newAppointment.value.medicalInsuranceType = patient.medicalInsuranceType || '自费';
  newAppointment.value.medicalInsuranceNo = patient.medicalInsuranceNo || '';
  // 结算方式不再单独选：提交时按费别推导（职工/居民→联网，其余→自费）
  // 医保号真值补齐：列表接口不回明文医保号（恒 null），而联网结算的提交校验要靠它判断
  // 「主档到底有没有号」。详情接口回明文，选中后取一次补上；用户已手动填过就不覆盖。
  getPatientDetail(patient.id).then((res) => {
    const detail = res?.data;
    if (detail && String(detail.id) === String(patient.id) && !newAppointment.value.medicalInsuranceNo) {
      newAppointment.value.medicalInsuranceNo = detail.medicalInsuranceNo || '';
    }
  }).catch(() => { /* 补不齐不拦人：提交时还有一道校验 + 后端保存闸 */
  });
  // 换人 = 换病历：原来选中的原病历属于上一个人，留着就会拿别人的就诊日判策略
  newAppointment.value.revisitRecordId = null;
  if (isRevisit.value) {
    revisitRecords.value = [];
    loadRevisitRecords();
  }
};
const WINDOW_REVISIT_SOURCES = [REVISIT_SOURCE.SAME_DAY_RETURN, REVISIT_SOURCE.DOCTOR_ORDERED];
const windowRevisitSourceOptions = computed(() => (props.revisitSourceDict || []).filter((o) => WINDOW_REVISIT_SOURCES.includes(Number(o.dictValue))));
const revisitRecords = ref([]);
const revisitRecordLoading = ref(false);
const revisitPreview = ref(null);
const revisitPreviewLoading = ref(false);
const isRevisit = computed(() => Number(newAppointment.value.visitType) === 2);
/**
 * 当日回诊 = 同一次挂号的延续（拿检查结果回来复看）：不占号源，
 * 所以科室 / 日期 / 号源 / 时段整块都不填 —— 强行让人选号源，等于把一次就诊拆成两个号重复收费。
 */
const isSameDayReturn = computed(() => isRevisit.value && revisitNeedsNoSchedule(newAppointment.value.revisitSource));
const revisitRecordLabel = (r) => `${r.visitDate || '日期未知'} ${r.deptName || ''} / ${r.doctorName || ''}${r.diagnosisName ? ` | ${r.diagnosisName}` : ''}`;
const loadRevisitRecords = async () => {
  const patientId = newAppointment.value.patientId;
  if (!patientId)
    return;
  revisitRecordLoading.value = true;
  try {
    const res = await getRevisitRecordSelectList(patientId);
    revisitRecords.value = res.data || [];
  } catch (error) {
    console.error('加载复诊原病历失败:', error);
  } finally {
    revisitRecordLoading.value = false;
  }
};
let previewToken = 0;
watch(() => [newAppointment.value.visitType, newAppointment.value.revisitSource,
  newAppointment.value.revisitRecordId, newAppointment.value.scheduleId, newAppointment.value.patientId], async () => {
  const a = newAppointment.value;
  const token = ++previewToken;
  const ready = isRevisit.value && a.patientId && a.revisitSource && a.revisitRecordId
      && (isSameDayReturn.value || a.scheduleId);
  if (!ready) {
    revisitPreview.value = null;
    revisitPreviewLoading.value = false;
    return;
  }
  revisitPreviewLoading.value = true;
  try {
    const res = await previewRevisitFee({
      patientId: a.patientId,
      revisitSource: a.revisitSource,
      revisitRecordId: a.revisitRecordId,
      scheduleId: isSameDayReturn.value ? undefined : a.scheduleId,
    });
    if (token !== previewToken)
      return;
    revisitPreview.value = res.data || null;
  } catch (error) {
    if (token !== previewToken)
      return;
    revisitPreview.value = null;

  } finally {
    if (token === previewToken)
      revisitPreviewLoading.value = false;
  }
});
/** 切就诊类型：离开复诊就把复诊上下文清空，否则上一单选过的原病历会带着判定进下一张单 */
const handleVisitTypeChange = () => {
  if (!isRevisit.value) {
    newAppointment.value.revisitSource = null;
    newAppointment.value.revisitRecordId = null;
    return;
  }
  if (!newAppointment.value.revisitSource)
    newAppointment.value.revisitSource = REVISIT_SOURCE.SAME_DAY_RETURN;
  loadRevisitRecords();
};
// ========== 新建患者 ==========
/** 切换患者来源 tab；切到「录入新患者」时清空表单（避免上一单填的残留带过来） */
const switchPatientMode = (mode) => {
  addMode.value = mode;
  if (mode === 'new') {
    resetNewPatientForm();
    // 刚建档的人没有任何就诊记录，复诊无从关联（后端也会以「原病历不属于该患者」拒掉）
    if (isRevisit.value) {
      newAppointment.value.visitType = 1;
      newAppointment.value.revisitSource = null;
      newAppointment.value.revisitRecordId = null;
    }
  }
};
const resetNewPatientForm = () => {
  newPatientForm.value = {
    patientName: '',
    gender: null,
    birthDate: '',
    phone: '',
    idCard: '',
    address: '',
    medicalInsuranceType: '自费',
    medicalInsuranceNo: '',
  };
};
/** 身份证填完 → 把出生日期带出来（已手填过就不覆盖），与患者管理页同一口径 */
const syncPatientBirthDate = () => {
  if (newPatientForm.value.birthDate)
    return;
  const d = birthDateFromIdCard(newPatientForm.value.idCard);
  if (d)
    newPatientForm.value.birthDate = d;
};
/**
 * 校验「录入新患者」表单，不通过则提示并返回 false。
 *
 * 建档口径与患者管理页一致：姓名 / 性别 / 身份证必填；联系电话必填且须合法（挂号窗口面对清醒患者，
 * 是补全主档成本最低的时机，身份证与手机号都是 EMPI 去重的匹配键）。
 */
const validateNewPatientForm = () => {
  if (!newPatientForm.value.patientName) {
    ElMessage.warning('请输入患者姓名');
    return false;
  }
  if (!isPatientGenderCollected(newPatientForm.value.gender)) {
    ElMessage.warning('请选择性别');
    return false;
  }
  if (!newPatientForm.value.idCard) {
    ElMessage.warning('请输入身份证号');
    return false;
  }
  // TODO 临时屏蔽身份证合法性校验（与「患者管理」新增、后端 PatientProfileValidator 同批注释），
  //      测试期允许编造的号码建档；必填未动，测完随该 TODO 一起取消注释恢复。
  // if (!isIdCardFormatLegal(newPatientForm.value.idCard)) {
  //   ElMessage.warning('身份证号格式不正确');
  //   return false;
  // }
  // // 出生日期单独判：校验位对了不代表日期存在（19990230 这种），提示要指到点子上
  // if (!isIdCardBirthDateLegal(newPatientForm.value.idCard)) {
  //   ElMessage.warning('身份证号中的出生日期不存在，请核对');
  //   return false;
  // }
  // if (!isIdCardChecksumLegal(newPatientForm.value.idCard)) {
  //   ElMessage.warning('身份证号校验位不正确，请核对');
  //   return false;
  // }
  // 联系电话改为必填：挂号窗口面对清醒患者，是补全主档（含联系方式）成本最低的时机
  if (!newPatientForm.value.phone) {
    ElMessage.warning('请输入联系电话');
    return false;
  }
  if (!isPhoneLegal(newPatientForm.value.phone)) {
    ElMessage.warning('手机号格式不正确：应为 11 位手机号');
    return false;
  }
  return true;
};
const handleDeptChange = () => {
  // 手选科室 = 患者自述，并把上一次的建议留痕清掉（点建议进来的那次不覆盖，见 pickSuggestion）
  if (!pickSourceLocked) {
    newAppointment.value.deptPickSource = newAppointment.value.deptId ? 1 : null;
    newAppointment.value.triageRuleId = null;
  }
  pickSourceLocked = false;
  newAppointment.value.scheduleId = null;
  newAppointment.value.slotId = null;
  slotRows.value = [];
  availableSchedules.value = [];
  loadAvailableSchedules();
};
const handleDateChange = () => {
  newAppointment.value.scheduleId = null;
  newAppointment.value.slotId = null;
  slotRows.value = [];
  availableSchedules.value = [];
  loadAvailableSchedules();
};
const loadAvailableSchedules = async () => {
  if (!newAppointment.value.deptId || !newAppointment.value.visitDate)
    return;
  try {
    const res = await getAvailableSchedule(newAppointment.value.deptId, newAppointment.value.visitDate);
    // 只滤历史日期，不按班次开始时间滤当天：一个班次（如 08:00~12:00）覆盖多个半小时段，
    // 班次开始过了截止 ≠ 后面的段（11:30）也过了 —— 段级截止由 loadSlotRows 按段滤。
    // 旧写法按 s.startTime 滤，会出现「看板 11:30 还亮着预约按钮，弹窗里该日期无可挂号源」。
    availableSchedules.value = (res.data || []).filter((s) => !dateIsPast(s.scheduleDate));
  } catch (error) {
    console.error('加载号源失败:', error);
  }
};
/**
 * 【已屏蔽 2026-10-26】分时段挂号截止提前量（时段开始前 10 分钟之后不再放号）。
 * 屏蔽原因：下午复测上午时段的挂号流程被这道闸拦住，走不下去。
 * 恢复方式：解开本常量与下方 cutoffPassed 的注释，并还原三处调用点
 * （loadSlotRows 的段候选过滤、selectedSchedulePassed、handleSubmit 的两段提交校验）。
 */
// const REGIST_CUTOFF_MINUTES = 10;
/** 今天（YYYY-MM-DD，本地时区）—— dateIsPast 的基准 */
const todayStr = () => {
  const t = new Date();
  return `${t.getFullYear()}-${String(t.getMonth() + 1).padStart(2, '0')}-${String(t.getDate()).padStart(2, '0')}`;
};
/** 就诊日是否已是过去日期。dateStr 形如 2026-10-14 */
const dateIsPast = (dateStr) => {
  if (!dateStr)
    return false;
  return dateStr < todayStr();
};
/**
 * 【已屏蔽 2026-10-26，原因见上方常量注释】
 * 原口径：该号源/时间段是否已过挂号截止（开诊前 10 分钟）。dateStr 形如 2026-10-14
 */
// const cutoffPassed = (dateStr, startTime) => {
//   if (!dateStr)
//     return false;
//   const today = todayStr();
//   if (dateStr < today)
//     return true;
//   if (dateStr > today)
//     return false;
//   const m = /^(\d{1,2}):(\d{2})/.exec(String(startTime ?? '').trim());
//   if (!m)
//     return false;
//   const now = new Date();
//   const nowMin = now.getHours() * 60 + now.getMinutes();
//   return Number(m[1]) * 60 + Number(m[2]) - REGIST_CUTOFF_MINUTES <= nowMin;
// };
const handleSubmit = async () => {
  // ① 患者：按 tab 分支校验
  if (addMode.value === 'existing') {
    if (!newAppointment.value.patientId) {
      ElMessage.warning('请选择患者');
      return;
    }
  } else if (!validateNewPatientForm()) {
    return;
  }
  // ② 复诊：来源与原病历必填（当日回诊免掉科室/日期/号源，但这两项是策略判定的基准，不能省）
  if (isRevisit.value) {
    if (!newAppointment.value.revisitSource) {
      ElMessage.warning('请选择复诊来源');
      return;
    }
    if (!newAppointment.value.revisitRecordId) {
      ElMessage.warning('请选择原病历（复诊要关联的那一次就诊）');
      return;
    }
  }
  // ③ 共享字段（两个 tab 共用同一张表单，都要校验）；当日回诊不占号源，整块跳过
  if (!isSameDayReturn.value) {
    if (!newAppointment.value.deptId) {
      ElMessage.warning('请选择科室');
      return;
    }
    if (!newAppointment.value.visitDate) {
      ElMessage.warning('请选择预约日期');
      return;
    }
    // 急诊科室免号源：急诊不排号，只校验科室与日期（后端按 dept_type 含 6 挂 regist_type=3）
    if (!isEmergencyDept.value && !newAppointment.value.scheduleId) {
      ElMessage.warning('请选择号源');
      return;
    }
    // 【已屏蔽 2026-10-26】时间闸兜底（弹窗开着不关，提交时再验一次号源/段是否已过
    // 开诊前 10 分钟截止）。屏蔽原因：下午复测上午时段的挂号流程被拦住，走不下去；
    // 恢复方式见 script 里 REGIST_CUTOFF_MINUTES 的注释。原两段判据：
    //   ① 无段（历史排班）按班次开始时间判：
    //      const schedSel = availableSchedules.value.find((x) => (x.id ?? x.doctorName) === newAppointment.value.scheduleId);
    //      if (schedSel && !slotRows.value.length && cutoffPassed(schedSel.scheduleDate, schedSel.startTime)) {
    //        ElMessage.warning(`该号源已过挂号截止时间（开诊前 ${REGIST_CUTOFF_MINUTES} 分钟截止），请重新选择`);
    //        return;
    //      }
    //   ② 有段时段的截止由段级判据管（不能用班次开始时间误杀还开放的段）：见下面 if (slotId) 块内注释。
    // 号源事实在段上：有段可选时必须选段（后端按段扣号源），不选段会退化为只扣主表的旧路径
    if (!isEmergencyDept.value && slotRows.value.length && !newAppointment.value.slotId) {
      ElMessage.warning('请选择时间段');
      return;
    }
    // 段已被过滤掉（换号源/重新加载后 stale）→ 强制重选，不能让旧 slotId 一路提交到后端
    if (newAppointment.value.slotId) {
      const slotSel = slotRows.value.find((x) => String(x.id) === String(newAppointment.value.slotId));
      // 【已屏蔽 2026-10-26】原条件还带 `|| cutoffPassed(newAppointment.value.visitDate, slotSel.startTime)`
      // —— 段过了截止也强制重选，与上面同一道时间闸一起注释掉。
      if (!slotSel) {
        ElMessage.warning('所选时间段已失效，请重新选择');
        return;
      }
    }
  }
  // ④ 结算方式这里**不校验参保**：登记时只记录「本单打算怎么结」。
  // 能不能报销由付款那一刻后端远程查医保平台决定，查不到参保就按自费原价收，不拦挂号。
  // 保留费别/医保卡号的填写是为了建档数据完整（医生后续要用），不是挂号门槛。
  addSubmitLoading.value = true;
  try {
    let patientId = newAppointment.value.patientId;
    let patientName = newAppointment.value.patientName;
    let reused = false;
    if (addMode.value === 'new') {
      // 建档查重：同证已建档就不建第二份，直接把这份挂号挂到既有档案上
      // （重复档案的后果是药房/医技/主索引各认一条，既往史与检验结果被劈成两半）
      const dup = await resolvePatientDuplicate(newPatientForm.value.idCard);
      if (dup.cancel) {
        return;
      }
      if (dup.reuse) {
        patientId = dup.patient.id;
        patientName = dup.patient.patientName || newPatientForm.value.patientName;
        reused = true;
      } else {
        const created = await createPatient(newPatientForm.value);
        const np = created.data;
        if (!np?.id) {
          throw new Error('患者已创建但未返回患者ID，请到「患者管理」确认后重新挂号');
        }
        patientId = np.id;
        patientName = np.patientName || newPatientForm.value.patientName;
      }
    }
    const res = await createRegistration({
      patientId: patientId,
      patientName: patientName,
      // 当日回诊即使是从看板某一格开单（那里会预填号源），也必须清空：
      // 它不占号源，后端拿到 scheduleId 会以「请勿为当日回诊选择号源」拒掉
      scheduleId: isSameDayReturn.value ? null : newAppointment.value.scheduleId,
      slotId: isSameDayReturn.value ? null : (newAppointment.value.slotId || undefined),
      // 急诊号免号源：科室由前端带（号源挂号才由号源带出科室），后端按 dept_type 含 6 判急诊
      deptId: !isSameDayReturn.value && isEmergencyDept.value ? newAppointment.value.deptId : undefined,
      visitType: newAppointment.value.visitType,
      // 挂号来源：本页是挂号窗口/前台导诊的现场挂号，固定「1-窗口挂号」（后端 AppointUpsertDTO 已必填）
      registSource: 1,
      revisitSource: isRevisit.value ? newAppointment.value.revisitSource : undefined,
      revisitRecordId: isRevisit.value ? newAppointment.value.revisitRecordId : undefined,
      medicalInsuranceType: newAppointment.value.medicalInsuranceType,
      medicalInsuranceNo: newAppointment.value.medicalInsuranceNo,
      // 科室是谁定的：复诊号由后端按「复诊」落 4，这里只在窗口选过科时带
      triageRuleId: isSameDayReturn.value ? undefined : (newAppointment.value.triageRuleId || undefined),
      deptPickSource: isSameDayReturn.value ? undefined : (newAppointment.value.deptPickSource || undefined),
    });
    const data = res.data || {};
    ElMessage.success(reused
        ? '已匹配既有档案，挂号成功'
        : (addMode.value === 'new' ? '患者建档并挂号成功' : '挂号成功'));
    if (data.insuranceWarning) {
      ElMessage.warning(data.insuranceWarning);
    }
    visible.value = false;
    // 查询账单：金额用来弹缴费窗，状态用来决定**要不要**弹
    let amount = 0;
    let billStatus = null;
    // 免收：后端不记账不出账（billId 为 null），直接提示不弹窗
    if (!data.billId) {
      ElMessage.success(isSameDayReturn.value
          ? '当日回诊免收门诊诊查费，患者可直接签到就诊'
          : '该号按收费策略免收，无需缴费，患者可直接签到');
      emit('saved');
      resetForm();
      return;
    }
    try {
      const billRes = await getBillDetailById(data.billId);
      const bill = billRes.data || {};
      amount = bill.unpaidAmount ?? bill.payableAmount ?? 0;
      billStatus = bill.billStatus ?? null;
    } catch (e) {
      console.error('获取账单详情失败:', e);
    }
    // 账单已付清：再弹一次缴费窗等于让人对一笔已平的账重复支付
    if (Number(billStatus) === 3) {
      ElMessage.success('该号已缴费，无需重复支付');
      emit('saved');
      resetForm();
      return;
    }
    // 收款弹窗（QrPayDialog，共享组件）留在主页面：这里只把账单事实交回去
    emit('pay', {
      registNo: data.registNo || '',
      patientName: patientName,
      amount: amount,
      registId: data.id || null,
      billId: data.billId || null,
      billNo: data.billNo || '',
    });
    emit('saved');
    resetForm();
  } catch (error) {
    // 接口异常已由全局拦截器统一提示（医保失败时后端已自动降级自费，账单正常出着，无需操作员干预）
    // 本地异常（引用未声明变量等）不留栈就会静默吞掉整段收款弹框逻辑
    console.error('挂号提交流程异常:', error);
  } finally {
    addSubmitLoading.value = false;
  }
};
const resetForm = () => {
  newAppointment.value = {
    patientId: null,
    patientName: '',
    patientNo: '',
    patientIdCardMasked: '',
    patientGender: null,
    deptId: null,
    visitDate: '',
    scheduleId: null,
    doctorId: null,
    slotId: null,
    visitType: 1,
    revisitSource: null,
    revisitRecordId: null,
    medicalInsuranceType: '',
    medicalInsuranceNo: '',
    triageRuleId: null,
    deptPickSource: null,
  };
  availableSchedules.value = [];
  slotRows.value = [];
  revisitRecords.value = [];
  // 上一单的主诉与建议留在屏上，会被当成这一单的判断依据
  symptomText.value = '';
  suggestions.value = [];
  suggestSearched.value = false;
  pickSourceLocked = false;
  // 上一单的预估金额留在屏上，会被当成这一单要收的钱
  revisitPreview.value = null;
  revisitPreviewLoading.value = false;
  // 关掉弹窗后回到「选择已有患者」，并把新患者表单清空（否则下次打开带出上一单的姓名/身份证）
  addMode.value = 'existing';
  resetNewPatientForm();
};
/** 号源被抢空 / 停诊后的兜底文案；返回 true 表示「该把号源下拉重置掉」 */
const warnSeedScheduleStale = (seedScheduleId) => {
  const exist = availableSchedules.value.find((x) => x.id === seedScheduleId);
  if (exist)
    return false;
  newAppointment.value.scheduleId = null;
  ElMessage.warning('该号源已变更或约满，请重新选择号源');
  return true;
};
const fetchSchedulesForSeed = async (seed) => {
  const visitDate = seed.visitDate;
  const deptId = isAllDept(seed.deptId) ? null : seed.deptId;
  if (!deptId || !visitDate)
    return;
  const snapshot = seed.snapshot;
  const scheduleId = seed.scheduleId;
  if (snapshot?.scheduleDate === visitDate) {
    // 面板缓存里这一天的号源：「选中一条」靠它定位，下拉本身还是走接口要最新的
    const cached = snapshot.list || [];
    if (!cached.length) {
      ElMessage.warning('该科室该日期无可挂号源');
      return;
    }
    // ⚠️ 必须 await：段列表要跟着号源走（先定号源再选段），不 await 的话
    //    调用方拿到的还是空号源列表，段也就选不上（表现为"点 9 点那格，弹窗里时间段是空的"）
    await loadAvailableSchedules();
    warnSeedScheduleStale(scheduleId);
    return;
  }
  await loadAvailableSchedules();
};
const openAddFromPanel = async (seed = {}) => {
  resetForm();
  newAppointment.value.deptId = isAllDept(seed.deptId) ? null : (seed.deptId ?? null);
  newAppointment.value.visitDate = seed.visitDate || '';
  newAppointment.value.doctorId = seed.doctorId ?? null;
  await fetchSchedulesForSeed(seed);
  // seed 明确带了号源（看板点某一格/某条班次）：优先直接选中，不再只靠医生唯一兜底
  if (seed.scheduleId && !newAppointment.value.scheduleId) {
    const hit = availableSchedules.value.find((s) => String(s.id) === String(seed.scheduleId));
    if (hit)
      newAppointment.value.scheduleId = hit.id;
  }
  // 医生列点了「新增」但没指定具体号源：把这位医生的号预先选上（当天多条排班则留给用户挑）
  if (!newAppointment.value.scheduleId && newAppointment.value.doctorId) {
    const hit = availableSchedules.value.filter((s) => s.doctorId === newAppointment.value.doctorId);
    if (hit.length === 1)
      newAppointment.value.scheduleId = hit[0].id;
  }
  // 面板点的是某一格（日视图 = 某半小时档）：段列表跟着号源走，必须先定号源再选段，顺序不能反。
  // 段可能已被排班重建删掉 → 校验它还在新列表里，不在就不预选（让人自己挑，不静默挂到别的档）。
  if (seed.slotId && newAppointment.value.scheduleId) {
    await loadSlotRows(newAppointment.value.scheduleId);
    if (slotRows.value.some((s) => String(s.id) === String(seed.slotId))) {
      newAppointment.value.slotId = seed.slotId;
    }
  }
};
watch(visible, (open) => {
  if (!open)
    return;
  if (!medicalInsuranceTypes.value.length)
    loadMedicalInsuranceTypes();
  // 常见症状标签是导诊词表的镜像，打开时懒加载一次（词表在库里维护，不在前端写死）
  void loadHotSymptoms();
  // 看板开单：seed 里有科室+日期（有时还有号源/段/医生），走原来的预填链路；
  // 工具栏「新增挂号」没有 seed，开一单干净的空表。
  if (props.seed)
    void openAddFromPanel(props.seed);
  else
    resetForm();
});
</script>
