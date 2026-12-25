<template>
  <el-dialog :model-value="modelValue" destroy-on-close data-testid="chronic-review-dialog" title="慢病复审"
             width="620px" @update:model-value="onVisible">
    <p class="review-head">
      {{ row?.patientName }} · {{ row?.diseaseName }}（{{ row?.diseaseCode }}）
      <span class="muted ml-2">档案 {{ row?.recordNo }} · 现有效期至 {{ row?.validTo || '不限' }}</span>
    </p>
    <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
      <el-form-item label="用药依从性" prop="compliance">
        <el-radio-group v-model="form.compliance" data-testid="review-compliance">
          <el-radio :value="1">良好</el-radio>
          <el-radio :value="2">一般</el-radio>
          <el-radio :value="3">差</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="病情控制" prop="controlStatus">
        <el-radio-group v-model="form.controlStatus" data-testid="review-control">
          <el-radio :value="1">达标</el-radio>
          <el-radio :value="2">未达标</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="不良反应">
        <el-radio-group v-model="form.adverseFlag" data-testid="review-adverse">
          <el-radio :value="0">无</el-radio>
          <el-radio :value="1">有</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="方案调整">
        <el-radio-group v-model="form.planAdjusted" data-testid="review-plan">
          <el-radio :value="0">未调整</el-radio>
          <el-radio :value="1">已调整</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="复审结论" prop="conclusion">
        <el-radio-group v-model="form.conclusion" data-testid="review-conclusion">
          <el-radio :value="1">续期</el-radio>
          <el-radio :value="2">终止长处方</el-radio>
          <el-radio :value="3">作废档案</el-radio>
        </el-radio-group>
        <p class="muted mt-1 w-full">{{ conclusionTip }}</p>
      </el-form-item>
      <el-form-item v-if="form.conclusion === 1" label="有效期至" prop="validTo">
        <!-- date-picker 不透传 data-testid，包一层承载（自动化验收按 this 取值） -->
        <span data-testid="review-valid-to">
          <el-date-picker v-model="form.validTo" :disabled-date="disableDate"
                          style="width:180px" type="date" value-format="YYYY-MM-DD"/>
        </span>
        <span class="muted ml-2">最长 12 个月</span>
      </el-form-item>
      <el-form-item :label="form.conclusion === 1 ? '复审意见' : '原因'">
        <el-input v-model="form.remark" :placeholder="form.conclusion === 1 ? '本次评估依据' : '必填'"
                  :rows="3" data-testid="review-remark" type="textarea"/>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button :loading="submitting" data-testid="review-submit" type="primary" @click="onSubmit">
        {{ submitText }}
      </el-button>
      <el-button @click="emit('update:modelValue', false)">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 慢病档案复审弹框（自 ChronicRecordView 拆出）
 *
 * 复审 = 一次评估 + 一个结论，不再只是「有效期 +12 个月」：
 *  - 省细则要求长期处方患者每 3 个月复诊随访、档案年度复审，抽查要看「这一次评了什么、凭什么续」；
 *  - 结论三选一在服务端同一事务里联动：续期改有效期；终止长处方停该病种资格（档案与随访保留）；
 *    作废档案退出在管台账并关随访与到期待办。
 *  - 资质：认定科室本人随时可审；跨科室代审由服务端按疾病相关专业判，不卡职称。
 */
import {computed, reactive, ref, watch} from 'vue'
import {ElMessage} from 'element-plus'
import {reviewChronicRecord} from '@/api/chronic'

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null},
})
const emit = defineEmits(['update:modelValue', 'saved'])

const onVisible = (v) => emit('update:modelValue', v)

const formRef = ref(null)
const submitting = ref(false)
const form = reactive({compliance: null, controlStatus: null, adverseFlag: 0, planAdjusted: 0, conclusion: 1, validTo: '', remark: ''})

const rules = {
  compliance: [{required: true, message: '请选择用药依从性', trigger: 'change'}],
  controlStatus: [{required: true, message: '请选择病情控制情况', trigger: 'change'}],
  conclusion: [{required: true, message: '请选择复审结论', trigger: 'change'}],
  validTo: [{required: true, message: '请选择有效期', trigger: 'change'}],
}

// 默认有效期 = 今天 +12 个月（年度复审口径），可往前调，不能超过 12 个月
const dateStr = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
const defaultValidTo = () => {
  const d = new Date()
  d.setMonth(d.getMonth() + 12)
  return dateStr(d)
}
const maxValidTo = () => {
  const d = new Date()
  d.setMonth(d.getMonth() + 12)
  return d
}
const disableDate = (d) => d.getTime() < Date.now() - 86400000 || d.getTime() > maxValidTo().getTime()

watch(() => props.modelValue, (v) => {
  if (!v) return
  formRef.value?.clearValidate()
  Object.assign(form, {
    compliance: null, controlStatus: null, adverseFlag: 0, planAdjusted: 0,
    conclusion: 1, validTo: defaultValidTo(), remark: '',
  })
})

const conclusionTip = computed(() => ({
  1: '有效期顺延，重新纳入随访。',
  2: '只停该病种长处方资格，档案与随访保留。',
  3: '档案退出在管台账，随访与到期待办一并关闭。',
}[form.conclusion] || ''))

const submitText = computed(() => ({1: '确认续期', 2: '确认终止长处方', 3: '确认作废档案'}[form.conclusion] || '提交'))

const onSubmit = async () => {
  const ok = await formRef.value?.validate().catch(() => false)
  if (!ok) return
  if (form.conclusion !== 1 && !form.remark?.trim()) return ElMessage.warning('请填写原因')
  submitting.value = true
  try {
    const res = await reviewChronicRecord({
      recordId: String(props.row?.id),
      validTo: form.conclusion === 1 ? form.validTo : undefined,
      compliance: form.compliance,
      controlStatus: form.controlStatus,
      adverseFlag: form.adverseFlag,
      planAdjusted: form.planAdjusted,
      conclusion: form.conclusion,
      remark: form.remark?.trim() || undefined,
    })
    if (res.code === 200) {
      const msg = form.conclusion === 1
          ? `已续期，有效期至 ${form.validTo}`
          : (form.conclusion === 2 ? '已复审并终止长处方' : '已复审并作废档案')
      ElMessage.success(msg)
      emit('update:modelValue', false)
      emit('saved')
    }
  } catch (e) {
    console.error(e)
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.review-head {
  margin-bottom: 12px;
  font-size: 14px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.muted {
  color: var(--el-text-color-secondary);
  font-size: 12px;
  font-weight: 400;
}
</style>
