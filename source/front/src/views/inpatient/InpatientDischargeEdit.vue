<template>
  <el-dialog v-model="visible" destroy-on-close title="出院办理（出院记录 → 证明交接 → 指导与结算）" top="4vh" width="880px">
    <div class="mb-3 rounded-lg bg-amber-50 p-3 text-xs text-amber-700">
      {{ dischargeForm.patientName }} · {{ dischargeForm.admissionNo }} —— 提交后：床位释放、入院状态置已出院、
      病案首页回写住院天数与离院方式，并自动判定 31 日内再入院。
    </div>

    <el-steps :active="activeStep" align-center class="mb-4" finish-status="success" simple>
      <el-step title="出院记录" :description="recordSigned ? '已签名' : '可出院后24h内补录'"/>
      <el-step title="证明与交接" description="诊断证明 / 出院证 / 休息证明 / 交接单"/>
      <el-step title="指导与结算" description="出院指导 / 结算通知 / 结算确认单"/>
    </el-steps>

    <!-- 第一步：出院记录（病历文书 type=7/8，签名后才是出院依据） -->
    <el-scrollbar v-if="activeStep === 0" max-height="56vh">
      <div class="pr-2">
        <div class="mb-3 rounded-lg border border-sky-200 bg-sky-50 p-3 text-xs text-sky-700">
          出院记录按国家病案质控口径应在<strong>出院后 24 小时内</strong>完成（MER-TL-03）；也可在离院前写完。
          未签名不阻断本次出院，但会写进出院备注作为待补项。医院若启用强制模式（后端配置
          <code>his.discharge.require-record=true</code>），则必须签名后才能出院。
        </div>
        <InpatientDischargeAssessment
            v-if="dischargeForm.admissionId"
            :admission-id="dischargeForm.admissionId"
            :attending-doctor-id="admission?.admitDoctorId"
            class="mb-3"
            @signed="onAssessmentSigned"/>
        <InpatientDischargeRecord
            v-if="dischargeForm.admissionId"
            :admission="admission"
            :admission-id="dischargeForm.admissionId"
            :death-flag="dischargeForm.deathFlag"
            :hospital-name="hospitalName"
            :print-meta="printMeta"
            @changed="loadAdmission"
            @signed="onRecordSigned"/>
      </div>
    </el-scrollbar>

    <!-- 第二步：诊断证明 / 出院证 / 出院交接单 -->
    <el-scrollbar v-else-if="activeStep === 1" max-height="56vh">
      <div class="pr-2">
        <InpatientDischargeDocs
            v-if="dischargeForm.admissionId"
            :admission="admission"
            :admission-id="dischargeForm.admissionId"
            :discharge-time="dischargeForm.dischargeTime"
            :death-flag="dischargeForm.deathFlag"
            :discharge-way="dischargeForm.dischargeWay"
            :hospital-name="hospitalName"
            :print-meta="printMeta"/>
      </div>
    </el-scrollbar>

    <!-- 第三步：离院信息 + 结算凭证打印 + 确认出院 -->
    <el-scrollbar v-else max-height="56vh">
      <div class="pr-2">
        <!-- 出院前置条件是「已结算」：后端硬拦，前端提前说清楚并给出口 -->
        <div v-if="notSettled"
             class="mb-3 flex items-start gap-3 rounded-lg border border-rose-200 bg-rose-50 p-3 text-xs text-rose-700"
             data-testid="discharge-need-settle">
          <div class="flex-1">
            <p class="font-medium">该住院尚未办理出院结算，现在提交出院会被拒绝。</p>
            <p class="mt-0.5">{{ settleHint || '请先到「住院结算」结清费用（欠费可办理欠费结算）再办出院。' }}</p>
            <p v-if="!canSettle" class="mt-0.5">
              当前岗位没有「住院结算」菜单，请通知出入院处或收费窗口办理结算后再办出院。
            </p>
          </div>
          <el-button v-if="canSettle" size="small" type="primary" @click="goSettle">去住院结算</el-button>
        </div>

        <div v-if="!assessmentSigned" class="mb-3 rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs text-amber-700">
          出院评估尚未签名。后端默认开启评估校验（<code>his.discharge.require-assessment=true</code>），
          未签名会被拒绝；请回第一步完成评估，或由本院配置关闭强制评估。
        </div>

        <!-- 护理侧核查：只提醒不阻断，护理评估不参与出院校验 -->
        <div v-if="nursingHints.length"
             class="mb-3 rounded-lg border border-slate-200 bg-slate-50 p-3 text-xs text-slate-600"
             data-testid="discharge-nursing-check">
          <p class="mb-1 font-medium text-slate-700">护理侧核查（只提醒，不阻断出院）</p>
          <ul class="list-disc pl-4">
            <li v-for="h in nursingHints" :key="h">{{ h }}</li>
          </ul>
        </div>

        <el-form :model="dischargeForm" label-width="110px">
          <div class="grid grid-cols-2 gap-x-4">
            <el-form-item label="离院方式" required>
              <el-select v-model="dischargeForm.dischargeWay" class="!w-full" @change="onDischargeWayChange">
                <el-option v-for="(label, code) in dischargeWayMap" :key="code" :label="label" :value="Number(code)"/>
              </el-select>
            </el-form-item>
            <el-form-item label="是否死亡">
              <el-radio-group v-model="dischargeForm.deathFlag" @change="onDeathFlagChange">
                <el-radio :value="0">否</el-radio>
                <el-radio :value="1">是</el-radio>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="出院时间">
              <el-date-picker
                  v-model="dischargeForm.dischargeTime"
                  class="!w-full"
                  placeholder="不填取当前时间"
                  type="datetime"
                  value-format="YYYY-MM-DD HH:mm:ss"
              />
            </el-form-item>
            <el-form-item label="出院医生">
              <el-select v-model="dischargeForm.dischargeDoctorId" class="!w-full" clearable placeholder="选择医生">
                <el-option v-for="e in employees" :key="e.id" :label="e.empName" :value="e.id"/>
              </el-select>
            </el-form-item>
            <el-form-item label="出院诊断">
              <IcdDiagnosisSelect
                  v-model:model-value="dischargeForm.dischargeDiagnosisCode"
                  v-model:name="dischargeForm.dischargeDiagnosis"
                  placeholder="输入诊断名称 / 编码搜索"/>
            </el-form-item>
          </div>
          <el-form-item label="出院小结">
            <el-input v-model="dischargeForm.dischargeSummary" :rows="2" placeholder="住院经过、治疗结果、出院带药与随访要求"
                      type="textarea"/>
          </el-form-item>
        </el-form>

        <div class="mb-2 mt-3 text-sm font-medium text-slate-700">出院指导（给患者带走的出院指导单）</div>
        <div class="grid grid-cols-2 gap-x-4">
          <el-form-item label="复诊日期" label-width="110px">
            <el-date-picker v-model="dischargeForm.followupDate" class="!w-full" placeholder="选择复诊日期"
                            type="date" value-format="YYYY-MM-DD"/>
          </el-form-item>
          <el-form-item label="指导医师" label-width="110px">
            <el-input :model-value="guideDoctorName" disabled/>
          </el-form-item>
        </div>
        <el-form-item label="用药指导" label-width="110px">
          <el-input v-model="dischargeForm.medicationGuide" :rows="2" type="textarea"
                    placeholder="药名、剂量、用法、疗程、漏服处理；与出院带药一致"/>
        </el-form-item>
        <div class="grid grid-cols-2 gap-x-4">
          <el-form-item label="饮食指导" label-width="110px">
            <el-input v-model="dischargeForm.dietGuide" :rows="2" type="textarea" placeholder="如：低盐低脂，每日食盐<5g"/>
          </el-form-item>
          <el-form-item label="活动/康复" label-width="110px">
            <el-input v-model="dischargeForm.activityGuide" :rows="2" type="textarea" placeholder="如：循序渐进，4 周内避免负重"/>
          </el-form-item>
        </div>

        <div class="mb-2 mt-3 text-sm font-medium text-slate-700">出院带药</div>
        <el-table :data="dischargeDrugs" empty-text="本次住院未开出院带药" max-height="180" size="small" stripe>
          <el-table-column label="药品" min-width="180">
            <template #default="{ row }">{{ row.drugName }}<span v-if="row.spec" class="text-gray-400 ml-1">{{ row.spec }}</span></template>
          </el-table-column>
          <el-table-column label="数量" prop="quantity" width="90">
            <template #default="{ row }">{{ row.quantity }} {{ row.unit || '' }}</template>
          </el-table-column>
          <el-table-column label="用法用量" min-width="200" prop="usageText"/>
          <el-table-column label="天数" prop="days" width="70"/>
          <el-table-column label="发药状态" prop="dispenseStatusText" width="90"/>
        </el-table>
        <div class="mt-2">
          <el-button :disabled="!dischargeDrugs.length" :loading="printing" @click="printDrugsDoc">打印出院带药清单</el-button>
        </div>
        <div class="mt-1 text-xs text-slate-400">
          出院带药走门诊处方时，患者需先到门诊缴费再到门诊药房取药；住院期间不能同时享受门诊统筹，须待住院结算关闭后再缴费。
        </div>

        <div class="mb-2 mt-3 text-sm font-medium text-slate-700">出院凭证</div>
        <div class="flex flex-wrap gap-2">
          <el-button :loading="printing" @click="printNoticeDoc">打印出院结算通知单</el-button>
          <el-button :loading="printing" @click="printGuideDoc">打印出院指导单</el-button>
          <el-button :disabled="!settled" :loading="printing" @click="printSettlementDoc">打印出院结算确认单</el-button>
          <el-button v-if="settlementDetail?.settleMode === 2" :loading="printing" @click="printInsuranceDoc">打印医保结算单</el-button>
          <el-button :disabled="!settled" :loading="printing" @click="printDailyBillDoc">打印医疗费用汇总清单</el-button>
        </div>
        <div class="mt-1 text-xs text-slate-400">
          结算通知单由护士站交患者去住院处（或护士站）结算；结算确认单与汇总清单在结算完成后打印。
        </div>
        <div class="mt-1 text-xs text-slate-400">
          每份文书打印时自动归档一份 PDF，按「住院号 / 日期」存放在服务器 cslk-data/uploads/dischargeArchive 下，无需另存。
        </div>

        <div class="mt-3 rounded-lg bg-slate-50 p-3 text-xs text-slate-500">
          死亡病例必须同时满足「是否死亡=是」与「离院方式=死亡」，两者不一致会被拒绝 —— 这两个字段是医保审核死亡病例的第一着眼点。
        </div>
      </div>
    </el-scrollbar>

    <template #footer>
      <span v-if="!recordSigned" class="mr-3 text-xs text-amber-600">出院记录待补录（出院后 24 小时内）</span>
      <el-button v-if="activeStep > 0" @click="activeStep--">上一步</el-button>
      <el-button v-if="activeStep < 2" type="primary" @click="nextStep">下一步</el-button>
      <el-button v-else v-perm="'ipd:inpatient:edit'" :disabled="notSettled" :loading="dischargeLoading"
                 type="primary" @click="submitDischarge">
        确认出院
      </el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, reactive, ref, watch} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {useRouter} from 'vue-router';
