<template>
  <div>
    <div class="mb-3 flex items-center gap-2 rounded-lg bg-slate-50 px-3 py-2 text-xs text-slate-600">
      <el-tag :type="signed ? 'success' : recordId ? 'warning' : 'info'" effect="plain" size="small">
        {{ signed ? '已签名' : recordId ? '草稿未签名' : '尚未书写' }}
      </el-tag>
      <el-tag v-if="signed && !archived" :type="seniorSigned ? 'success' : 'warning'" effect="plain" size="small">
        {{ seniorSigned ? '已上级审签' : '待上级审签' }}
      </el-tag>
      <span class="flex-1"></span>
      <span v-if="recordNo" class="text-slate-400">{{ recordNo }}</span>
    </div>

    <!-- 上级审签：书写医师签名后由主治医师及以上复核；不阻塞打印与结算，归档前完成即可 -->
    <div v-if="signed && !archived"
         class="mb-3 flex items-center gap-2 rounded-lg px-3 py-2 text-xs"
         :class="seniorSigned ? 'bg-emerald-50 text-emerald-700' : 'bg-amber-50 text-amber-700'">
      <span class="font-medium">{{ seniorSigned ? '上级医师已审签' : '待上级医师审签' }}</span>
      <span v-if="seniorSigned">{{ detail?.seniorDoctorName }} · {{ detail?.seniorReviewTime }}</span>
      <span v-else>须由主治医师及以上职称的上级医师复核签名（病案归档前完成）</span>
      <span class="flex-1"></span>
      <el-button v-if="!seniorSigned" v-perm="'ipd:record:edit'" :loading="reviewing"
                 size="small" type="primary" @click="doSeniorReview">
        提交上级审签
      </el-button>
    </div>

    <el-form :disabled="signed" label-width="140px">
      <div class="grid grid-cols-2 gap-x-4">
        <el-form-item label="记录时间">
          <el-date-picker v-model="form.recordTime" class="!w-full" placeholder="留空取当前时间"
                          type="datetime" value-format="YYYY-MM-DDTHH:mm:ss"/>
        </el-form-item>
        <el-form-item label="入院诊断">
          <span class="w-full truncate text-sm text-slate-700" :title="admitDiagnosisText">
            {{ admitDiagnosisText || '—' }}
          </span>
        </el-form-item>
      </div>
      <el-form-item label="出院诊断（主要）" required>
        <IcdDiagnosisSelect v-model:model-value="mainDiag.icdCode" v-model:name="mainDiag.icdName"
                            placeholder="输入诊断名称 / ICD 编码搜索"/>
      </el-form-item>
      <el-form-item v-for="(d, i) in otherDiags" :key="i" :label="`其他诊断${i + 1}`">
        <div class="flex w-full items-center gap-2">
          <IcdDiagnosisSelect v-model:model-value="d.icdCode" v-model:name="d.icdName" class="flex-1"
                              placeholder="其他诊断（可留空）"/>
          <el-button v-if="!signed" :icon="Delete" text type="danger" @click="otherDiags.splice(i, 1)"/>
        </div>
      </el-form-item>
      <el-form-item v-if="!signed" label=" ">
        <el-button :icon="Plus" text type="primary" @click="otherDiags.push({icdCode: '', icdName: ''})">
          添加其他诊断
        </el-button>
      </el-form-item>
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
import {computed, reactive, ref, watch} from 'vue'
import {ElMessage} from 'element-plus'
import {Delete, Plus, Printer} from '@element-plus/icons-vue'
import {
  getInpatientRecordDetail,
  getInpatientRecordListPage,
  saveInpatientRecord,
  seniorReviewInpatientRecord,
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
const reviewing = ref(false)
const pinDialogRef = ref(null)
const pinDialogVisible = ref(false)

const form = reactive({
  recordTime: '',
  presentIllness: '',
  courseNote: '',
  treatmentPlan: '',
  remark: '',
})

// 出院诊断：主诊断固定一行（必填），其他诊断可增删（对应病案首页"其他诊断"栏）
const mainDiag = reactive({icdCode: '', icdName: ''})
const otherDiags = ref([])

const recordType = () => (props.deathFlag === 1 ? 8 : 7)

const fill = (d) => {
  recordId.value = d.id || ''
  recordNo.value = d.recordNo || ''
  signed.value = d.signStatus === 1
  form.recordTime = (d.recordTime || '').replace(' ', 'T')
  form.presentIllness = d.presentIllness || ''
  form.courseNote = d.courseNote || ''
  form.treatmentPlan = d.treatmentPlan || ''
  form.remark = d.remark || ''
  // 诊断明细优先取文书快照；历史文书只有单条诊断时接口会给成一条主诊断
  const list = Array.isArray(d.diagnoses) ? d.diagnoses : []
  const main = list.find((x) => x.diagType === 1) || null
  mainDiag.icdCode = main?.icdCode || d.diagnosisCode || ''
  mainDiag.icdName = main?.icdName || d.diagnosisName || ''
  otherDiags.value = list.filter((x) => x.diagType !== 1)
      .map((x) => ({icdCode: x.icdCode || '', icdName: x.icdName || ''}))
}

const reset = () => {
  recordId.value = ''
  recordNo.value = ''
  signed.value = false
  Object.assign(form, {
    recordTime: '', presentIllness: '', courseNote: '', treatmentPlan: '', remark: '',
  })
  mainDiag.icdCode = ''
  mainDiag.icdName = ''
  otherDiags.value = []
}

const detail = ref(null)

// 入院诊断来自入院登记（admit_diagnosis_*），出院记录只读展示、不重录
const admitDiagnosisText = computed(() => detail.value?.admitDiagnosisName
    || props.admission?.admitDiagnosisName || props.admission?.diagnosis || '')

const seniorSigned = computed(() => detail.value?.seniorSignStatus === 1)
// 归档后不再提示审签（历史存量文书是既成事实，追溯只会在界面上堆一堆"待审签"）
const archived = computed(() => detail.value?.recordStatus === 3)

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
      mainDiag.icdCode = props.admission?.mainDiagnosisCode || ''
      mainDiag.icdName = props.admission?.mainDiagnosisName || props.admission?.diagnosis || ''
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

// 诊断组装：主诊断必须在前（diagType=1），其他诊断按录入顺序（diagType=2），空行丢弃
const buildDiagnoses = () => {
  const list = []
  if (mainDiag.icdName)
    list.push({diagType: 1, icdCode: mainDiag.icdCode, icdName: mainDiag.icdName})
  for (const d of otherDiags.value) {
    if (d.icdName)
      list.push({diagType: 2, icdCode: d.icdCode, icdName: d.icdName})
  }
  return list
}

const payload = () => ({
  ...form,
  admissionId: props.admissionId,
  recordType: recordType(),
  recordTitle: props.deathFlag === 1 ? '死亡记录' : '出院记录',
  // 兼容字段：主诊断同时写进单诊断列，列表行/DRG 预分组/历史打印都读这两列
  diagnosisCode: mainDiag.icdCode,
  diagnosisName: mainDiag.icdName,
  diagnoses: buildDiagnoses(),
  ...(recordId.value ? {id: recordId.value} : {}),
})

const saveDraft = async () => {
  if (!props.admissionId) {
    ElMessage.warning('缺少住院信息')
    return null
  }
  if (!mainDiag.icdName) {
    ElMessage.warning('出院诊断（主要）必填')
    return null
  }
  saving.value = true
  try {
    const res = await saveInpatientRecord(payload())
    detail.value = res.data
    fill(res.data || {})
    ElMessage.success('出院记录已保存为草稿（须经书写医师签名后生效）')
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

// 上级审签：须由主治医师及以上职称、且不是书写医师本人的上级医师操作（职称与自审由服务端卡）
const doSeniorReview = async () => {
  if (!detail.value?.id) {
    ElMessage.warning('请先完成出院记录签名')
    return
  }
  reviewing.value = true
  try {
    const pin = await pinDialogRef.value.askPin()
    if (pin == null)
      return
    await seniorReviewInpatientRecord({id: detail.value.id, pin})
    const d = await getInpatientRecordDetail(detail.value.id)
    detail.value = d.data
    fill(d.data || {})
    ElMessage.success('上级审签完成')
    emit('changed')
  } catch (e) {
    console.error('上级审签失败', e)
  } finally {
    reviewing.value = false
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