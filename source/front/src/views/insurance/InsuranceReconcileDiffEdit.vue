<template>
  <el-dialog v-model="visible" append-to-body title="处理对账差异" width="560px">
    <div class="mb-4 space-y-1 rounded bg-slate-50 p-3 text-sm">
      <div><span class="text-slate-500">结算单号：</span>{{ row?.settleNo || '—' }}</div>
      <div><span class="text-slate-500">差异类型：</span>{{ row?.diffTypeText || '—' }}</div>
      <div>
        <span class="text-slate-500">金额：</span>本地 ¥{{ money(row?.localAmount) }}
        <span class="mx-1 text-slate-300">/</span>医保侧
        {{ row?.remoteAmount == null ? '无此笔' : '¥' + money(row.remoteAmount) }}
      </div>
      <div class="text-slate-600">{{ row?.diffDesc }}</div>
    </div>
    <el-form :model="form" label-width="84px">
      <el-form-item label="处理结论" required>
        <el-radio-group v-model="form.handleStatus">
          <el-radio :value="1">已补传</el-radio>
          <el-radio :value="2">已冲正</el-radio>
          <el-radio :value="3">无需处理</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item :required="form.handleStatus === 3" label="处理说明">
        <el-input v-model="form.handleRemark" :rows="3" maxlength="500" placeholder="填明原因与处理经过"
                  show-word-limit type="textarea"/>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button :loading="saving" type="primary" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue'
import {ElMessage} from 'element-plus'
import {handleReconcileDiff} from '@/api/settlement'

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null}
})
const emit = defineEmits(['update:modelValue', 'saved'])

const visible = computed({
  get: () => props.modelValue,
  set: (val) => emit('update:modelValue', val)
})

const form = ref({handleStatus: 1, handleRemark: ''})
const saving = ref(false)

const money = (val) => (val == null ? '—' : Number(val).toFixed(2))

watch(() => props.modelValue, (open) => {
  if (open) {
    form.value = {handleStatus: 1, handleRemark: ''}
  }
})

function submit() {
  if (!props.row?.id) return
  if (form.value.handleStatus === 3 && !form.value.handleRemark.trim()) {
    ElMessage.warning('选「无需处理」必须填写处理说明')
    return
  }
  saving.value = true
  handleReconcileDiff({
    id: props.row.id,
    handleStatus: form.value.handleStatus,
    handleRemark: form.value.handleRemark
  })
      .then(() => {
        ElMessage.success('已保存')
        visible.value = false
        emit('saved')
      })
      .catch(() => {
      })
      .finally(() => {
        saving.value = false
      })
}
</script>
