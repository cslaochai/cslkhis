<template>
  <el-dialog v-model="visible" title="发起临时授权申请" width="560px">
    <el-form ref="formRef" :model="formData" :rules="rules" label-width="96px">
      <el-form-item label="被授权员工" prop="employeeId">
        <el-select
            v-model="formData.employeeId"
            :fit-input-width="false"
            filterable
            placeholder="输入姓名搜索（只列本科室在职人员）"
            remote
            :remote-method="searchEmployees"
            :loading="employeeLoading"
            style="width: 100%"
            @change="handleEmployeeChange"
            @focus="searchEmployees('')"
        >
          <el-option
              v-for="emp in employees"
              :key="emp.id"
              :label="emp.empName + '（' + (emp.deptName || '未设科室') + '）'"
              :value="emp.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="授权科室" prop="deptId">
        <DeptTreeSelect v-model="formData.deptId" mode="LEAF" placeholder="授权岗位落在哪个科室" width="100%"/>
      </el-form-item>
      <el-form-item label="授权角色" prop="roleId">
        <el-select v-model="formData.roleId" filterable placeholder="请选择角色" style="width: 100%">
          <el-option
              v-for="role in roles"
              :key="role.id"
              :label="role.roleName + (role.staffType ? '（' + staffTypeLabel(role.staffType) + '）' : '')"
              :value="role.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="生效日期" prop="validFrom">
        <el-date-picker
            v-model="formData.validFrom"
            placeholder="开始日期"
            style="width: 100%"
            type="date"
            value-format="YYYY-MM-DD"
        />
      </el-form-item>
      <el-form-item label="失效日期" prop="validUntil">
        <el-date-picker
            v-model="formData.validUntil"
            placeholder="最后一天（含当日，到期自动回收）"
            style="width: 100%"
            type="date"
            value-format="YYYY-MM-DD"
        />
      </el-form-item>
      <el-form-item label="申请理由" prop="reason">
        <el-input
            v-model="formData.reason"
            :rows="3"
            maxlength="500"
            placeholder="写清顶班/代管的时间段与原因，审批人据此判断"
            show-word-limit
            type="textarea"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button v-perm="'system:permApply:add'" :loading="submitLoading" type="primary" @click="handleSubmit">
        提交审批
      </el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script lang="js" setup>
import {computed, reactive, ref, watch} from 'vue'
import {ElMessage} from 'element-plus'
import {getPermApplyEmployeeList, submitPermApply} from '@/api/permApply'
import {getRoleList} from '@/api/system'
import DeptTreeSelect from '@/components/his/DeptTreeSelect.vue'

const props = defineProps({
  modelValue: {type: Boolean, default: false},
})
const emit = defineEmits(['update:modelValue', 'saved'])

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
})

const formRef = ref(null)
const submitLoading = ref(false)
const employeeLoading = ref(false)
const employees = ref([])
const roles = ref([])

const formData = reactive({
  employeeId: null,
  deptId: null,
  roleId: null,
  validFrom: null,
  validUntil: null,
  reason: '',
})

const rules = {
  employeeId: [{required: true, message: '请选择被授权员工', trigger: 'change'}],
  deptId: [{required: true, message: '请选择授权科室', trigger: 'change'}],
  roleId: [{required: true, message: '请选择授权角色', trigger: 'change'}],
  validFrom: [{required: true, message: '请选择生效日期', trigger: 'change'}],
  validUntil: [{required: true, message: '请选择失效日期', trigger: 'change'}],
  reason: [{required: true, message: '请填写申请理由', trigger: 'blur'}],
}

const STAFF_TYPE = {1: '医生', 2: '护理', 3: '医技', 4: '药学', 5: '收费', 6: '行政'}
const staffTypeLabel = (v) => STAFF_TYPE[v] || ''

const searchEmployees = async (keyword) => {
  employeeLoading.value = true
  try {
    const res = await getPermApplyEmployeeList(keyword || '')
    if (res.code === 200) {
      employees.value = res.data || []
    }
  } catch (error) {
    console.error('加载员工候选失败', error)
  } finally {
    employeeLoading.value = false
  }
}

const loadRoles = async () => {
  try {
    const res = await getRoleList({status: 1})
    if (res.code === 200) {
      roles.value = res.data || []
    }
  } catch (error) {
    console.error('加载角色失败', error)
  }
}

const handleEmployeeChange = (id) => {
  // 员工主科室带出来当默认授权科室：绝大多数申请就是「给他在本科室顶一个岗」
  const emp = employees.value.find(e => String(e.id) === String(id))
  if (emp && !formData.deptId) {
    formData.deptId = emp.deptId || null
  }
}

watch(visible, (open) => {
  if (!open) return
  formData.employeeId = null
  formData.deptId = null
  formData.roleId = null
  formData.validFrom = null
  formData.validUntil = null
  formData.reason = ''
  employees.value = []
  loadRoles()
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
    const res = await submitPermApply({...formData})
    if (res.code === 200) {
      ElMessage.success('已提交，等待信息科审批')
      visible.value = false
      emit('saved')
    }
  } catch (error) {
    console.error('提交权限申请失败', error)
  } finally {
    submitLoading.value = false
  }
}
</script>