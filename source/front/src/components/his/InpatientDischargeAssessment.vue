<template>
  <section class="rounded-lg border border-slate-200 p-3">
    <div class="mb-2 flex items-center justify-between">
      <div class="text-sm font-medium text-slate-700">出院评估（签名后出院才放行）</div>
      <el-button v-if="!signed" size="small" type="primary" :loading="loading" @click="loadDraft">
        {{ draft ? '重新生成草稿' : '生成评估草稿' }}
      </el-button>
    </div>

    <div v-if="signed" class="rounded bg-emerald-50 p-2 text-xs text-emerald-700">
      已签名：{{ signed.assessorName }} · {{ (signed.signedTime || signed.assessTime || '').slice(0, 16) }} ·
      结论 {{ conclusionText(signed.conclusion) }}
      <span v-if="signed.conclusionNote">（{{ signed.conclusionNote }}）</span>
    </div>

    <div v-else-if="draft">
      <el-table :data="draft.items || []" border max-height="220" size="small">
        <el-table-column label="评估项" min-width="150" prop="name"/>
        <el-table-column label="要求" width="72" align="center">
          <template #default="{row}">
            <el-tag :type="row.isRequired === 1 ? 'danger' : 'info'" effect="plain" size="small">
              {{ row.isRequired === 1 ? '必需' : '参考' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="结果" width="120" align="center">
          <template #default="{row}">
            <el-select v-model="row.met" placeholder="待确认" size="small">
              <el-option label="达标" :value="true"/>
              <el-option label="未达标" :value="false"/>
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="系统取值 / 依据" min-width="180">
          <template #default="{row}">
            <span class="text-xs text-slate-500">{{ row.value || row.evidence || '需人工判断' }}</span>
          </template>
        </el-table-column>
      </el-table>

      <div class="mt-2 grid grid-cols-2 gap-x-4">
        <el-form-item label="评估结论" label-width="80px" required>
          <el-radio-group v-model="form.conclusion">
            <el-radio :value="1">符合</el-radio>
            <el-radio :value="2">不符合</el-radio>
            <el-radio :value="3">需上级确认</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="医师签名" label-width="80px" required>
          <el-input v-model="form.signature" placeholder="输入本人姓名"/>
        </el-form-item>
      </div>
      <el-form-item label="结论说明" label-width="80px">
        <el-input v-model="form.conclusionNote" :rows="2" placeholder="不符合原因 / 上级意见" type="textarea"/>
      </el-form-item>
      <div class="flex items-center justify-between">
        <span class="text-xs text-slate-400">结论「不符合」只能走非医嘱离院；「需上级确认」需上级复签后才能出院。</span>
        <el-button :loading="saving" size="small" type="primary" @click="saveAssessment">保存并签名</el-button>
      </div>
    </div>

    <div v-else class="rounded bg-slate-50 p-2 text-xs text-slate-500">
      尚未评估。点「生成评估草稿」按当前体温、疗程、给药途径、管路、检验影像等数据预判，再由医师确认签名。
    </div>
  </section>
</template>

<script setup>
import {reactive, ref, watch} from 'vue'
import {ElMessage} from 'element-plus'
import {
  draftDischargeAssessment,
  getLatestDischargeAssessment,
  saveDischargeAssessment,
} from '@/api/dischargeDocument'

const props = defineProps({
  admissionId: {type: [String, Number], default: null},
})
const emit = defineEmits(['signed'])

const latest = ref(null)
const signed = ref(null)
const draft = ref(null)
const loading = ref(false)
const saving = ref(false)

const form = reactive({
  conclusion: 1,
  conclusionNote: '',
  signature: '',
})

const conclusionText = (v) => ({1: '符合', 2: '不符合', 3: '需上级确认'}[v] || '未判定')

const loadLatest = async () => {
  latest.value = null
  signed.value = null
  draft.value = null
  if (!props.admissionId)
    return
  try {
    const res = await getLatestDischargeAssessment(props.admissionId)
    latest.value = res.data || null
    if (res.data?.status === 1) {
      signed.value = res.data
      emit('signed', res.data)
    }
  } catch (e) {
    console.error('加载出院评估失败', e)
  }
}

const loadDraft = async () => {
  if (!props.admissionId)
    return
  loading.value = true
  try {
    const res = await draftDischargeAssessment(props.admissionId)
    draft.value = res.data || null
    form.conclusion = res.data?.suggestedConclusion || 1
    form.signature = localStorage.getItem('realName') || ''
  } catch (e) {
    console.error('生成出院评估草稿失败', e)
  } finally {
    loading.value = false
  }
}

const saveAssessment = async () => {
  if (!form.signature.trim()) {
    ElMessage.warning('请填写医师签名')
    return
  }
  if (!draft.value?.items?.length) {
    ElMessage.warning('评估项为空，无法签名')
    return
  }
  saving.value = true
  try {
    await saveDischargeAssessment({
      admissionId: props.admissionId,
      conclusion: form.conclusion,
      conclusionNote: form.conclusionNote || undefined,
      itemsJson: JSON.stringify(draft.value.items),
      signature: form.signature.trim(),
    })
    ElMessage.success('出院评估已签名')
    await loadLatest()
  } catch (e) {
    console.error('保存出院评估失败', e)
  } finally {
    saving.value = false
  }
}

watch(() => props.admissionId, loadLatest, {immediate: true})
</script>