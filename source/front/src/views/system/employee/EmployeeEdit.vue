<template>
  <!-- 新增/编辑对话框（后端新增与修改共用同一套岗位+证书落库口径，row 为空走新增） -->
  <el-dialog
      v-model="visible"
      :title="dialogTitle"
      width="980px"
      :destroy-on-close="true"
      @close="visible = false"
  >
    <el-form
        ref="formRef"
        :model="formData"
        :rules="rules"
        label-width="100px"
    >
      <div class="grid grid-cols-2 gap-4">
        <el-form-item label="工号" prop="empCode">
          <el-input v-model="formData.empCode" disabled placeholder="工号由系统自动生成"/>
        </el-form-item>
        <el-form-item label="员工姓名" prop="empName">
          <el-input v-model="formData.empName" placeholder="请输入员工姓名"/>
        </el-form-item>
      </div>
      <div class="grid grid-cols-2 gap-4">
        <el-form-item label="员工类型" prop="empType">
          <el-select v-model="formData.empType" class="w-full" clearable placeholder="请选择员工类型"
                     @change="handleEmpTypeChange">
            <el-option
                v-for="item in empTypeOptions"
                :key="item.dictValue"
                :label="item.dictLabel"
                :value="item.dictValue"
            />
          </el-select>
        </el-form-item>
        </div>
      <div class="grid grid-cols-2 gap-4">
        <el-form-item label="职称" prop="title">
          <el-select v-model="formData.title" class="w-full" clearable filterable placeholder="请选择职称">
            <el-option
                v-for="item in titleCandidates"
                :key="item.dictValue"
                :label="item.dictLabel"
                :value="item.dictValue"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="学历" prop="education">
          <el-select v-model="formData.education" class="w-full" clearable placeholder="请选择学历">
            <el-option
                v-for="item in educationOptions"
                :key="item.dictValue"
                :label="item.dictLabel"
                :value="item.dictValue"
            />
          </el-select>
        </el-form-item>
      </div>
      <div class="grid grid-cols-2 gap-4">
        <el-form-item label="身份证号" prop="idCard">
          <el-input v-model="formData.idCard" maxlength="18" placeholder="必填，18 位"/>
        </el-form-item>
        <el-form-item label="联系电话" prop="phone">
          <el-input v-model="formData.phone" placeholder="请输入联系电话"/>
        </el-form-item>
      </div>
      <div class="grid grid-cols-2 gap-4">
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="formData.email" placeholder="请输入邮箱"/>
        </el-form-item>
        <el-form-item label="入职日期" prop="entryDate">
          <el-date-picker
              v-model="formData.hireDate"
              class="w-full"
              placeholder="请选择入职日期"
              type="date"
              value-format="YYYY-MM-DD"
          />
        </el-form-item>
      </div>
      <div class="grid grid-cols-2 gap-4">
        <el-form-item label="账号状态" prop="status">
          <el-radio-group v-model="formData.status" :disabled="formData.employmentStatus !== 1">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="任职状态">
          <el-tag :type="employmentTagType" size="small">{{ employmentStatusText }}</el-tag>
          <span v-if="formData.employmentStatus !== 1" class="ml-2 text-xs text-slate-400">
            {{ formData.leaveDate || '' }} {{ formData.leaveReason || '' }}
          </span>
        </el-form-item>
      </div>
      <!-- 工作归属：病区（护理）与医疗组（医疗）是与「科室」正交的维度，不替代岗位授权 -->
      <div class="grid grid-cols-2 gap-4">
        <el-form-item label="病区" prop="wardId">
          <el-select v-model="formData.wardId" clearable data-testid="emp-ward" filterable
                     placeholder="护理人员按病区归属" @change="handleWardChange">
            <el-option v-for="w in wardOptions" :key="w.wardId" :label="w.wardName" :value="w.wardId"/>
          </el-select>
        </el-form-item>
        <el-form-item label="医疗组" prop="groupId">
          <el-select v-model="formData.groupId" :loading="groupLoading" clearable data-testid="emp-group" filterable
                     placeholder="医生填写；候选随所选病区的科室收敛">
            <el-option v-for="g in groupOptions" :key="g.id" :label="g.groupName" :value="g.id"/>
          </el-select>
        </el-form-item>
      </div>
      <!-- 资格证书：内嵌表格行内编辑。已保存的行点删除即单条删；新增与改过的行在点「确定」时一次批量提交（不逐条调接口） -->
      <el-form-item label-width="0">
        <div class="w-full">
          <div class="mb-2 flex items-center gap-1.5">
            <span class="h-3.5 w-1 rounded bg-blue-500"></span>
            <span class="text-sm font-semibold text-slate-700">资格证书</span>
            <span v-if="!formData.id"
                  class="ml-2 text-xs text-gray-400">新增员工请先保存，保存后即可登记资格证书</span>
          </div>
          <div v-if="formData.id && (certWarnSummary.expired > 0 || certWarnSummary.soon > 0)" class="mb-2">
            <el-alert :closable="false" show-icon type="warning">
              <template #title>
                <span v-if="certWarnSummary.expired > 0">{{ certWarnSummary.expired }} 本证书已到期</span>
                <span v-if="certWarnSummary.expired > 0 && certWarnSummary.soon > 0">，</span>
                <span v-if="certWarnSummary.soon > 0">{{ certWarnSummary.soon }} 本 90 天内到期</span>
                <span class="ml-2 text-xs text-slate-500">请点对应行「换证」办理登记</span>
              </template>
            </el-alert>
          </div>
          <div v-if="formData.id" class="mb-2 flex items-center gap-3">
            <el-button v-perm="'org:employee:add'" :icon="Plus" plain size="small" @click="addCertRow()">
              新增证书
            </el-button>
            <span v-if="certRows.length > 0" class="text-sm text-slate-500">共 {{ certRows.length }} 本证书</span>
          </div>
          <el-table v-if="formData.id" :data="certRows" border max-height="260" size="small">
            <el-table-column width="170">
              <template #header><span class="text-red-500">*</span> 证书类型</template>
              <template #default="{ row }">
                <el-select v-model="row.certType" :fit-input-width="false" class="w-full" filterable placeholder="请选择证书类型">
                  <el-option
                      v-for="item in certTypeOptions"
                      :key="item.dictValue"
                      :label="item.dictLabel"
                      :value="item.dictValue"
                  />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column width="220">
              <template #header><span class="text-red-500">*</span> 证书编号</template>
              <template #default="{ row }">
                <el-input v-model="row.certNo" maxlength="64" placeholder="请输入证书编号"/>
              </template>
            </el-table-column>
            <el-table-column width="150">
              <template #header>发证日期</template>
              <template #default="{ row }">
                <el-date-picker
                    v-model="row.issueDate"
                    class="!w-full"
                    placeholder="发证日期"
                    type="date"
                    value-format="YYYY-MM-DD"
                />
              </template>
            </el-table-column>
            <el-table-column width="150">
              <template #header>有效期至</template>
              <template #default="{ row }">
                <div class="flex flex-col gap-1">
                  <el-date-picker
                      v-model="row.validUntil"
                      class="!w-full"
                      placeholder="长期有效"
                      type="date"
                      value-format="YYYY-MM-DD"
                  />
                  <el-tag v-if="!row.__new && certExpiry(row)" :type="certExpiry(row).type" size="small">
                    {{ certExpiry(row).label }}
                  </el-tag>
                </div>
              </template>
            </el-table-column>
            <el-table-column width="150">
              <template #header>发证机关</template>
              <template #default="{ row }">
                <el-select v-model="row.issueOrg" class="w-full" clearable filterable placeholder="请选择发证机关">
                  <el-option
                      v-for="item in certOrgOptions"
                      :key="item.dictValue"
                      :label="item.dictLabel"
                      :value="item.dictValue"
                  />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column align="center" label="操作" min-width="120">
              <template #default="{ row, $index }">
                <el-button :icon="Delete" v-if="row.__new" v-perm="'org:employee:delete'" link type="danger"
                           @click="certRows.splice($index, 1)">删除
                </el-button>
                <template v-else>
                  <el-button link v-perm="'org:employee:add'" type="primary" @click="openRenew(row)">换证</el-button>
                  <el-button :icon="Delete" v-perm="'org:employee:delete'" link type="danger"
                             @click="handleDeleteCert(row)">删除
                  </el-button>
                </template>
              </template>
            </el-table-column>
            <template #empty>
              <span class="text-sm text-slate-400">还没有登记证书，请点上方「新增证书」</span>
            </template>
          </el-table>
        </div>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button v-perm="'org:employee:add'" :loading="submitLoading" type="primary" @click="handleSubmit">
        确定
      </el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
  <EmployeeQualificationRenew
      v-model="renewVisible"
      :row="renewRow"
      :cert-type-options="certTypeOptions"
      :cert-org-options="certOrgOptions"
      @saved="loadCertRows(formData.id)"
  />
