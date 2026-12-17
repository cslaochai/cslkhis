<template>
  <div>
    <div class="mb-3 flex items-center gap-2 rounded-lg bg-slate-50 px-3 py-2 text-xs text-slate-600">
      <el-tag :type="signed ? 'success' : recordId ? 'warning' : 'info'" effect="plain" size="small">
        {{ signed ? '已签名' : recordId ? '草稿未签名' : '尚未书写' }}
      </el-tag>
      <span class="flex-1"></span>
      <span v-if="recordNo" class="text-slate-400">{{ recordNo }}</span>
    </div>

    <el-form :disabled="signed" label-width="96px">
      <div class="grid grid-cols-2 gap-x-4">
        <el-form-item label="记录时间">
          <el-date-picker v-model="form.recordTime" class="!w-full" placeholder="留空取当前时间"
                          type="datetime" value-format="YYYY-MM-DDTHH:mm:ss"/>
        </el-form-item>
        <el-form-item label="出院诊断" required>
          <IcdDiagnosisSelect v-model:model-value="form.diagnosisCode" v-model:name="form.diagnosisName"
                              placeholder="输入诊断名称 / ICD 编码搜索"/>
        </el-form-item>
      </div>
      <el-form-item label="入院情况">
        <el-input v-model="form.presentIllness" :rows="3" placeholder="入院时主诉、主要症状体征、入院诊断"
                  type="textarea"/>
      </el-form-item>
      <el-form-item label="诊疗经过">
        <el-input v-model="form.courseNote" :rows="4" placeholder="住院期间主要检查、治疗、手术及病情演变"
                  type="textarea"/>
      </el-form-item>
      <el-form-item label="出院情况">
        <el-input v-model="form.treatmentPlan" :rows="3" placeholder="出院时症状体征、切口/管路情况、生命体征"
                  type="textarea"/>
      </el-form-item>
      <el-form-item label="出院医嘱">
        <el-input v-model="form.remark" :rows="3" placeholder="用药、复诊时间、饮食活动、注意事项"
                  type="textarea"/>
      </el-form-item>
    </el-form>

    <div class="flex justify-end gap-2">
      <el-button :disabled="signed" :loading="saving" @click="saveDraft">保存草稿</el-button>
      <el-button v-if="signed" :icon="Printer" @click="printRecord">打印出院记录</el-button>
      <el-button v-else :loading="signing" type="primary" @click="saveAndSign">
        保存并签名
      </el-button>
    </div>
    <SignPinDialog ref="pinDialogRef" v-model="pinDialogVisible"/>
  </div>
</template>

<script setup>
import {reactive, ref, watch} from 'vue'
import {ElMessage} from 'element-plus'
import {Printer} from '@element-plus/icons-vue'
import {
  getInpatientRecordDetail,
  getInpatientRecordListPage,
  saveInpatientRecord,
  submitInpatientRecord,
} from '@/api/inpatientRecord'
import {printDischargeRecord} from '@/lib/dischargePrint'
import {handleEmrSubmitVeto} from '@/lib/emrSubmit'
import IcdDiagnosisSelect from '@/components/his/IcdDiagnosisSelect.vue'
import SignPinDialog from '@/components/his/SignPinDialog.vue'

const props = defineProps({
  admissionId: {type: [String, Number], default: null},
  // 住院详情里的 admission 段：打印抬头与患者信息
  admission: {type: Object, default: () => ({})},
  deathFlag: {type: Number, default: 0},
  hospitalName: {type: String, default: ''},
  // 出院打印附加数据：主管医生签名笔迹 + 本次住院已发布检查/检验报告
  printMeta: {type: Object, default: () => ({})},
  // 出院指导（用药/饮食/活动/复诊）并入出院记录一起打印，不再单独出指导单
  guide: {type: Object, default: () => ({})},
})
const emit = defineEmits(['signed', 'changed'])

const recordId = ref('')
const recordNo = ref('')
const signed = ref(false)
const saving = ref(false)
const signing = ref(false)
const pinDialogRef = ref(null)
const pinDialogVisible = ref(false)

const form = reactive({
  recordTime: '',
  diagnosisCode: '',
  diagnosisName: '',
  presentIllness: '',
  courseNote: '',
  treatmentPlan: '',
  remark: '',
})

const recordType = () => (props.deathFlag === 1 ? 8 : 7)

