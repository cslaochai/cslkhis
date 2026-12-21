<template>
  <div class="p-6">
    <el-card v-loading="loading" shadow="never">
      <!-- 变更原因：参数是全院判定口径，保存时必须能回答"谁为什么改"（写日志审计→字段变更）。
           放页头而不是每个页签各一份：5 套参数是同一次运维工作的不同面，一次填写对应一次保存 -->
      <div class="mb-3 flex items-center gap-2">
        <span class="shrink-0 text-sm text-[#606266]">本次变更原因</span>
        <el-input
            v-model="changeReason"
            clearable
            data-testid="config-change-reason"
            maxlength="200"
            placeholder="如：2026 年医保政策调整，按医务处通知修改留观上限"
            style="width: 460px"
        />
        <span class="text-xs text-[#909399]">保存时必填，登记到「日志审计 → 字段变更」</span>
      </div>
      <el-tabs v-model="activeTab">
        <!-- ==================== 医院基础信息 ==================== -->
        <el-tab-pane label="医院基础信息" name="hospital">
          <el-form ref="hospitalFormRef" :model="hospitalConfig" :rules="hospitalRules" class="max-w-xl"
                   label-width="120px">
            <el-form-item label="医院名称" prop="hospitalName">
              <el-input v-model="hospitalConfig.hospitalName"/>
            </el-form-item>
            <el-form-item label="医院地址" prop="hospitalAddress">
              <el-input v-model="hospitalConfig.hospitalAddress"/>
            </el-form-item>
            <el-form-item label="联系电话" prop="hospitalPhone">
              <el-input v-model="hospitalConfig.hospitalPhone"/>
            </el-form-item>
            <el-form-item label="邮箱" prop="hospitalEmail">
              <el-input v-model="hospitalConfig.hospitalEmail"/>
            </el-form-item>
            <el-form-item label="印章">
              <div class="flex flex-wrap gap-6">
                <div v-for="s in sealList" :key="s.name" class="flex flex-col items-center gap-1">
                  <img :src="s.img" :alt="s.name"
                       class="h-20 w-20 rounded-full border border-slate-200 object-contain"/>
                  <div class="text-xs font-medium text-slate-600">{{ s.name }}</div>
                  <div class="max-w-[120px] text-center text-[11px] leading-relaxed text-slate-400">{{ s.use }}</div>
                </div>
              </div>
            </el-form-item>
            <el-form-item>
              <el-button v-perm="'system:config:add'" :icon="Check" :loading="saving" type="primary"
                         @click="handleSaveHospital">保存配置
              </el-button>
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <!-- ==================== 急诊 ==================== -->
        <el-tab-pane label="急诊" name="emergency">
          <el-form ref="emergencyFormRef" :model="emergencyConfig" :rules="emergencyRules" class="max-w-xl"
                   label-width="160px">
            <el-form-item label="Ⅰ级濒危候诊时限（分钟）" prop="waitDeadlineLevel1">
              <el-input-number v-model="emergencyConfig.waitDeadlineLevel1" :min="0" :max="10000" controls-position="right"/>
            </el-form-item>
            <el-form-item label="Ⅱ级危重候诊时限（分钟）" prop="waitDeadlineLevel2">
              <el-input-number v-model="emergencyConfig.waitDeadlineLevel2" :min="0" :max="10000" controls-position="right"/>
            </el-form-item>
            <el-form-item label="Ⅲ级急症候诊时限（分钟）" prop="waitDeadlineLevel3">
              <el-input-number v-model="emergencyConfig.waitDeadlineLevel3" :min="0" :max="10000" controls-position="right"/>
            </el-form-item>
            <el-form-item label="Ⅳ级非急症候诊时限（分钟）" prop="waitDeadlineLevel4">
              <el-input-number v-model="emergencyConfig.waitDeadlineLevel4" :min="0" :max="10000" controls-position="right"/>
            </el-form-item>
            <el-form-item label="候诊催办兜底接收人" prop="waitFallbackReceiver">
              <el-input v-model="emergencyConfig.waitFallbackReceiver"
                        placeholder="用户名或员工ID，催办无人接收时兜底"/>
            </el-form-item>
            <el-form-item label="留观预警时长（小时）" prop="observationWarnHours">
              <el-input-number v-model="emergencyConfig.observationWarnHours" :min="0" :max="10000" controls-position="right"/>
            </el-form-item>
            <el-form-item label="留观最大时长（小时）" prop="observationMaxHours">
              <el-input-number v-model="emergencyConfig.observationMaxHours" :min="0" :max="10000" controls-position="right"/>
            </el-form-item>
            <el-form-item>
              <el-button v-perm="'system:config:add'" :icon="Check" :loading="saving" type="primary"
                         @click="handleSaveEmergency">保存配置
              </el-button>
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <!-- ==================== 检验危急值 ==================== -->
        <el-tab-pane label="检验危急值" name="lab">
          <el-form ref="labFormRef" :model="labConfig" :rules="labRules" class="max-w-xl" label-width="160px">
            <el-form-item label="危急值处理时限（分钟）" prop="criticalValueDeadlineMinutes">
              <el-input-number v-model="labConfig.criticalValueDeadlineMinutes" :min="0" :max="10000"
                               controls-position="right"/>
            </el-form-item>
            <el-form-item label="危急值兜底接收人" prop="criticalValueFallbackReceiver">
              <el-input v-model="labConfig.criticalValueFallbackReceiver"
                        placeholder="用户名或员工ID，无人接收时兜底"/>
            </el-form-item>
            <el-form-item>
              <el-button v-perm="'system:config:add'" :icon="Check" :loading="saving" type="primary"
                         @click="handleSaveLab">保存配置
              </el-button>
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <!-- ==================== 住院 / 床位 ==================== -->
        <el-tab-pane label="住院 / 床位" name="inpatient">
          <el-form ref="inpatientFormRef" :model="inpatientConfig" :rules="inpatientRules" class="max-w-xl"
                   label-width="160px">
            <el-form-item label="住院请假时长上限（小时）" prop="leaveMaxHours">
              <el-input-number v-model="inpatientConfig.leaveMaxHours" :min="1" :max="100000" controls-position="right"/>
            </el-form-item>
            <el-form-item label="待床等待预警时长（小时）" prop="bedWaitHours">
              <el-input-number v-model="inpatientConfig.bedWaitHours" :min="0" :max="100000" controls-position="right"/>
            </el-form-item>
            <el-form-item label="转诊待处理预警时长（小时）" prop="referralPendingHours">
              <el-input-number v-model="inpatientConfig.referralPendingHours" :min="0" :max="100000"
                               controls-position="right"/>
            </el-form-item>
            <el-form-item label="床位最长可等待（天）" prop="bedWaitMaxDays">
              <el-input-number v-model="inpatientConfig.bedWaitMaxDays" :min="1" :max="10000" controls-position="right"/>
            </el-form-item>
            <el-form-item label="住院证有效期（天）" prop="admissionOrderValidDays">
              <el-input-number v-model="inpatientConfig.admissionOrderValidDays" :min="1" :max="10000"
                               controls-position="right"/>
            </el-form-item>
            <el-form-item>
              <el-button v-perm="'system:config:add'" :icon="Check" :loading="saving" type="primary"
                         @click="handleSaveInpatient">保存配置
              </el-button>
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <!-- ==================== 电子签名 ==================== -->
        <el-tab-pane label="电子签名" name="sign">
          <el-form ref="signFormRef" :model="signConfig" :rules="signRules" class="max-w-xl" label-width="160px">
            <el-form-item label="签名时间来源" prop="timeSource">
              <el-select v-model="signConfig.timeSource" style="width: 260px">
                <el-option label="本机时钟" :value="1"/>
                <el-option label="院内授时" :value="2"/>
              </el-select>
            </el-form-item>
            <el-form-item label="证书有效期（天）" prop="certValidDays">
              <el-input-number v-model="signConfig.certValidDays" :min="1" :max="100000" controls-position="right"/>
            </el-form-item>
            <el-form-item label="缺证书自动签发" prop="certAutoIssue">
              <el-switch v-model="signConfig.certAutoIssue" :active-value="1" :inactive-value="0"/>
            </el-form-item>
            <el-form-item label="签名PIN免输入（分钟）" prop="pinTtlMinutes">
              <el-input-number v-model="signConfig.pinTtlMinutes" :min="0" :max="1440" controls-position="right"/>
              <div class="ml-3 text-xs text-slate-400 leading-relaxed">
                一次输入通过后，这段时间内继续签名不再要 PIN，每次签名自动续期；<br/>
                填 0 表示每次签名都必须重新输入 PIN。
              </div>
            </el-form-item>
            <el-form-item>
              <el-button v-perm="'system:config:add'" :icon="Check" :loading="saving" type="primary"
                         @click="handleSaveSign">保存配置
              </el-button>
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <!-- ==================== 收费 / 欠费（住院欠费提醒与停费闸门共用同一组阈值） ==================== -->
        <el-tab-pane label="收费 / 欠费" name="arrears">
          <el-form ref="arrearsFormRef" :model="arrearsConfig" :rules="arrearsRules" class="max-w-xl"
                   label-width="160px">
            <el-form-item label="欠费预警线（元）" prop="warnLine">
              <el-input-number v-model="arrearsConfig.warnLine" :min="0" :precision="2" :step="100"
                               controls-position="right"/>
              <div class="form-tip">欠费达到该值才发欠费提醒（站内信 + 告警）；未达线只在账务概览提示，不催缴</div>
            </el-form-item>
            <el-form-item label="欠费停费线（元）" prop="stopLine">
              <el-input-number v-model="arrearsConfig.stopLine" :min="0" :precision="2" :step="100"
                               controls-position="right"/>
              <div class="form-tip">欠费达到该值且开启停费管控时，拦截检查 / 检验 / 治疗类新开医嘱</div>
            </el-form-item>
            <el-form-item label="停费管控">
              <el-switch v-model="arrearsConfig.stopEnabled" :active-value="1" :inactive-value="0"/>
              <div class="form-tip">关闭时欠费只提示不拦截；药品 / 手术 / 输血任何时候都不拦</div>
            </el-form-item>
            <el-form-item label="绿色通道免停费">
              <el-switch v-model="arrearsConfig.greenChannelExempt" :active-value="1" :inactive-value="0"/>
              <div class="form-tip">开启时，急诊胸痛 / 卒中 / 创伤中心转入的患者住院期间达线也不停费、不催缴（出院结算一并结清）</div>
            </el-form-item>
            <el-form-item>
              <el-button v-perm="'system:config:add'" :icon="Check" :loading="saving" type="primary"
                         @click="handleSaveArrears">保存配置
              </el-button>
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <!-- ==================== 医保付费（先选付费方式，再选对应版本） ==================== -->
        <el-tab-pane label="医保付费" name="medpay">
          <el-form ref="medpayFormRef" :model="medpayConfig" :rules="medpayRules" class="max-w-xl" label-width="180px">
            <el-form-item label="住院结算主付费方式" prop="mode">
              <el-select v-model="medpayConfig.mode" style="width: 260px">
                <el-option label="DRG（按病组付费）" value="DRG"/>
                <el-option label="DIP（按病种分值付费）" value="DIP"/>
              </el-select>
            </el-form-item>
            <el-form-item v-if="medpayConfig.mode === 'DRG'" label="DRG 分组方案版本" prop="drgVersion">
              <el-select v-model="medpayConfig.drgVersion" style="width: 260px">
                <el-option label="chs-drg-2.0" value="chs-drg-2.0"/>
                <el-option label="3.0" value="3.0"/>
              </el-select>
              <div class="form-tip">DRG 模拟与结算均按该版本入组</div>
            </el-form-item>
            <el-form-item v-if="medpayConfig.mode === 'DIP'" label="DIP 病种库默认版本" prop="dipVersion">
              <el-select v-model="medpayConfig.dipVersion" style="width: 260px">
                <el-option label="2.0" value="2.0"/>
                <el-option label="3.0" value="3.0"/>
              </el-select>
              <div class="form-tip">DIP 模拟与结算均按该病种库版本入组</div>
            </el-form-item>
            <el-form-item v-if="medpayConfig.mode === 'DIP'" label="DIP 点值（元/分值）" prop="pointValue">
              <el-input v-model="medpayConfig.pointValue" placeholder="不填表示未配置，结算金额不计算" style="width: 260px"/>
            </el-form-item>
            <el-form-item>
              <el-button v-perm="'system:config:add'" :icon="Check" :loading="saving" type="primary"
                         @click="handleSaveMedpay">保存配置
              </el-button>
            </el-form-item>
          </el-form>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script lang="js" setup>