import {dischargeInpatient, getDischargePrintMeta, getInpatientDetail} from '@/api/inpatient';
import {dischargeDrugSelectList} from '@/api/dischargeDrug';
import {getAccountSummary, getDailyBill, getSettlementDetail} from '@/api/inpatientSettlement';
import {getDischargeNursingCheck} from '@/api/inpatientNursing';
import {getHospitalConfig} from '@/api/system';
import {printDailyBill, printDischargeDrugs, printDischargeGuide, printDischargeNotice, printInsuranceSettlement, printSettlement} from '@/lib/dischargePrint';
import {dischargeWayMap} from '@/lib/inpatient';
import {hasPerm} from '@/lib/perm';
import IcdDiagnosisSelect from '@/components/his/IcdDiagnosisSelect.vue';
import InpatientDischargeRecord from '@/components/his/InpatientDischargeRecord.vue';
import InpatientDischargeDocs from '@/components/his/InpatientDischargeDocs.vue';
import InpatientDischargeAssessment from '@/components/his/InpatientDischargeAssessment.vue';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 当前住院列表行：取 admissionId / patientName / admissionNo / 诊断兜底
  row: {type: Object, default: null},
  // 医生名册由主页面加载一次（入院登记弹框共用），以 prop 传下来
  employees: {type: Array, default: () => []},
});
const emit = defineEmits(['update:modelValue', 'saved']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const router = useRouter();
/** 是否配了「住院结算」菜单：没有就只给文字指引，不给跳不过去的按钮 */
const canSettle = computed(() => hasPerm('ipd:settlement:list'));
const dischargeLoading = ref(false);
const printing = ref(false);
/** 结算状态：null=没查到（不提示、不拦），false=未结算（禁止提交并给跳转） */
const settled = ref(null);
const settleHint = ref('');
/** 账务概览：出院结算通知单要用总额/预交金余额 */
const accountSummary = ref(null);
/** 结算明细：结算确认单、医保结算单、汇总清单共用，避免每次点打印都重新取数 */
const settlementDetail = ref(null);
const notSettled = computed(() => settled.value === false);

const activeStep = ref(0);
const recordSigned = ref(false);
const assessmentSigned = ref(false);
const admission = ref({});
/** 出院文书打印附加数据：主管医生签名笔迹 + 本次住院已发布检查/检验报告 */
const printMeta = ref({});
/** 出院带药：本次住院已开的带药单，打印清单给患者到门诊/药房取药 */
const dischargeDrugs = ref([]);
const hospitalName = ref('');
/** 出院前护理核查提示语：只提醒不阻断（出院的硬闸是「先结算 + 已签出院评估」） */
const nursingHints = ref([]);

const loadNursingCheck = async (admissionId) => {
  nursingHints.value = [];
  if (!admissionId)
    return;
  try {
    const res = await getDischargeNursingCheck({admissionId});
    nursingHints.value = res.data?.hints || [];
  } catch (e) {
    // 护理核查取不到不影响出院：失败只当没有提示
    console.error('出院前护理核查失败', e);
  }
};

const loadDischargeDrugs = async (admissionId) => {
  dischargeDrugs.value = [];
  if (!admissionId)
    return;
  try {
    const res = await dischargeDrugSelectList(admissionId);
    dischargeDrugs.value = res.data || [];
  } catch (e) {
    // 带药单只是出院清单的一项，取不到不影响出院办理
    console.error('加载出院带药失败', e);
  }
};

const loadSettleState = async (admissionId) => {
  settled.value = null;
  settleHint.value = '';
  accountSummary.value = null;
  settlementDetail.value = null;
  if (!admissionId)
    return;
  try {
    const res = await getAccountSummary(admissionId);
    accountSummary.value = res.data || null;
    settled.value = res.data?.settled === true;
    settleHint.value = res.data?.hintText || '';
    if (settled.value) {
      try {
        const detail = await getSettlementDetail(admissionId);
        settlementDetail.value = detail.data || null;
      } catch (e)  /* 明细取不到只影响打印，不影响出院主流程 */{
        console.error('查询结算明细失败', e);
      }
    }
  } catch (e)  /* 状态查询失败不阻断出院：真正的闸门在后端 */{
    console.error('查询结算状态失败', e);
  }
};

/** 住院详情：打印抬头、患者信息与诊断兜底都从这里来 */
const loadAdmission = async () => {
  if (!dischargeForm.admissionId)
    return;
  try {
    const [detailRes, metaRes] = await Promise.all([
      getInpatientDetail(dischargeForm.admissionId),
      getDischargePrintMeta(dischargeForm.admissionId).catch(() => null),
    ]);
    admission.value = detailRes.data?.admission || {};
    printMeta.value = metaRes?.data || {};
    loadDischargeDrugs(dischargeForm.admissionId);
  } catch (e) {
    console.error('加载住院详情失败', e);
  }
};

const loadHospital = async () => {
  try {
    const res = await getHospitalConfig();
    hospitalName.value = res.data?.hospitalName || '';
  } catch (e) {
    console.error('加载医院配置失败', e);
  }
};

const guideDoctorName = computed(() => {
  const hit = (props.employees || []).find((e) => String(e.id) === String(dischargeForm.dischargeDoctorId));
  return hit?.empName || '';
});

const goSettle = () => {
  visible.value = false;
  router.push('/inpatient-settlement');
};
const dischargeForm = reactive({
  admissionId: '',
  dischargeTime: '',
  dischargeDoctorId: null,
  dischargeWay: 1,
  deathFlag: 0,
  dischargeDiagnosis: '',
  dischargeDiagnosisCode: '',
  dischargeSummary: '',
  followupDate: '',
  dietGuide: '',
  activityGuide: '',
  medicationGuide: '',
  patientName: '',
  admissionNo: '',
});

watch(visible, (open) => {
  if (!open)
    return;
  const row = props.row || {};
  activeStep.value = 0;
  recordSigned.value = false;
  assessmentSigned.value = false;
  admission.value = {};
  Object.assign(dischargeForm, {
    admissionId: row.admissionId,
    dischargeTime: '',
    dischargeDoctorId: null,
    dischargeWay: 1,
    deathFlag: 0,
    dischargeDiagnosis: row.mainDiagnosisName || row.diagnosis || '',
    dischargeDiagnosisCode: '',
    dischargeSummary: '',
    followupDate: '',
    dietGuide: '',
    activityGuide: '',
    medicationGuide: '',
    patientName: row.patientName || '',
    admissionNo: row.admissionNo,
  });
  loadSettleState(row.admissionId);
  loadNursingCheck(row.admissionId);
  loadAdmission();
  loadHospital();
});

const onRecordSigned = () => {
  recordSigned.value = true;
  loadAdmission();
};

const onAssessmentSigned = () => {
  assessmentSigned.value = true;
};

const nextStep = () => {
  // 出院记录不再阻断：国家口径是出院后 24 小时内完成，默认由质控追补。
  // 真要走「离院前必须签名」的医院，把后端 his.discharge.require-record 置 true。
  if (activeStep.value === 0 && !recordSigned.value) {
    ElMessage.info('出院记录未签名：可先办出院，须在出院后 24 小时内补录');
  }
  activeStep.value += 1;
};

// 死亡标志与离院方式必须一致：这是病案首页的硬约束，后端会拒，前端先联动起来
const onDischargeWayChange = (v) => {
  const nextDeath = v === 5 ? 1 : 0;
  if (nextDeath !== dischargeForm.deathFlag) {
    dischargeForm.deathFlag = nextDeath;
    // 出院记录 / 死亡记录是两份文书，换了类型原签名不作数
    recordSigned.value = false;
  }
};
const onDeathFlagChange = (v) => {
  if (v === 1)
    dischargeForm.dischargeWay = 5;
  else if (dischargeForm.dischargeWay === 5)
    dischargeForm.dischargeWay = 1;
  recordSigned.value = false;
};

const printNoticeDoc = () => {
  if (!accountSummary.value) {
    ElMessage.warning('未取到账务信息，请稍后重试或到住院处查询');
    return;
  }
  printDischargeNotice(accountSummary.value, admission.value, hospitalName.value, dischargeForm.dischargeTime, settlementDetail.value);
};

const printDrugsDoc = () => {
  if (!dischargeDrugs.value.length) {
    ElMessage.warning('本次住院未开出院带药，无需打印带药清单');
    return;
  }
  printDischargeDrugs(dischargeDrugs.value, {...admission.value, dischargeTime: dischargeForm.dischargeTime || admission.value?.dischargeTime}, hospitalName.value, printMeta.value);
};

const printGuideDoc = () => {
  const empty = !dischargeForm.medicationGuide.trim() && !dischargeForm.dietGuide.trim()
      && !dischargeForm.activityGuide.trim() && !dischargeForm.dischargeSummary.trim();
  if (empty) {
    ElMessage.warning('请至少填写用药、饮食、活动或出院小结中的一项，再打印出院指导单');
    return;
  }
  printDischargeGuide(admission.value, {
    dischargeTime: dischargeForm.dischargeTime,
    diagnosisName: dischargeForm.dischargeDiagnosis,
    dischargeCondition: dischargeForm.dischargeSummary,
    medicationGuide: dischargeForm.medicationGuide || dischargeForm.dischargeSummary,
    dietGuide: dischargeForm.dietGuide,
    activityGuide: dischargeForm.activityGuide,
    followupDate: dischargeForm.followupDate,
    doctorName: guideDoctorName.value,
  }, hospitalName.value);
};

const printSettlementDoc = async () => {
  printing.value = true;
  try {
    const detail = settlementDetail.value || (await getSettlementDetail(dischargeForm.admissionId)).data;
    if (!detail) {
      ElMessage.warning('未取到结算单，请先在住院结算完成结算');
      return;
    }
    settlementDetail.value = detail;
    printSettlement(detail, admission.value, hospitalName.value);
  } catch (e) {
    console.error('打印出院结算确认单失败', e);
  } finally {
    printing.value = false;
  }
};

const printInsuranceDoc = async () => {
  printing.value = true;
  try {
    const detail = settlementDetail.value || (await getSettlementDetail(dischargeForm.admissionId)).data;
    if (!detail || detail.settleMode !== 2) {
      ElMessage.warning('该住院不是医保结算，无需打印医保结算单');
      return;
    }
    settlementDetail.value = detail;
    printInsuranceSettlement(detail, admission.value, hospitalName.value);
  } catch (e) {
    console.error('打印医保结算单失败', e);
  } finally {
    printing.value = false;
  }
};

const printDailyBillDoc = async () => {
  printing.value = true;
  try {
    const beginDate = (admission.value.admitTime || '').slice(0, 10);
    const endDate = dischargeForm.dischargeTime?.slice(0, 10)
        || (admission.value.dischargeTime || '').slice(0, 10)
        || new Date().toLocaleDateString('sv-SE');
    const res = await getDailyBill({admissionId: dischargeForm.admissionId, beginDate, endDate});
    if (!res.data) {
      ElMessage.warning('未取到费用明细');
      return;
    }
    printDailyBill(res.data, admission.value, hospitalName.value);
  } catch (e) {
    console.error('打印医疗费用汇总清单失败', e);
  } finally {
    printing.value = false;
  }
};

const submitDischarge = async () => {
  if (!recordSigned.value) {
    try {
      await ElMessageBox.confirm(
          '出院记录尚未签名。按国家病案质控口径可在出院后 24 小时内补录，本次出院会记为待补项。确认继续办理出院？',
          '出院记录待补录',
          {confirmButtonText: '继续出院', cancelButtonText: '回去补写', type: 'warning'},
      );
    } catch (e) {
      // 用户选择回去补写，不是异常
      return;
    }
  }
  dischargeLoading.value = true;
  try {
    await dischargeInpatient({
      ...dischargeForm,
      dischargeTime: dischargeForm.dischargeTime || undefined,
    });
    ElMessage.success('出院办理成功：床位已释放、病案首页已回写住院天数与离院方式');
    visible.value = false;
    emit('saved');
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{

  } finally {
    dischargeLoading.value = false;
  }
};
</script>