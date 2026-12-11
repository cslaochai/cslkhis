<template>
  <div class="space-y-4">
    <!-- 诊断证明 / 出院证 -->
    <section>
      <div class="mb-2 flex items-center justify-between">
        <div class="text-sm font-medium text-slate-700">诊断证明 / 出院证</div>
        <div class="flex items-center gap-3">
          <span v-if="!canIssue" class="text-xs text-amber-600">证明须由医师开具，护士可打印已开证明</span>
          <el-button size="small" type="primary" :disabled="!canIssue" :loading="issuing" @click="issueCert">开具证明</el-button>
        </div>
      </div>
      <div class="grid grid-cols-2 gap-x-4">
        <el-form-item label="证明类型" label-width="80px">
          <el-radio-group v-model="certForm.certType" @change="onCertTypeChange">
            <el-radio :value="1">诊断证明</el-radio>
            <el-radio :value="2">出院证</el-radio>
            <el-radio :value="3">休息证明</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="certForm.certType === 3" label="休息天数" label-width="80px" required>
          <el-input-number v-model="certForm.restDays" :max="90" :min="1" class="!w-full" controls-position="right"/>
        </el-form-item>
        <el-form-item v-else label="用途" label-width="60px">
          <el-select v-model="certForm.purpose" class="!w-full" allow-create filterable placeholder="请假 / 保险 / 报销">
            <el-option label="请假" value="请假"/>
            <el-option label="保险理赔" value="保险理赔"/>
            <el-option label="医保报销" value="医保报销"/>
            <el-option label="单位备案" value="单位备案"/>
          </el-select>
        </el-form-item>
      </div>
      <el-form-item label="诊断" label-width="80px">
        <IcdDiagnosisSelect v-model:model-value="certForm.diagnosisCode" v-model:name="certForm.diagnosisName"
                            placeholder="留空取住院主诊断"/>
      </el-form-item>
      <el-form-item label="证明内容" label-width="80px">
        <el-input v-model="certForm.content" :rows="3" type="textarea"
                  placeholder="留空按诊断与住院区间自动生成"/>
      </el-form-item>

      <el-table :data="certs" border size="small">
        <el-table-column label="类型" prop="certTypeText" width="100"/>
        <el-table-column label="证明编号" prop="certNo" min-width="150"/>
        <el-table-column label="开证时间" width="140">
          <template #default="{row}">{{ (row.issueTime || '').slice(0, 16) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="80">
          <template #default="{row}">
            <el-tag :type="row.certStatus === 1 ? 'success' : 'info'" effect="plain" size="small">
              {{ row.certStatusText }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="已打印" width="72" align="center">
          <template #default="{row}">{{ row.printCount || 0 }} 次</template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{row}">
            <el-button v-if="row.certStatus === 1" link size="small" type="primary" @click="printCert(row)">
              打印
            </el-button>
            <el-button v-if="row.certStatus === 1" link size="small" type="danger" @click="voidCert(row)">
              作废
            </el-button>
            <span v-else class="text-xs text-slate-400">{{ row.voidReason || '已作废' }}</span>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <!-- 出院交接 -->
    <section>
      <div class="mb-2 flex items-center justify-between">
        <div class="text-sm font-medium text-slate-700">出院交接单（护士站）</div>
        <div class="flex gap-2">
          <el-button v-if="handover.id" size="small" :icon="Printer" @click="printHandoverDoc">打印交接单</el-button>
          <el-button size="small" type="primary" :loading="savingHandover" @click="saveHandover">保存交接单</el-button>
        </div>
      </div>
      <div class="grid grid-cols-2 gap-x-4">
        <el-form-item label="离院类型" label-width="90px" required>
          <el-select v-model="handover.handoverType" class="!w-full" @change="onHandoverTypeChange">
            <el-option label="普通离院" :value="1"/>
            <el-option label="转院" :value="2"/>
            <el-option label="转社区" :value="3"/>
            <el-option label="死亡" :value="4"/>
          </el-select>
        </el-form-item>
        <el-form-item label="交接状态" label-width="90px">
          <el-radio-group v-model="handover.handoverStatus">
            <el-radio :value="1">待交接</el-radio>
            <el-radio :value="2">已完成</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="handover.handoverType === 2 || handover.handoverType === 3" label="去向" label-width="90px" required>
          <el-input v-model="handover.destination" placeholder="接收医院 / 社区机构"/>
        </el-form-item>
        <el-form-item label="床位终末处理" label-width="90px">
          <el-select v-model="handover.bedCleanStatus" class="!w-full">
            <el-option label="未处理" :value="0"/>
            <el-option label="已通知保洁" :value="1"/>
            <el-option label="已终末消毒" :value="2"/>
          </el-select>
        </el-form-item>
        <el-form-item label="陪送人" label-width="90px">
          <el-input v-model="handover.accompanyName" placeholder="姓名"/>
        </el-form-item>
        <el-form-item label="关系 / 电话" label-width="90px">
          <div class="flex w-full gap-2">
            <el-input v-model="handover.accompanyRelation" placeholder="关系"/>
            <el-input v-model="handover.accompanyPhone" placeholder="电话"/>
          </div>
        </el-form-item>
        <el-form-item label="患者/家属签字" label-width="90px">
          <el-input v-model="handover.patientSign" placeholder="签字人姓名"/>
        </el-form-item>
        <el-form-item label="物品已清点" label-width="90px">
          <el-switch v-model="handover.belongingsConfirmed" :active-value="1" :inactive-value="0"/>
        </el-form-item>
      </div>
      <el-form-item label="随身物品" label-width="90px">
        <el-input v-model="handover.belongings" placeholder="如：行李2件、手机1部、轮椅（借）1台"/>
      </el-form-item>
      <el-form-item label="备注" label-width="90px">
        <el-input v-model="handover.remark" :rows="2" type="textarea"/>
      </el-form-item>
      <div class="rounded-lg bg-slate-50 p-2 text-xs text-slate-500">
        置「已完成」要求物品已清点且患者/家属已签字；转院、转社区必须填写去向。这些是后端硬校验。
      </div>
    </section>
  </div>
</template>

<script setup>
import {reactive, ref, watch} from 'vue'
import {ElMessage, ElMessageBox} from 'element-plus'
import {Printer} from '@element-plus/icons-vue'
import {
  getDischargeHandover,
  issueDischargeCertificate,
  listDischargeCertificates,
  printDischargeCertificate,
  saveDischargeHandover,
  voidDischargeCertificate,
} from '@/api/dischargeDocument'
import {printCertificate, printHandover} from '@/lib/dischargePrint'
import IcdDiagnosisSelect from '@/components/his/IcdDiagnosisSelect.vue'

/** 医师岗位：医生/急诊医生/科主任，与后端 DoctorRoleConst.SIGN_ROLES 保持一致 */
const canIssue = ['10013', '10019', '10037'].includes(localStorage.getItem('currentRole') || '')

const props = defineProps({
  admissionId: {type: [String, Number], default: null},
  admission: {type: Object, default: () => ({})},
  /** 本次拟出院时间：证明/交接单在出院办理过程中打印时，出院时间不能空白 */
  dischargeTime: {type: String, default: ''},
  dischargeWay: {type: Number, default: 1},
  deathFlag: {type: Number, default: 0},
  hospitalName: {type: String, default: ''},
  // 出院打印附加数据：主管医生签名笔迹 + 本次住院已发布检查/检验报告
  printMeta: {type: Object, default: () => ({})},
})
const emit = defineEmits(['changed'])

const certs = ref([])
const issuing = ref(false)
const savingHandover = ref(false)

const certForm = reactive({
  certType: 1,
  diagnosisCode: '',
  diagnosisName: '',
  purpose: '',
  content: '',
  restDays: 7,
})

const handover = reactive({
  id: '',
  handoverType: 1,
  destination: '',
  accompanyName: '',
  accompanyRelation: '',
  accompanyPhone: '',
  belongings: '',
  belongingsConfirmed: 0,
  patientSign: '',
  bedCleanStatus: 0,
  handoverStatus: 1,
  remark: '',
})

const genderText = (g) => (g === 1 ? '男' : g === 2 ? '女' : '')

/** 出院办理中打印：优先用表单里的拟出院时间，其次入院记录的出院时间，最后取本机当前时间 */
const printAdmission = () => {
  const d = new Date()
  const p = (n) => String(n).padStart(2, '0')
  const now = `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
  return {...props.admission, dischargeTime: props.dischargeTime || props.admission?.dischargeTime || now}
}

const fillCertTemplate = () => {
  if (certForm.content.trim())
    return
  const a = printAdmission()
  const diagnosis = certForm.diagnosisName || a.mainDiagnosisName || a.diagnosis || '（诊断待补）'
  const begin = (a.admitTime || '').slice(0, 10)
  const end = (a.dischargeTime || '').slice(0, 10) || '出院当日'
  if (certForm.certType === 3) {
    certForm.content = `患者${a.patientName || ''}，${genderText(a.gender)}，${a.age ?? ''}岁，因「${diagnosis}」于${begin}至${end}在我院${a.deptName || ''}住院治疗，于${end}出院。建议出院后休息${certForm.restDays || 7}天，避免重体力劳动及熬夜，按时服药、复诊；如有不适及时就诊。`
  } else if (certForm.certType === 2) {
    certForm.content = `患者${a.patientName || ''}，${genderText(a.gender)}，${a.age ?? ''}岁，因「${diagnosis}」于${begin}至${end}在我院${a.deptName || ''}住院治疗。经治疗后病情稳定，准予出院。出院后请遵医嘱服药、按时复诊。`
  } else {
    certForm.content = `兹证明患者${a.patientName || ''}，${genderText(a.gender)}，${a.age ?? ''}岁，因「${diagnosis}」于${begin}至${end}在我院${a.deptName || ''}住院治疗。特此证明。`
  }
}

const onCertTypeChange = () => {
  certForm.content = ''
  fillCertTemplate()
}

const loadCerts = async () => {
  certs.value = []
  if (!props.admissionId)
    return
  try {
    const res = await listDischargeCertificates(props.admissionId)
    certs.value = res.data || []
  } catch (e) {
    console.error('加载出院证明失败', e)
  }
}

const loadHandover = async () => {
  Object.assign(handover, {
    id: '', handoverType: props.deathFlag === 1 ? 4 : 1, destination: '', accompanyName: '',
    accompanyRelation: '', accompanyPhone: '', belongings: '', belongingsConfirmed: 0,
    patientSign: '', bedCleanStatus: 0, handoverStatus: 1, remark: '',
  })
  if (!props.admissionId)
    return
  try {
    const res = await getDischargeHandover(props.admissionId)
    if (res.data)
      Object.assign(handover, res.data)
  } catch (e) {
    console.error('加载出院交接单失败', e)
  }
}

const load = () => {
  certForm.diagnosisCode = ''
  certForm.diagnosisName = ''
  certForm.content = ''
  certForm.purpose = ''
  certForm.restDays = 7
  loadCerts()
  loadHandover()
}
watch(() => props.admissionId, load, {immediate: true})

const issueCert = async () => {
  if (!props.admissionId)
    return
  if (certForm.certType === 3 && !certForm.restDays) {
    ElMessage.warning('休息证明必须填写建议休息天数')
    return
  }
  // 内容留空时按诊断与住院区间生成正式措辞，避免开出一张空白证明
  if (!certForm.content.trim())
    fillCertTemplate()
  issuing.value = true
  try {
    const res = await issueDischargeCertificate({
      admissionId: props.admissionId,
      certType: certForm.certType,
      diagnosisCode: certForm.diagnosisCode || undefined,
      diagnosisName: certForm.diagnosisName || undefined,
      purpose: certForm.purpose || undefined,
      content: certForm.content.trim() || undefined,
      restDays: certForm.certType === 3 ? certForm.restDays : undefined,
    })
    const typeText = {1: '诊断证明', 2: '出院证', 3: '休息证明'}[certForm.certType]
    ElMessage.success(`已开具${typeText} ${res.data?.certNo || ''}`)
    certForm.content = ''
    await loadCerts()
    emit('changed')
  } catch (e) {
    console.error('开具出院证明失败', e)
  } finally {
    issuing.value = false
  }
}

const printCert = async (row) => {
  let printReason = null
  if ((row.printCount || 0) > 0) {
    try {
      const {value} = await ElMessageBox.prompt(`该证明已打印 ${row.printCount} 次，补打原因必填：`, '补打证明', {
        inputPlaceholder: '如：患者遗失，申请补打',
        confirmButtonText: '补打',
        cancelButtonText: '取消',
      })
      printReason = value
    } catch (e) {
      return
    }
  }
  try {
    // 先落台账再出纸：台账记的是「这一次真的打了」
    const res = await printDischargeCertificate({id: row.id, printReason: printReason || undefined})
    printCertificate(res.data || row, printAdmission(), props.hospitalName, props.printMeta)
    await loadCerts()
  } catch (e) {
    console.error('打印出院证明失败', e)
  }
}

const voidCert = async (row) => {
  try {
    const {value} = await ElMessageBox.prompt(`作废 ${row.certNo}（${row.certTypeText}）。作废原因必填：`, '作废证明', {
      inputPlaceholder: '如：诊断填写错误，重新开具',
      confirmButtonText: '确认作废',
      cancelButtonText: '取消',
    })
    if (!value?.trim()) {
      ElMessage.warning('作废原因必填')
      return
    }
    await voidDischargeCertificate({id: row.id, reason: value.trim()})
    ElMessage.success('证明已作废')
    await loadCerts()
    emit('changed')
  } catch (e) {
    if (e === 'cancel' || e === 'close')
      return
    console.error('作废出院证明失败', e)
  }
}

const onHandoverTypeChange = (v) => {
  if (v === 4)
    handover.handoverStatus = 2
}

const saveHandover = async () => {
  if (!props.admissionId)
    return
  if ((handover.handoverType === 2 || handover.handoverType === 3) && !handover.destination?.trim()) {
    ElMessage.warning('转院 / 转社区必须填写去向')
    return
  }
  savingHandover.value = true
  try {
    const res = await saveDischargeHandover({
      admissionId: props.admissionId,
      handoverType: handover.handoverType,
      destination: handover.destination?.trim() || undefined,
      accompanyName: handover.accompanyName || undefined,
      accompanyRelation: handover.accompanyRelation || undefined,
      accompanyPhone: handover.accompanyPhone?.trim() || undefined,
      belongings: handover.belongings || undefined,
      belongingsConfirmed: handover.belongingsConfirmed,
      patientSign: handover.patientSign || undefined,
      bedCleanStatus: handover.bedCleanStatus,
      handoverStatus: handover.handoverStatus,
      remark: handover.remark || undefined,
    })
    Object.assign(handover, res.data || {})
    ElMessage.success('出院交接单已保存')
    emit('changed')
  } catch (e) {
    console.error('保存出院交接单失败', e)
  } finally {
    savingHandover.value = false
  }
}

const printHandoverDoc = () => {
  printHandover(handover, printAdmission(), props.hospitalName)
}
</script>