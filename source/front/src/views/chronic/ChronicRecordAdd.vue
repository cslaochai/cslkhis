<template>
  <el-dialog v-model="visible" destroy-on-close title="慢病建档" width="560px">
    <el-alert v-if="qualification && !qualification.qualified" :closable="false" :title="qualification.reason"
              class="!mb-3" data-testid="chronic-form-noqual" description="不影响本次建档，建档后即纳入年度随访；只在首次为患者开长期处方时校验职称"
              show-icon type="warning"/>
    <el-form label-width="110px">
      <el-form-item label="患者" required>
        <PatientSelect v-model="form.patientId" :selected-patient="patientEcho" data-testid="chronic-form-patient"
                       @select="onPatientSelect"/>
      </el-form-item>
      <el-form-item label="慢病病种" required>
        <el-select v-model="form.diseaseCode" data-testid="chronic-form-disease" filterable style="width:100%"
                   @change="onDiseaseChange">
          <el-option v-for="d in diseaseList" :key="d.primaryCode" :value="d.primaryCode"
                     :label="`${d.diseaseName}（${d.primaryCode}）`"/>
        </el-select>
      </el-form-item>
      <el-form-item label="慢病名称" required>
        <el-input v-model="form.diseaseName" data-testid="chronic-form-disease-name"
                  placeholder="选中病种自动回填，可手动补并发症描述"/>
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="form.remark" :rows="2" data-testid="chronic-form-remark" placeholder="诊断依据 / 随访材料说明"
                  type="textarea"/>
      </el-form-item>
    </el-form>
    <template #footer>
      <!-- 不禁用：资格不足不影响建档（规范只对「首次开长处方」要求中级职称），
           该不该拦由后端按「该患者该病种是否已有有效档案」裁决，前端拦死反而让人看不到真实原因 -->
      <el-button :loading="submitting" data-testid="chronic-form-save" type="primary"
                 @click="onSubmit">保存建档
      </el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 慢病建档弹框（自 ChronicRecordView 拆出，建档只有新增、无修改）
 *
 * 口径（服务端为准，前端不自判）：
 *  - 建档 = 纳入年度随访管理（confirmStatus=1，建档医生=当前登录医生、科室=当前科室）。
 *    依据《长期处方管理规范（试行）》：规范只规定「长期处方由谁开」，没有「建档由谁建」的职称限制，
 *    慢病专员、公卫医师、护士都能建；职称闸在首次开长处方时由后端把。
 *  - 同患者同一慢病编码只允许一条有效档案 —— 重复建档会被服务端拒绝，前端不拦、不静默。
 *  - 病种下拉读省长期处方适用病种目录（98 种，sys_long_rx_disease），不再读 his_chronic_disease 字典：
 *    字典只有 17 条国家基本公卫监测病种，慢阻肺以外的呼吸病、冠心病、银屑病、青光眼等目录病种建不了档。
 *    目录病种的 primaryCode 就是建档的 diseaseCode（无可靠 ICD 对照的给 LRXnn 内部码）。
 */
import {computed, onMounted, reactive, ref, watch} from 'vue'
import {ElMessage} from 'element-plus'
import PatientSelect from '@/components/his/PatientSelect.vue'
import {upsertChronicRecord, getEnrollQualification, getLongRxDiseaseSelectList} from '@/api/chronic'

const props = defineProps({
  // v-model 控制显隐
  modelValue: {type: Boolean, default: false},
  // 就地建档预填（医生站/急诊站诊断命中慢病病种时带入患者与病种）；仍可修改，不是只读回显
  preset: {type: Object, default: null},
})
const emit = defineEmits(['update:modelValue', 'saved'])

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
})

const diseaseList = ref([])
onMounted(async () => {
  try {
    const res = await getLongRxDiseaseSelectList()
    diseaseList.value = res.data || []
  } catch (e) {
    console.error('加载长期处方适用病种目录失败', e)
    diseaseList.value = []
  }
})

// ---------- 长处方开具资质（职称 + 本科室常规病种）----------
// 服务端 upsert/review 各自复核；这里只负责提示，不拦按钮。
// 拿不到资格（接口异常）时按「未限制」放行，不因一次网络抖动挡住建档。
const qualification = ref(null)
const loadQualification = async () => {
  try {
    const res = await getEnrollQualification()
    qualification.value = res.data || null
  } catch (e) {
    console.error('加载长处方开具资质失败', e)
    qualification.value = null
  }
}

const submitting = ref(false)
const form = reactive({patientId: null, patientName: '', patientNo: '', diseaseCode: '', diseaseName: '', remark: ''})

// 患者框回显：预填只给了 id 时，PatientSelect 的搜索结果集里没有这个人，靠 selectedPatient 静态选项显示「姓名 (患者号)」
const patientEcho = computed(() => {
  const p = props.preset
  if (!p?.patientId) return null
  return {id: p.patientId, patientName: p.patientName || '', patientNo: p.patientNo || ''}
})

// 每次打开清空表单（与拆分前 onCreate 口径一致）；带预填时用预填覆盖
watch(() => props.modelValue, (v) => {
  if (!v) return
  // 每次打开都重取资格：职称/科室可能刚被改过，缓存一次会给出错误的按钮状态
  loadQualification()
  Object.assign(form, {patientId: null, patientName: '', patientNo: '', diseaseCode: '', diseaseName: '', remark: ''})
  const p = props.preset
  if (p) {
    Object.assign(form, {
      patientId: p.patientId ?? null,
      patientName: p.patientName || '',
      patientNo: p.patientNo || '',
      diseaseCode: p.diseaseCode || '',
      diseaseName: p.diseaseName || '',
    })
  }
})

const onPatientSelect = (p) => {
  form.patientName = p?.patientName || ''
  form.patientNo = p?.patientNo || p?.patientNoStr || ''
}
const onDiseaseChange = (code) => {
  const d = diseaseList.value.find((x) => String(x.primaryCode) === String(code))
  form.diseaseName = d?.diseaseName || ''
}
const onSubmit = async () => {
  if (!form.patientId) return ElMessage.warning('请选择患者')
  if (!form.diseaseCode) return ElMessage.warning('请选择慢病病种')
  if (!form.diseaseName?.trim()) return ElMessage.warning('请填写慢病名称')
  submitting.value = true
  try {
    const res = await upsertChronicRecord({
      patientId: form.patientId,
      patientNo: form.patientNo,
      patientName: form.patientName,
      diseaseCode: form.diseaseCode,
      diseaseName: form.diseaseName,
      remark: form.remark?.trim() || undefined,
    })
    if (res.code === 200) {
      ElMessage.success('建档成功，已纳入年度随访')
      visible.value = false
      emit('saved')
    } 
  } catch (e) {
    console.error(e)
  } finally {
    submitting.value = false
  }
}
</script>