</template>

<script lang="js" setup>
import {computed, reactive, ref, watch} from 'vue'
import {ElMessage, ElMessageBox} from 'element-plus'
import {Plus, Delete} from '@element-plus/icons-vue'
import {
    filterTitleOptions,
    getDictLabelByValue,
    isTitleAllowedForEmpType
} from '@/lib/employeeDict'
import {
  createEmployee,
  deleteEmployeeQualification,
  getEmployeeDetail,
  getEmployeeQualificationList,
  getMedGroupSelectList,
  getWardSelectList,
  updateEmployee,
  upsertEmployeeQualificationBatch
} from '@/api/system'
import {loadDictDataMap} from '@/lib/dict-cache'
import {isIdCardBirthDateLegal, isIdCardFormatLegal} from '@/lib/patientGender'
import EmployeeQualificationRenew from './EmployeeQualificationRenew.vue'

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  // 编辑传入当前行；为空表示新增
  row: {type: Object, default: null},
  // 员工类型/职称/学历字典：列表列也要翻译这些码值，由页面加载一次下传，表单不再自己拉一遍
  empTypeOptions: {type: Array, default: () => []},
  titleOptions: {type: Array, default: () => []},
  educationOptions: {type: Array, default: () => []},
})
const emit = defineEmits(['update:modelValue', 'saved'])

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
})