import {computed, onMounted, reactive, ref} from 'vue'
import {ElMessage} from 'element-plus'
import {Check} from '@element-plus/icons-vue'
import {
  getArrearsConfig,
  getDrgDefaultVersion,
  getEmergencyConfig,
  getHospitalConfig,
  getInpatientConfig,
  getLabCriticalConfig,
  getSignConfig,
  saveArrearsConfig,
  saveDrgDefaultVersion,
  saveEmergencyConfig,
  saveHospitalConfig,
  saveInpatientConfig,
  saveLabCriticalConfig,
  saveSignConfig,
} from '../../../api/system'
import {dipMedpayConfig, saveDipMedpayConfig} from '../../../api/dip'

const loading = ref(false)
const saving = ref(false)
const activeTab = ref('hospital')

/**
 * 本次变更原因：随每次保存一起提交，后端写进 sys_field_change_log.remark。
 * 页面必填、后端不挂 @NotBlank —— 脚本/内部调用改参数没有原因不该直接 400。
 */
const changeReason = ref('')

const requireReason = () => {
  if (!changeReason.value.trim()) {
    ElMessage.warning('请先填写本次变更原因（审计登记必填）')
    return false
  }
  return true
}

const withReason = (payload) => ({...payload, reason: changeReason.value.trim()})