const fill = (d) => {
  recordId.value = d.id || ''
  recordNo.value = d.recordNo || ''
  signed.value = d.signStatus === 1
  form.recordTime = (d.recordTime || '').replace(' ', 'T')
  form.diagnosisCode = d.diagnosisCode || ''
  form.diagnosisName = d.diagnosisName || ''
  form.presentIllness = d.presentIllness || ''
  form.courseNote = d.courseNote || ''
  form.treatmentPlan = d.treatmentPlan || ''
  form.remark = d.remark || ''
}

const reset = () => {
  recordId.value = ''
  recordNo.value = ''
  signed.value = false
  Object.assign(form, {
    recordTime: '', diagnosisCode: '', diagnosisName: '',
    presentIllness: '', courseNote: '', treatmentPlan: '', remark: '',
  })
}

const detail = ref(null)

const load = async () => {
  reset()
  detail.value = null
  if (!props.admissionId)
    return
  try {
    const res = await getInpatientRecordListPage({
      admissionId: props.admissionId,
      recordType: recordType(),
      pageNum: 1,
      pageSize: 10,
    })
    const rows = res.data?.records || []
    // 同一入院可能有多份（草稿/已签），优先已签名，其次最新
    const row = rows.find((r) => r.signStatus === 1) || rows[0]
    if (!row) {
      // 新建时带出住院主诊断，医生少打一次字
      form.diagnosisCode = props.admission?.mainDiagnosisCode || ''
      form.diagnosisName = props.admission?.mainDiagnosisName || props.admission?.diagnosis || ''
      return
    }
    const d = await getInpatientRecordDetail(row.id)
    detail.value = d.data
    fill(d.data || {})
    if (signed.value)
      emit('signed', d.data)
  } catch (e) {
    console.error('加载出院记录失败', e)
  }
}

watch(() => [props.admissionId, props.deathFlag], load, {immediate: true})

const payload = () => ({
  ...form,
  admissionId: props.admissionId,
  recordType: recordType(),
  recordTitle: props.deathFlag === 1 ? '死亡记录' : '出院记录',
  ...(recordId.value ? {id: recordId.value} : {}),
})

const saveDraft = async () => {
  if (!props.admissionId) {
    ElMessage.warning('缺少住院信息')
    return null
  }
  if (!form.diagnosisName) {
    ElMessage.warning('出院诊断必填')
    return null
  }
  saving.value = true
  try {
    const res = await saveInpatientRecord(payload())
    detail.value = res.data
    fill(res.data || {})
    ElMessage.success('出院记录已保存（未签名，不能办出院）')
    emit('changed')
    return res.data
  } catch (e) {
    console.error('保存出院记录失败', e)
    return null
  } finally {
    saving.value = false
  }
}

const saveAndSign = async () => {
  signing.value = true
  let pin = null
  let recordId = null
  try {
    const saved = await saveDraft()
    if (!saved?.id)
      return
    recordId = saved.id
    pin = await pinDialogRef.value.askPin()
    if (pin == null) {
      ElMessage.info('已取消签名，出院记录仍是草稿')
      return
    }
    await submitInpatientRecord({ids: [recordId], pin}, {silent: true})
    const d = await getInpatientRecordDetail(recordId)
    detail.value = d.data
    fill(d.data || {})
    ElMessage.success('出院记录已签名，可继续办理出院')
    emit('signed', d.data)
    emit('changed')
  } catch (e) {
    // 临床规则否决项：与病历文书提交同一交互（去修改 / 仍要签名）
    const action = await handleEmrSubmitVeto(e)
    if (action === null) {
      ElMessage.error(e?.message || '出院记录签名失败')
      return
    }
    if (action !== 'force' || !recordId || pin == null) {
      return
    }
    try {
      await submitInpatientRecord({ids: [recordId], pin, forceSubmit: true})
      const d = await getInpatientRecordDetail(recordId)
      detail.value = d.data
      fill(d.data || {})
      ElMessage.success('出院记录已签名（否决项已留痕），可继续办理出院')
      emit('signed', d.data)
      emit('changed')
    } catch (forceError) {
      console.error('签名出院记录失败', forceError)
    }
  } finally {
    signing.value = false
  }
}

const printRecord = () => {
  if (!detail.value) {
    ElMessage.warning('请先加载出院记录')
    return
  }
  // 出院前打印时 admission 还没有出院时间，用记录时间兜底，避免纸上出院时间是空的
  const printAdmission = {...props.admission, dischargeTime: props.admission?.dischargeTime || detail.value?.recordTime}
  printDischargeRecord(detail.value, printAdmission, props.hospitalName, props.printMeta, props.guide)
}
</script>