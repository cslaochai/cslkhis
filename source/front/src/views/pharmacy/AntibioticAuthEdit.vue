<template>
  <el-dialog v-model="visible" :title="authForm.id ? '修改授权' : '授予抗菌药物处方权'" width="600px">
    <el-form :model="authForm" label-width="130px">
      <el-form-item label="医师" required>
        <div data-testid="auth-doctor-select" style="width: 100%">
          <el-select
            v-model="authForm.doctorId"
            filterable
            remote
            :remote-method="searchDoctors"
            :loading="doctorLoading"
            :disabled="!!authForm.id"
            placeholder="输入姓名搜索（在职医师）"
            style="width: 100%">
            <el-option v-for="d in doctorOptions" :key="d.id" :label="doctorLabel(d)" :value="d.id" />
          </el-select>
        </div>
      </el-form-item>
      <el-form-item label="授权级别" required>
        <div data-testid="auth-level-select" style="width: 100%">
          <el-select v-model="authForm.authLevel" :disabled="!!authForm.id" style="width: 100%">
            <el-option v-for="code in [1, 2, 3]" :key="code" :label="ANTIBIOTIC_LEVEL[code]" :value="code" />
          </el-select>
        </div>
        <div class="form-tip">授权上限：医士不授，医师 1 级，主治 2 级，副主任/主任医师 3 级</div>
        <div v-if="authForm.id" class="form-tip">换级别请另立一条授权记录</div>
      </el-form-item>
      <el-form-item label="授权依据">
        <el-input v-model="authForm.authBasis" placeholder="如：高级专业技术职务任职资格，经抗菌药物培训考核合格" />
      </el-form-item>
      <el-form-item label="授权日期" required>
        <div data-testid="auth-date" style="width: 100%">
          <el-date-picker
            v-model="authForm.authDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="授权日期"
            style="width: 100%" />
        </div>
      </el-form-item>
      <el-form-item label="有效期至" required>
        <div data-testid="auth-expire" style="width: 100%">
          <el-date-picker
            v-model="authForm.expireDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="有效期至"
            style="width: 100%" />
        </div>
      </el-form-item>
      <el-form-item label="状态" required>
        <el-radio-group v-model="authForm.status">
          <el-radio :value="1">有效</el-radio>
          <el-radio :value="3">取消</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item v-if="authForm.status === 3" label="取消原因" required>
        <el-input v-model="authForm.revokeReason" type="textarea" :rows="2" maxlength="500" placeholder="如：考核不合格 / 连续超常处方" />
      </el-form-item>
      <el-form-item label="授权人 / 部门">
        <div class="inline-pair">
          <el-input v-model="authForm.authorizer" disabled placeholder="授权人" />
          <el-input v-model="authForm.authorizeOrg" disabled placeholder="授权部门" />
        </div>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button type="primary" :loading="saving" data-testid="btn-save-auth" @click="saveAuth">保存</el-button>
      <el-button @click="visible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 授予/修改抗菌药物处方权（新增+修改合并：row 为空=授予，row.id 存在=修改）
 * 逻辑自 AntibioticAuthView.vue 原样搬入，接口与权限码未变。
 */
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { ANTIBIOTIC_LEVEL } from '@/lib/antibiotic'
import { getTitleLabel } from '@/lib/scheduleTitle'
import { upsertAntibioticAuth } from '@/api/antibiotic'
import { getEmployeeList, getUserInfo } from '@/api/system'
import { STAFF_TYPE_DOCTOR } from '@/lib/staffLabel'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  row: { type: Object, default: null },
  // 职称字典（sys_hospital_title），主页面加载一次下传：下拉里不能再露 101 这种码值
  titleMap: { type: Object, default: () => ({}) }
})
const emit = defineEmits(['update:modelValue', 'saved'])

const visible = computed({ get: () => props.modelValue, set: (v) => emit('update:modelValue', v) })

const saving = ref(false)
const doctorOptions = ref([])
const doctorLoading = ref(false)
const authForm = reactive({
  id: null, doctorId: null, authLevel: 1, authBasis: '', authDate: '', expireDate: '',
  status: 1, authorizer: '', authorizeOrg: '', revokeReason: ''
})

/** 下拉文案：姓名 · 科室 · 职称（职称走字典翻译，禁止直接拼 101/201 这种码值） */
const doctorLabel = (d) => [d.doctorName, d.deptName, getTitleLabel(props.titleMap, d.title)].filter(Boolean).join(' · ');

async function searchDoctors(keyword) {
  doctorLoading.value = true
  try {
    const res = await getEmployeeList({staffType: STAFF_TYPE_DOCTOR, status: 1, empName: keyword || ''})
    doctorOptions.value = (res?.data || []).map(e => ({
      id: e.id, doctorName: e.empName, deptName: e.deptName, title: e.title
    }))
  } finally {
    doctorLoading.value = false
  }
}

function defaultDates() {
  const d = (x) => `${x.getFullYear()}-${String(x.getMonth() + 1).padStart(2, '0')}-${String(x.getDate()).padStart(2, '0')}`
  const now = new Date()
  return [d(now), d(new Date(now.getFullYear() + 1, now.getMonth(), now.getDate()))]
}

/** 授权人 = 签发人本人：先读本地缓存，缺了直接问后端，不能让这个格子空着或让人手填 */
async function fillIssuer() {
  if (authForm.authorizer && authForm.authorizeOrg) return
  let realName = localStorage.getItem('realName') || ''
  let deptName = localStorage.getItem('deptName') || ''
  if (!realName || !deptName) {
    try {
      const res = await getUserInfo()
      realName = realName || res?.data?.realName || ''
      deptName = deptName || res?.data?.deptName || ''
    } catch (e)  /* 后端也取不到就留空——后端 upsert 会按当前登录人补写，不阻断授权 */{
      console.error('读取当前登录人失败', e)
    }
  }
  authForm.authorizer = realName
  authForm.authorizeOrg = deptName
}

watch(visible, async (open) => {
  if (!open) return
  const row = props.row
  const [d1, d2] = defaultDates()
  if (row && row.id) {
    Object.assign(authForm, {
      id: row.id, doctorId: row.doctorId, authLevel: row.authLevel, authBasis: row.authBasis || '',
      authDate: row.authDate, expireDate: row.expireDate, status: row.status || 1,
      authorizer: row.authorizer || '', authorizeOrg: row.authorizeOrg || '', revokeReason: row.revokeReason || ''
    })
    doctorOptions.value = [{ id: row.doctorId, doctorName: row.doctorName, deptName: row.deptName, title: row.title }]
  } else {
    // 授权人 = 签发人本人（能进这个弹框的只有医务部经办人），部门取当前岗位科室，两格都只读
    Object.assign(authForm, {
      id: null, doctorId: null, authLevel: 1, authBasis: '', authDate: d1, expireDate: d2,
      status: 1, authorizer: '', authorizeOrg: '', revokeReason: ''
    })
    await fillIssuer()
  }
})

async function saveAuth() {
  if (!authForm.doctorId) { ElMessage.warning('请选择医师'); return }
  if (authForm.status === 3 && !authForm.revokeReason.trim()) { ElMessage.warning('取消必须填写原因'); return }
  saving.value = true
  try {
    await upsertAntibioticAuth({ ...authForm })
    ElMessage.success('已保存')
    visible.value = false
    emit('saved')
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.form-tip {
  color: #909399;
  font-size: 12px;
  line-height: 1.6;
  margin-bottom: 10px;
}
.inline-pair {
  display: flex;
  gap: 8px;
  width: 100%;
}
</style>