// ---------------- 医院基础信息 ----------------
const hospitalFormRef = ref()
const hospitalConfig = ref({hospitalName: '', hospitalAddress: '', hospitalPhone: '', hospitalEmail: ''})
const sealList = [
  {img: '/seal/labexam_seal.png', name: '检查检验专用', use: '检查 / 检验报告'},
  {img: '/seal/finance_seal.png', name: '收费专用', use: '收费收据、结算凭证'},
  {img: '/seal/outpatient_seal.png', name: '门诊专用', use: '处方笺、就诊引导单'},
  {img: '/seal/settle_seal.png', name: '结算专用', use: '住院结算单、医保单据'},
  {img: '/seal/checkup_seal.png', name: '体检中心专用', use: '健康体检报告'}
]
const hospitalRules = {
  hospitalName: [{required: true, message: '请输入医院名称', trigger: 'blur'}],
  hospitalAddress: [{required: true, message: '请输入医院地址', trigger: 'blur'}],
  hospitalPhone: [{required: true, message: '请输入联系电话', trigger: 'blur'}],
}
const handleSaveHospital = async () => {
  if (!requireReason()) return
  await hospitalFormRef.value.validate()
  saving.value = true
  try {
    const res = await saveHospitalConfig(withReason(hospitalConfig.value))
    if (res.code === 200) {
      ElMessage.success('医院基础信息保存成功')
      changeReason.value = ''
    }
  } finally {
    saving.value = false
  }
}

