<template>
  <el-dialog v-model="visible" title="审批临时授权申请" width="520px">
    <el-descriptions :column="1" border size="small">
      <el-descriptions-item label="员工">{{ row?.employeeName }}</el-descriptions-item>
      <el-descriptions-item label="岗位">{{ row?.deptName }} / {{ row?.roleName }}</el-descriptions-item>
      <el-descriptions-item label="有效期">{{ row?.validFrom }} 至 {{ row?.validUntil }}</el-descriptions-item>
      <el-descriptions-item label="申请人">{{ row?.createBy }} · {{ row?.createTime }}</el-descriptions-item>
    </el-descriptions>

    <el-form ref="formRef" :model="formData" :rules="rules" class="mt-3" label-width="80px">
      <el-form-item label="审批结果" prop="pass">
        <el-radio-group v-model="formData.pass">
          <el-radio :value="true">通过</el-radio>
          <el-radio :value="false">驳回</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="审批意见" prop="remark">
        <el-input
            v-model="formData.remark"
            :rows="3"
            maxlength="500"
            :placeholder="formData.pass === false ? '驳回必须写清原因' : '可留空'"
            show-word-limit
            type="textarea"
        />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button v-perm="'system:permApply:approve'" :loading="submitLoading" type="primary" @click="handleSubmit">
        提交
      </el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script lang="js" setup>
import {computed, reactive, ref, watch} from 'vue'
import {ElMessage} from 'element-plus'
import {approvePermApply} from '@/api/permApply'

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null},
})
const emit = defineEmits(['update:modelValue', 'saved'])

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
})

const formRef = ref(null)
const submitLoading = ref(false)
const formData = reactive({pass: true, remark: ''})

const rules = {
  pass: [{required: true, message: '请选择审批结果', trigger: 'change'}],
  remark: [{
    validator: (rule, value, cb) => {
      if (formData.pass === false && !String(value || '').trim()) {
        cb(new Error('驳回必须填写意见'))
        return
      }
      cb()
    },
    trigger: 'blur',
  }],
}

watch(visible, (open) => {
  if (!open) return
  formData.pass = true
  formData.remark = ''
  formRef.value?.clearValidate?.()
})

const handleSubmit = async () => {
  if (!formRef.value || !props.row) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  submitLoading.value = true
  try {
    const res = await approvePermApply({id: props.row.id, pass: formData.pass, remark: formData.remark})
    if (res.code === 200) {
      ElMessage.success(formData.pass ? '已通过，岗位立即生效' : '已驳回')
      visible.value = false
      emit('saved')
    }
  } catch (error) {
    console.error('审批失败', error)
  } finally {
    submitLoading.value = false
  }
}
</script>