const dialogTitle = computed(() => (props.row ? '编辑员工' : '新增员工'))

// 任职状态是员工档案的事实，不在本表单改：离职/退休走独立「办理离职」流程
const employmentStatusText = computed(() => ({1: '在职', 2: '离职', 3: '退休'}[formData.employmentStatus] || '在职'))
const employmentTagType = computed(() => (formData.employmentStatus === 2 ? 'danger' : (formData.employmentStatus === 3 ? 'warning' : 'success')))

// 只有本表单用的参照数据（病区、医疗组、证书两张字典）随表单在弹框打开时拉一次
// 病区（护理人员填）与医疗组（医生填）：与科室是两个正交维度，护士挂病区、医生挂科室+医疗组
const wardOptions = ref([])
const groupOptions = ref([])
// 医疗组全量：未选病区时的候选（选了病区就按病区所属科室重取，见 handleWardChange）
let allGroupOptions = []
const groupLoading = ref(false)
const certTypeOptions = ref([])  // 资格证书类型
const certOrgOptions = ref([])   // 证书发证机关
let refLoaded = false

const loadRefs = async () => {
  if (refLoaded) return
  refLoaded = true
  try {
    const [wardRes, groupRes] = await Promise.all([getWardSelectList(), getMedGroupSelectList()])
    // 下拉失败不阻断员工表单：病区/医疗组是可选归属，取不到就是空列表
    if (wardRes && wardRes.code === 200) wardOptions.value = wardRes.data || []
    if (groupRes && groupRes.code === 200) {
      allGroupOptions = groupRes.data || []
      groupOptions.value = allGroupOptions
    }
    const map = await loadDictDataMap('his_emp_cert_type,his_emp_cert_org')
    certTypeOptions.value = map['his_emp_cert_type'] || []
    certOrgOptions.value = map['his_emp_cert_org'] || []
  } catch (error) {
    refLoaded = false
    console.error('加载员工表单参照数据失败', error)
  }
}