// ---------------- 急诊 ----------------
const emergencyFormRef = ref()
const emergencyConfig = ref({
  waitDeadlineLevel1: undefined,
  waitDeadlineLevel2: undefined,
  waitDeadlineLevel3: undefined,
  waitDeadlineLevel4: undefined,
  waitFallbackReceiver: '',
  observationWarnHours: undefined,
  observationMaxHours: undefined,
})
const emergencyRules = {
  waitDeadlineLevel1: [{required: true, message: '请输入Ⅰ级濒危候诊时限', trigger: 'blur'}],
  waitDeadlineLevel2: [{required: true, message: '请输入Ⅱ级危重候诊时限', trigger: 'blur'}],
  waitDeadlineLevel3: [{required: true, message: '请输入Ⅲ级急症候诊时限', trigger: 'blur'}],
  waitDeadlineLevel4: [{required: true, message: '请输入Ⅳ级非急症候诊时限', trigger: 'blur'}],
  observationWarnHours: [{required: true, message: '请输入留观预警时长', trigger: 'blur'}],
  observationMaxHours: [{required: true, message: '请输入留观最大时长', trigger: 'blur'}],
}
const handleSaveEmergency = async () => {
  if (!requireReason()) return
  await emergencyFormRef.value.validate()
  saving.value = true
  try {
    const res = await saveEmergencyConfig(withReason(emergencyConfig.value))
    if (res.code === 200) {
      ElMessage.success('急诊参数保存成功')
      changeReason.value = ''
    }
  } finally {
    saving.value = false
  }
}

