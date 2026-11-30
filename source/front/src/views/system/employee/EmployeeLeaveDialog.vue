<template>
  <el-dialog v-model="visible" title="办理离职 / 退休" width="560px">
    <el-alert :closable="false" show-icon type="warning">
      办理后将停用该员工账号、吊销名下有效签名证书，并通知医务科备案。
      只是暂时停用账号请走「编辑 → 账号状态」，那条路不会动证书。
    </el-alert>

    <el-form ref="formRef" :model="formData" :rules="rules" class="mt-4" label-width="96px">
      <el-form-item label="员工">
        <span class="font-medium text-slate-800">{{ employee?.empName || '' }}</span>
        <span class="ml-2 text-xs text-slate-400">{{ employee?.empCode || '' }}</span>
      </el-form-item>
      <el-form-item label="办理类型" prop="employmentStatus">
        <el-radio-group v-model="formData.employmentStatus">
          <el-radio :value="2">离职</el-radio>
          <el-radio :value="3">退休</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="离职日期" prop="leaveDate">
        <el-date-picker v-model="formData.leaveDate" class="w-full" placeholder="请选择日期"
                        type="date" value-format="YYYY-MM-DD"/>
      </el-form-item>
      <el-form-item label="原因" prop="leaveReason">
        <el-input v-model="formData.leaveReason" maxlength="200" :rows="3" show-word-limit
                  placeholder="如：个人原因辞职 / 合同到期 / 调离本院 / 退休" type="textarea"/>
      </el-form-item>
      <el-form-item label="签名证书">
        <div v-loading="certLoading" class="text-sm">
          <template v-if="cert">
            <el-tag size="small" type="success">有效</el-tag>
            <span class="ml-2 font-mono text-slate-700">{{ cert.certNo }}</span>
            <p class="mt-1 text-xs text-slate-500">办理后该证书立即吊销，历史签名仍可用其公钥验签。</p>
          </template>
          <span v-else-if="!certLoading" class="text-slate-400">名下无有效签名证书，本次只停用账号。</span>
        </div>
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button :loading="submitLoading" type="danger" @click="handleSubmit">确认办理</el-button>
    </template>
  </el-dialog>
</template>

<script lang="js" setup>
import {computed, reactive, ref, watch} from 'vue'
import {ElMessage} from 'element-plus'
import {leaveEmployee} from '@/api/system'
import {getSignCertByEmp} from '@/api/signature'

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  employee: {type: Object, default: null},
})
const emit = defineEmits(['update:modelValue', 'saved'])

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
})

const formRef = ref(null)
const submitLoading = ref(false)
const certLoading = ref(false)
const cert = ref(null)
const formData = reactive({
  employmentStatus: 2,
  leaveDate: '',
  leaveReason: '',
})

const rules = {
  employmentStatus: [{required: true, message: '请选择离职或退休', trigger: 'change'}],
  leaveDate: [{required: true, message: '请选择离职日期', trigger: 'change'}],
  leaveReason: [{required: true, message: '请填写原因', trigger: 'blur'}],
}

const today = () => {
  const d = new Date()
  const p = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`
}

watch(visible, async (open) => {
  if (!open) return
  formData.employmentStatus = 2
  formData.leaveDate = today()
  formData.leaveReason = ''
  cert.value = null
  if (!props.employee?.id) return
  certLoading.value = true
  try {
    const res = await getSignCertByEmp(props.employee.id)
    cert.value = res.data || null
  } catch (e) {
    // 证书取不到不阻断离职办理：后端仍会按员工ID再查一次有效证书
    console.error('加载员工签名证书失败', e)
  } finally {
    certLoading.value = false
  }
})

const handleSubmit = async () => {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  submitLoading.value = true
  try {
    const res = await leaveEmployee({
      id: props.employee.id,
      employmentStatus: formData.employmentStatus,
      leaveDate: formData.leaveDate,
      leaveReason: formData.leaveReason.trim(),
    })
    if (res.code === 200) {
      ElMessage.success(res.data || '办理成功')
      visible.value = false
      emit('saved')
    }
  } catch (error) {
    // 错误已由全局拦截器统一提示
  } finally {
    submitLoading.value = false
  }
}
</script>
