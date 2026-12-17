<template>
  <el-dialog
      v-model="visible"
      :title="`资格证书换证：${typeLabel}`"
      append-to-body
      width="760px"
      @closed="handleClosed"
  >
    <div v-if="row" class="mb-4 rounded bg-slate-50 px-3 py-2 text-sm text-slate-600">
      <span class="mr-4">原证书编号：{{ row.certNo || '-' }}</span>
      <span class="mr-4">原发证日期：{{ row.issueDate || '-' }}</span>
      <span>原有效期至：{{ row.validUntil || '长期有效' }}</span>
    </div>
    <el-alert
        v-if="isExpired"
        :closable="false"
        class="mb-4"
        show-icon
        title="该证书已到期，请填写换证后的新证书信息并提交登记"
        type="error"
    />

    <el-form ref="formRef" :model="form" label-width="96px" size="default">
      <el-form-item label="新证书编号" prop="certNo" required>
        <el-input v-model="form.certNo" maxlength="64" placeholder="请输入换证后的证书编号"/>
      </el-form-item>
      <el-form-item label="新发证日期" prop="issueDate">
        <el-date-picker
            v-model="form.issueDate"
            class="!w-full"
            placeholder="发证日期"
            type="date"
            value-format="YYYY-MM-DD"
        />
      </el-form-item>
      <el-form-item label="新有效期至" prop="validUntil">
        <el-date-picker
            v-model="form.validUntil"
            class="!w-full"
            placeholder="不选表示长期有效"
            type="date"
            value-format="YYYY-MM-DD"
        />
      </el-form-item>
      <el-form-item label="发证机关" prop="issueOrg">
        <el-select v-model="form.issueOrg" class="w-full" clearable filterable placeholder="请选择发证机关">
          <el-option
              v-for="item in certOrgOptions"
              :key="item.dictValue"
              :label="item.dictLabel"
              :value="item.dictValue"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="换证备注" prop="remark">
        <el-input
            v-model="form.remark"
            maxlength="512"
            :rows="2"
            placeholder="如：2026 年度注册换证"
            show-word-limit
            type="textarea"
        />
      </el-form-item>
    </el-form>

    <div class="mb-2 mt-4 flex items-center gap-1.5">
      <span class="h-3.5 w-1 rounded bg-blue-500"></span>
      <span class="text-sm font-semibold text-slate-700">换证记录</span>
      <span v-if="renewals.length" class="text-xs text-slate-400">共 {{ renewals.length }} 条</span>
    </div>
    <el-table v-loading="historyLoading" :data="renewals" border max-height="200" size="small">
      <el-table-column label="换证时间" prop="createTime" width="150"/>
      <el-table-column label="原证号 / 原有效期" min-width="170">
        <template #default="{ row: item }">
          <div>{{ item.oldCertNo || '-' }}</div>
          <div class="text-xs text-slate-400">{{ item.oldValidUntil || '长期有效' }}</div>
        </template>
      </el-table-column>
      <el-table-column label="新证号 / 新有效期" min-width="170">
        <template #default="{ row: item }">
          <div>{{ item.newCertNo || '-' }}</div>
          <div class="text-xs text-slate-400">{{ item.newValidUntil || '长期有效' }}</div>
        </template>
      </el-table-column>
      <el-table-column label="经办人" prop="operatorName" width="90"/>
      <el-table-column label="备注" min-width="120" prop="remark" show-overflow-tooltip/>
      <template #empty>
        <span class="text-sm text-slate-400">暂无换证记录</span>
      </template>
    </el-table>

    <template #footer>
      <el-button v-perm="'org:employee:add'" :loading="submitLoading" type="primary" @click="handleSubmit">
        确认换证
      </el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script lang="js" setup>
import {computed, reactive, ref, watch} from 'vue'
import {ElMessage} from 'element-plus'
import {getDictLabelByValue} from '@/lib/employeeDict'
import {getEmployeeQualificationRenewals, renewEmployeeQualification} from '@/api/system'

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null},
  certTypeOptions: {type: Array, default: () => []},
  certOrgOptions: {type: Array, default: () => []},
})
const emit = defineEmits(['update:modelValue', 'saved'])

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
})

const typeLabel = computed(() => getDictLabelByValue(props.certTypeOptions, props.row?.certType) || '资格证书')
const isExpired = computed(() => {
  const v = props.row?.validUntil
  if (!v) return false
  return String(v) < new Date().toLocaleDateString('sv-SE')
})

const formRef = ref(null)
const submitLoading = ref(false)
const historyLoading = ref(false)
const renewals = ref([])
const form = reactive({
  certNo: '',
  issueOrg: '',
  issueDate: '',
  validUntil: '',
  remark: '',
})

const loadHistory = async () => {
  if (!props.row?.id) {
    renewals.value = []
    return
  }
  historyLoading.value = true
  try {
    const res = await getEmployeeQualificationRenewals(props.row.id)
    renewals.value = res && res.code === 200 ? (res.data || []) : []
  } catch (error) {
    console.error('加载换证记录失败', error)
    renewals.value = []
  } finally {
    historyLoading.value = false
  }
}

watch(visible, (v) => {
  if (!v || !props.row) return
  form.certNo = props.row.certNo || ''
  form.issueOrg = props.row.issueOrg || ''
  form.issueDate = props.row.issueDate || ''
  form.validUntil = props.row.validUntil || ''
  form.remark = ''
  loadHistory()
})

const handleClosed = () => {
  renewals.value = []
}

const handleSubmit = async () => {
  if (!String(form.certNo || '').trim()) {
    ElMessage.warning('请输入新证书编号')
    return
  }
  submitLoading.value = true
  try {
    const res = await renewEmployeeQualification({
      qualificationId: props.row.id,
      certNo: form.certNo.trim(),
      issueOrg: form.issueOrg || null,
      issueDate: form.issueDate || null,
      validUntil: form.validUntil || null,
      remark: form.remark || null,
    })
    if (res && res.code === 200) {
      ElMessage.success('换证登记成功')
      emit('saved')
      visible.value = false
    }
  } catch (error) {
    console.error('换证登记失败', error)
  } finally {
    submitLoading.value = false
  }
}
</script>