// ---------------- 检验危急值 ----------------
const labFormRef = ref()
const labConfig = ref({criticalValueDeadlineMinutes: undefined, criticalValueFallbackReceiver: ''})
const labRules = {
  criticalValueDeadlineMinutes: [{required: true, message: '请输入危急值处理时限', trigger: 'blur'}],
}
const handleSaveLab = async () => {
  if (!requireReason()) return
  await labFormRef.value.validate()
  saving.value = true
  try {
    const res = await saveLabCriticalConfig(withReason(labConfig.value))
    if (res.code === 200) {
      ElMessage.success('检验危急值参数保存成功')
      changeReason.value = ''
    }
  } finally {
    saving.value = false
  }
}

// ---------------- 住院 / 床位 ----------------
const inpatientFormRef = ref()
const inpatientConfig = ref({
  leaveMaxHours: undefined,
  bedWaitHours: undefined,
  referralPendingHours: undefined,
  bedWaitMaxDays: undefined,
  admissionOrderValidDays: undefined,
})
const inpatientRules = {
  leaveMaxHours: [{required: true, message: '请输入住院请假时长上限', trigger: 'blur'}],
  bedWaitHours: [{required: true, message: '请输入待床等待预警时长', trigger: 'blur'}],
  referralPendingHours: [{required: true, message: '请输入转诊待处理预警时长', trigger: 'blur'}],
  bedWaitMaxDays: [{required: true, message: '请输入床位最长可等待天数', trigger: 'blur'}],
  admissionOrderValidDays: [{required: true, message: '请输入住院证有效期', trigger: 'blur'}],
}
const handleSaveInpatient = async () => {
  if (!requireReason()) return
  await inpatientFormRef.value.validate()
  saving.value = true
  try {
    const res = await saveInpatientConfig(withReason(inpatientConfig.value))
    if (res.code === 200) {
      ElMessage.success('住院 / 床位参数保存成功')
      changeReason.value = ''
    }
  } finally {
    saving.value = false
  }
}

// ---------------- 电子签名 ----------------
const signFormRef = ref()
const signConfig = ref({timeSource: 1, certValidDays: undefined, certAutoIssue: 1, pinTtlMinutes: 30})
const signRules = {
  timeSource: [{required: true, message: '请选择签名时间来源', trigger: 'change'}],
  certValidDays: [{required: true, message: '请输入证书有效期', trigger: 'blur'}],
  pinTtlMinutes: [{required: true, message: '请输入签名PIN免输入时长', trigger: 'blur'}],
}
const handleSaveSign = async () => {
  if (!requireReason()) return
  await signFormRef.value.validate()
  saving.value = true
  try {
    const res = await saveSignConfig(withReason(signConfig.value))
    if (res.code === 200) {
      ElMessage.success('电子签名参数保存成功')
      changeReason.value = ''
    }
  } finally {
    saving.value = false
  }
}

// ---------------- 收费 / 欠费（charge.arrears.* 键：提醒与停费闸门共用的判定口径） ----------------
const arrearsFormRef = ref()
const arrearsConfig = ref({warnLine: undefined, stopLine: undefined, stopEnabled: 0, greenChannelExempt: 1})
const arrearsRules = {
  warnLine: [{required: true, message: '请输入欠费预警线', trigger: 'blur'}],
  stopLine: [{required: true, message: '请输入欠费停费线', trigger: 'blur'}],
}
const handleSaveArrears = async () => {
  if (!requireReason()) return
  await arrearsFormRef.value.validate()
  if (Number(arrearsConfig.value.warnLine) > Number(arrearsConfig.value.stopLine)) {
    ElMessage.warning('欠费预警线不能高于停费线（预警先于停费）')
    return
  }
  saving.value = true
  try {
    const res = await saveArrearsConfig(withReason(arrearsConfig.value))
    if (res.code === 200) {
      ElMessage.success('欠费管控参数保存成功')
      changeReason.value = ''
    }
  } finally {
    saving.value = false
  }
}