/** 病区所属科室：医疗组按科室挂，选病区后候选只剩该科室的组 */
const wardDeptIdOf = (wardId) => {
  const ward = wardOptions.value.find(item => String(item.wardId) === String(wardId))
  return ward ? ward.deptId : null
}

/**
 * 病区变了 → 医疗组候选跟着变（按该病区所属科室重取），
 * 原医疗组不在新候选里就清空：留着会落出「骨科病区 + 心内科主诊组」这种跨科归属。
 */
const syncGroupOptions = async (wardId) => {
  const deptId = wardDeptIdOf(wardId)
  if (!deptId) {
    groupOptions.value = allGroupOptions
    return
  }
  groupLoading.value = true
  try {
    const res = await getMedGroupSelectList(deptId)
    groupOptions.value = res && res.code === 200 ? (res.data || []) : []
  } catch (error) {
    console.error('按病区加载医疗组失败', error)
    groupOptions.value = []
  } finally {
    groupLoading.value = false
  }
}

const handleWardChange = async (wardId) => {
  const keepGroupId = formData.groupId
  await syncGroupOptions(wardId)
  const stillValid = groupOptions.value.some(item => String(item.id) === String(keepGroupId))
  if (keepGroupId && !stillValid) {
    formData.groupId = null
    ElMessage.info('医疗组已按所选病区的科室重取，原医疗组不属于该科室，已清空')
  }
}

/** 员工类型变了 → 当前职称若不属于该类型系列，清掉让人重选（不静默留一个跨度组合） */
const handleEmpTypeChange = (empType) => {
  if (formData.title && !isTitleAllowedForEmpType(empType, formData.title)) {
    formData.title = ''
    ElMessage.info('职称与所选员工类型不匹配，已清空，请重新选择')
  }
}

// 资格证书（编辑弹框内的内嵌表格，随编辑弹框打开而加载）：行内编辑，不再走嵌套弹框
const certRows = ref([])
// 加载时的原始快照：提交时与行内容比对，只把真正改过的行发给后端
const certSnapshot = ref([])
const renewVisible = ref(false)
const renewRow = ref(null)
const openRenew = (row) => {
  renewRow.value = {...row}
  renewVisible.value = true
}
const certWarnSummary = computed(() => {
  const today = new Date().toLocaleDateString('sv-SE')
  let expired = 0
  let soon = 0
  certRows.value.forEach((row) => {
    if (row.__new || !row.validUntil) return
    if (String(row.validUntil) < today) {
      expired++
    } else {
      const days = Math.ceil((new Date(row.validUntil) - new Date(today)) / 86400000)
      if (days <= 90) soon++
    }
  })
  return {expired, soon}
})

const submitLoading = ref(false)
const formRef = ref(null)
const formData = reactive({
  id: null,
  empCode: '',
  empName: '',
  empType: null,
  hireDate: '',
  title: '',
  education: '',
  idCard: '',
  phone: '',
  email: '',
  status: 1,
  employmentStatus: 1,
  leaveDate: '',
  leaveReason: '',
  wardId: null,
  groupId: null,
})

// 职称候选按员工类型收敛：医生看不到护师，护士看不到医师。
// 码值分组与口径说明在 lib/employeeDict.js（与后端写入校验同源）
const titleCandidates = computed(() => filterTitleOptions(formData.empType, props.titleOptions))

const rules = {
  empType: [
    {required: true, message: '请选择员工类型', trigger: 'change'},
  ],
  empName: [
    {required: true, message: '请输入员工姓名', trigger: 'blur'},
  ],
  phone: [
    {pattern: /^1[3-9]\d{9}$/, message: '请输入正确的手机号', trigger: 'blur'},
  ],
  idCard: [
    // 必填：身份证号是员工档案的唯一身份锚点（证书、医保医师备案、DRG 主诊都靠它核对人）
    {required: true, message: '请输入身份证号', trigger: 'blur'},
    // 只验格式 + 出生日期，不验校验位 —— 存量档案里编的号校验位多不成立，
    // 验校验位会让老员工连改个电话都存不了。口径与 lib/patientGender 一致
    {
      validator: (_rule, value, callback) => {
        const v = (value || '').trim()
        if (!v) return callback(new Error('请输入身份证号'))
        if (!isIdCardFormatLegal(v)) return callback(new Error('请输入 18 位身份证号（末位可为 X）'))
        if (!isIdCardBirthDateLegal(v)) return callback(new Error('身份证号中的出生日期不存在'))
        callback()
      },
      trigger: 'blur',
    },
  ],
  // 职称必须与员工类型同系列：下拉候选已经收敛，这里兜「存量档案 + 手工回填字典码」两路
  title: [
    {
      validator: (_rule, value, callback) => {
        if (value && !isTitleAllowedForEmpType(formData.empType, value)) {
          return callback(new Error('该职称不属于所选员工类型的专业系列'))
        }
        callback()
      },
      trigger: 'change',
    },
  ],
}