// ---------------- 医保付费（付费方式 + 对应版本 / 点值） ----------------
const medpayFormRef = ref()
const medpayConfig = ref({mode: 'DRG', drgVersion: '', dipVersion: '2.0', pointValue: ''})
const medpayRules = computed(() => ({
  mode: [{required: true, message: '请选择住院结算主付费方式', trigger: 'change'}],
  drgVersion: medpayConfig.value.mode === 'DRG'
    ? [{required: true, message: '请选择 DRG 分组方案版本', trigger: 'change'}] : [],
  dipVersion: medpayConfig.value.mode === 'DIP'
    ? [{required: true, message: '请选择 DIP 病种库默认版本', trigger: 'change'}] : [],
}))
const handleSaveMedpay = async () => {
  await medpayFormRef.value.validate()
  saving.value = true
  try {
    // 主方式 + DIP 参数（mode 切到 DRG 时 DIP 参数仍保留，便于后续切换）
    const res = await saveDipMedpayConfig({
      mode: medpayConfig.value.mode,
      dipVersion: medpayConfig.value.dipVersion || '2.0',
      pointValue: medpayConfig.value.pointValue || '',
    })
    if (res.code === 200) {
      if (medpayConfig.value.drgVersion) {
        await saveDrgDefaultVersion(medpayConfig.value.drgVersion)
      }
      ElMessage.success('医保付费参数保存成功')
      await loadMedpayConfig()
    }
  } finally {
    saving.value = false
  }
}

// ---------------- 加载 ----------------
const loadMedpayConfig = async () => {
  // 两个回显接口互不拖累：任一失败只跳过自身回显，不中断另一个
  const [medpay, drg] = await Promise.allSettled([dipMedpayConfig(), getDrgDefaultVersion()])
  if (medpay.status === 'fulfilled' && medpay.value.code === 200 && medpay.value.data) {
    medpayConfig.value = {...medpayConfig.value, ...medpay.value.data}
  }
  if (drg.status === 'fulfilled' && drg.value.code === 200 && drg.value.data) {
    // 未配置时留空，不在前端兜底成某个版本
    medpayConfig.value.drgVersion = drg.value.data.dbVersion ?? ''
  }
}

const loadConfig = async () => {
  loading.value = true
  try {
    const [hospital, emergency, lab, inpatient, sign, arrears] = await Promise.all([
      getHospitalConfig(), getEmergencyConfig(), getLabCriticalConfig(), getInpatientConfig(), getSignConfig(),
      getArrearsConfig(),
    ])
    if (hospital.code === 200 && hospital.data) {
      hospitalConfig.value = {...hospitalConfig.value, ...hospital.data}
    }
    if (emergency.code === 200 && emergency.data) {
      emergencyConfig.value = {...emergencyConfig.value, ...emergency.data}
    }
    if (lab.code === 200 && lab.data) {
      labConfig.value = {...labConfig.value, ...lab.data}
    }
    if (inpatient.code === 200 && inpatient.data) {
      inpatientConfig.value = {...inpatientConfig.value, ...inpatient.data}
    }
    if (sign.code === 200 && sign.data) {
      signConfig.value = {...signConfig.value, ...sign.data}
    }
    if (arrears.code === 200 && arrears.data) {
      arrearsConfig.value = {...arrearsConfig.value, ...arrears.data}
      // 开关只认 1/0：参数被清空时回落到关闭，别让 el-switch 停在 null
      arrearsConfig.value.stopEnabled = arrearsConfig.value.stopEnabled === 1 ? 1 : 0
      // 绿色通道缺省开启：参数行缺失时按 1 回显，与后端 DEFAULT_GREEN_CHANNEL_EXEMPT 一致
      arrearsConfig.value.greenChannelExempt = arrearsConfig.value.greenChannelExempt === 0 ? 0 : 1
    }
    await loadMedpayConfig()
  } catch (e) {
    console.error('加载参数配置失败', e)
  } finally {
    loading.value = false
  }
}

onMounted(loadConfig)
</script>