const resetForm = () => {
  formData.id = null
  formData.empCode = ''
  formData.empName = ''
  formData.empType = null
  formData.hireDate = ''
  formData.title = ''
  formData.education = ''
  formData.idCard = ''
  formData.phone = ''
  formData.email = ''
  formData.status = 1
  formData.employmentStatus = 1
  formData.leaveDate = ''
  formData.leaveReason = ''
  formData.wardId = null
  formData.groupId = null
  certRows.value = []
}

watch(visible, async (open) => {
  if (!open) return
  resetForm()
  groupOptions.value = allGroupOptions
  await loadRefs()
  if (!props.row) {
    groupOptions.value = allGroupOptions
    return
  }
  try {
    const res = await getEmployeeDetail(props.row.id)
    if (res.code === 200 && res.data) {
      const data = res.data
      // 只回填表单字段：deptIds / deptName / roleCodes 是后端从岗位派生的只读值，
      // 跟着提交回去就等于前端反过来定义授权（改造前正是这样配的，两边会打架）
      formData.id = data.id
      formData.empCode = data.empCode || ''
      formData.empName = data.empName || ''
      formData.empType = data.empType ?? null
      formData.hireDate = data.hireDate || ''
      formData.title = data.title || ''
      formData.education = data.education || ''
      // 详情接口不脱敏（列表接口才脱敏），所以这里是明文，原样回写不会把 **** 存进库
      formData.idCard = data.idCard || ''
      formData.phone = data.phone || ''
      formData.email = data.email || ''
      formData.status = data.status ?? 1
      formData.employmentStatus = data.employmentStatus ?? 1
      formData.leaveDate = data.leaveDate || ''
      formData.leaveReason = data.leaveReason || ''
      formData.wardId = data.wardId || null
      formData.groupId = data.groupId || null
      // 回填后按已挂病区的科室重取医疗组候选，否则 el-select 只有裸 id、看不到组名
      await syncGroupOptions(formData.wardId)
      loadCertRows(data.id)
    }
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{

  }
})

const handleSubmit = async () => {
  if (!formRef.value) return

  try {
    await formRef.value.validate()
  } catch {
    return
  }

  // 证书必填只在这里拦（行内没有保存按钮，校验时机=点确定）
  if (formData.id) {
    const certError = checkCerts()
    if (certError) {
      ElMessage.warning(certError)
      return
    }
  }

  submitLoading.value = true
  try {
    // 岗位与签名笔迹分别走独立弹框保存；本表单只提交档案基本信息与证书
    const submitData = {...formData, idCard: (formData.idCard || '').trim()}
    // 兜一层：职称与员工类型不同系列就不让提交（下拉候选已收敛，这里防「改类型时旧值没清掉」）
    if (submitData.title && !isTitleAllowedForEmpType(submitData.empType, submitData.title)) {
      ElMessage.warning('职称与所选员工类型不匹配，请重新选择职称')
      return
    }

    let res
    if (formData.id) {
      res = await updateEmployee(submitData)
      if (res.code === 200) {
        // 员工改成功后证书统一落库：草稿行新增、改过的更新，没动的不发
        await flushCertRows()
      }
    } else {
      res = await createEmployee(submitData)
      // 新建医生（empType=1）后端已随建号自动生成签名密钥对：提示去办 CA 申请
      if (res.code === 200 && formData.empType === 1) {
        await ElMessageBox.alert(
            '系统已为该医生自动生成签名密钥对（初始签名PIN：123456，请转告本人）。' +
            '初始口令不能用于电子签名，本人首次签名时会被要求先改成自己的签名 PIN。' +
            '请到「组织与资源 → 签名证书」找到状态为「待CA签发」的证书，详情里复制公钥，' +
            '到 CA 认证平台提交证书申请，审核发证后把证书回填到这里生效。',
            '已自动生成签名密钥对',
            {confirmButtonText: '知道了'}
        ).catch(() => {
        })
      }
    }

    if (res.code === 200) {
      ElMessage.success(formData.id ? '修改成功' : '新增成功')
      visible.value = false
      emit('saved')
    } 
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    submitLoading.value = false
  }
}

// ===== 资格证书：独立内嵌资源，编辑弹框里即时增删改（不像岗位那样随主表单整体提交） =====
const loadCertRows = async (employeeId) => {
  try {
    const res = await getEmployeeQualificationList({employeeId})
    if (res.code === 200) {
      certRows.value = res.data || []
      certSnapshot.value = (res.data || []).map((row) => ({...row}))
    }
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
}

// 到期状态按 validUntil 现算（库里不存冗余状态列）：NULL=长期有效，过期红标，90 天内黄标
const certExpiry = (row) => {
  if (!row.validUntil) return {label: '长期有效', type: 'info'}
  const today = new Date().toLocaleDateString('sv-SE') // 固定输出 YYYY-MM-DD
  if (String(row.validUntil) < today) return {label: '已到期', type: 'danger'}
  const days = Math.ceil((new Date(row.validUntil) - new Date(today)) / 86400000)
  if (days <= 90) return {label: `${days}天后到期`, type: 'warning'}
  return null
}

// 行内新增：往表头插一条草稿行（__new），随主表单「确定」统一提交，所以操作列只有删除
const addCertRow = () => {
  certRows.value.unshift({
    id: null, certType: '', certNo: '', issueOrg: '', issueDate: '', validUntil: '', remark: '', __new: true,
  })
}

// 编辑弹框只对已保存员工开放（新增流程无 employeeId，证书表隐藏），
// 提交前逐条拦必填：证书类型/证书编号
const checkCerts = () => {
  for (let i = 0; i < certRows.value.length; i++) {
    const row = certRows.value[i]
    if (!row.certType) return `第 ${i + 1} 条证书：请选择证书类型`
    if (!String(row.certNo || '').trim()) return `第 ${i + 1} 条证书：请输入证书编号`
  }
  return null
}

// 统一落库：草稿行新增、字段变过的行更新（与加载时快照比），没动的不发请求。
// dirty 一次交给后端批量接口：逐条调单本证书接口时，第 N 条失败前 N-1 条已各自提交，
// 「存了一半的证书」既回滚不掉也说不清该重试哪几条。
const flushCertRows = async () => {
  const dirty = certRows.value.filter((row) => {
    if (row.__new) return true
    const orig = certSnapshot.value.find((o) => String(o.id) === String(row.id))
    if (!orig) return true
    return ['certType', 'certNo', 'issueOrg', 'issueDate', 'validUntil', 'remark'].some((k) => (orig[k] || '') !== (row[k] || ''))
  })
  if (!dirty.length) return
  const res = await upsertEmployeeQualificationBatch({
    employeeId: formData.id,
    items: dirty.map((row) => ({
      id: row.id || undefined,
      employeeId: formData.id,
      certType: row.certType,
      certNo: row.certNo,
      issueOrg: row.issueOrg || null,
      issueDate: row.issueDate || null,
      validUntil: row.validUntil || null,
      remark: row.remark || null,
    })),
  })
  if (res.code !== 200) throw new Error(res.message || '证书保存失败')
}

const handleDeleteCert = async (row) => {
  try {
    await ElMessageBox.confirm(
        `确定删除「${getDictLabelByValue(certTypeOptions.value, row.certType)} ${row.certNo}」吗？`, '删除确认',
        {type: 'warning'},
    )
    const res = await deleteEmployeeQualification(row.id)
    if (res.code === 200) {
      ElMessage.success('删除成功')
      loadCertRows(formData.id)
    } 
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
}
</script>
