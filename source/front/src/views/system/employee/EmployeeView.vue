<template>
  <div>
    <!-- 查询卡：条件多于 3~4 个走 query-grid 栅格（口径见 style.css，参照 TodayVisitsView） -->
    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <div class="query-grid-wrap">
        <el-form class="query-grid" label-width="70px">
          <el-form-item label="工号">
            <el-input v-model="searchForm.empCode" clearable placeholder="请输入工号" @keyup.enter="handleSearch"/>
          </el-form-item>
          <el-form-item label="姓名">
            <el-input v-model="searchForm.empName" clearable placeholder="请输入姓名" @keyup.enter="handleSearch"/>
          </el-form-item>
          <el-form-item label="科室">
            <DeptTreeSelect v-model="searchForm.deptId" mode="ORG" placeholder="全部科室"/>
          </el-form-item>
          <el-form-item label="员工类型">
            <el-select v-model="searchForm.empType" clearable placeholder="全部">
              <el-option
                  v-for="item in empTypeOptions"
                  :key="item.dictValue"
                  :label="item.dictLabel"
                  :value="item.dictValue"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="账号状态">
            <el-select v-model="searchForm.status" clearable placeholder="全部">
              <el-option :value="1" label="启用"/>
              <el-option :value="0" label="停用"/>
            </el-select>
          </el-form-item>
          <el-form-item label="任职状态">
            <el-select v-model="searchForm.employmentStatus" clearable placeholder="全部">
              <el-option :value="1" label="在职"/>
              <el-option :value="2" label="离职"/>
              <el-option :value="3" label="退休"/>
            </el-select>
          </el-form-item>
          <el-form-item label="职称">
            <el-select v-model="searchForm.title" clearable filterable placeholder="全部">
              <el-option
                  v-for="item in titleOptions"
                  :key="item.dictValue"
                  :label="item.dictLabel"
                  :value="item.dictValue"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="职位">
            <el-select v-model="searchForm.position" clearable filterable placeholder="全部">
              <el-option
                  v-for="item in positionOptions"
                  :key="item.dictValue"
                  :label="item.dictLabel"
                  :value="item.dictValue"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="学历">
            <el-select v-model="searchForm.education" clearable placeholder="全部">
              <el-option
                  v-for="item in educationOptions"
                  :key="item.dictValue"
                  :label="item.dictLabel"
                  :value="item.dictValue"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="联系电话">
            <el-input v-model="searchForm.phone" clearable placeholder="请输入电话" @keyup.enter="handleSearch"/>
          </el-form-item>
          <el-form-item class="is-daterange" label="入职日期">
            <el-date-picker
                v-model="hireDateRange"
                range-separator="至"
                start-placeholder="开始"
                end-placeholder="结束"
                type="daterange"
                value-format="YYYY-MM-DD"
            />
          </el-form-item>
        </el-form>
        <div class="query-grid-ops">
          <el-button v-perm="'org:employee:add'" :icon="Plus" type="primary" @click="handleAdd">新增员工</el-button>
          <el-button :icon="Search" type="primary" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </div>
      </div>
    </el-card>

    <!-- 表格区域 -->
    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="tableData" :max-height="tableMaxHeight" stripe>
        <el-table-column label="工号" prop="empCode" width="140"/>
        <el-table-column label="员工姓名" prop="empName" width="120"/>
        <!-- 列表接口已脱敏（前 4 后 4，中间打星），页面直接渲染，不要再自己打码一次 -->
        <el-table-column label="身份证号" prop="idCard" width="180">
          <template #default="{ row }">
            <span :class="row.idCard ? '' : 'text-slate-300'">{{ row.idCard || '' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="主科室" min-width="120" prop="deptName"/>
        <el-table-column label="员工类型" prop="empType" width="100">
          <template #default="{ row }">
            {{ getDictLabelByValue(empTypeOptions, row.empType) }}
          </template>
        </el-table-column>
        <el-table-column label="执业科室" min-width="500" prop="deptNames">
          <template #default="{ row }">
            {{ (row.deptNames && row.deptNames.length > 0) ? row.deptNames.join('、') : row.deptName }}
          </template>
        </el-table-column>
        <el-table-column label="职位" prop="position" width="120">
          <template #default="{ row }">
            {{ getDictLabelByValue(positionOptions, row.position) }}
          </template>
        </el-table-column>
        <el-table-column label="职称" prop="title" width="120">
          <template #default="{ row }">
            {{ getDictLabelByValue(titleOptions, row.title) }}
          </template>
        </el-table-column>
        <el-table-column label="学历" prop="education" width="80">
          <template #default="{ row }">
            {{ getDictLabelByValue(educationOptions, row.education) }}
          </template>
        </el-table-column>
        <el-table-column label="联系电话" prop="phone" width="140"/>
        <el-table-column label="邮箱" min-width="100" prop="email"/>
        <el-table-column label="入职日期" prop="hireDate" width="120"/>
        <el-table-column label="账号状态" prop="status" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="任职状态" prop="employmentStatus" width="110">
          <template #default="{ row }">
            <el-tag :type="row.employmentStatus === 2 ? 'danger' : (row.employmentStatus === 3 ? 'warning' : 'success')" size="small">
              {{ row.employmentStatusText || '在职' }}
            </el-tag>
            <span v-if="row.leaveDate" class="ml-1 text-xs text-slate-400">{{ row.leaveDate }}</span>
          </template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="320">
          <template #default="{ row }">
            <el-button :icon="Edit" link type="primary" @click="handleEdit(row)">编辑</el-button>
            <el-button :icon="EditPen" link type="primary" @click="handleSignImage(row)">签名笔迹</el-button>
            <!-- 低频动作收进「更多」，操作列只留编辑 / 签名笔迹 / 更多 / 删除 -->
            <el-dropdown trigger="click" @command="(cmd) => handleRowCommand(cmd, row)">
              <el-button :icon="MoreFilled" link type="primary" style="margin-left: 8px">
                更多<el-icon class="el-icon--right"><ArrowDown/></el-icon>
              </el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item :icon="Switch" command="post">岗位调配</el-dropdown-item>
                  <el-dropdown-item :icon="Postcard" command="cert">数字证书</el-dropdown-item>
                  <el-dropdown-item v-if="row.employmentStatus === 1" v-perm="'org:employee:add'" :icon="Right"
                                    command="leave" divided>
                    <span style="color: var(--el-color-danger)">办理离职</span>
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
            <el-button v-perm="'org:employee:delete'" :icon="Delete" link type="danger" @click="handleDelete(row)">
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div ref="footerRef" class="list-footer flex items-center justify-end">
        <el-pagination
            v-model:current-page="pagination.pageNum"
            v-model:page-size="pagination.pageSize"
            :page-sizes="PAGE_SIZES"
            :total="pagination.total"
            layout="total, sizes, prev, pager, next, jumper"
            @size-change="handleSizeChange"
            @current-change="handleCurrentChange"
        />
      </div>
    </el-card>

    <!-- 新增/编辑：基本信息 + 资格证书；岗位与签名笔迹分别走独立弹框 -->
    <EmployeeEdit
        v-model="dialogVisible"
        :education-options="educationOptions"
        :emp-type-options="empTypeOptions"
        :position-options="positionOptions"
        :row="dialogRow"
        :title-options="titleOptions"
        @saved="loadData"
    />

    <!-- 签名笔迹：独立维护手写签名图样（视觉落款，非 CA 证书） -->
    <EmployeeSignEdit v-model="signEditVisible" :row="signEditRow" @saved="loadData"/>

    <!-- 岗位调配：独立维护岗位（角色 × 科室） -->
    <EmployeePostEdit v-model="postEditVisible" :row="postEditRow" @saved="loadData"/>

    <!-- 数字证书：只读查看该员工的 CA 签名证书（取数与渲染都在 EmployeeSignDialog.vue） -->
    <EmployeeSignDialog v-model="signDialogVisible" :employee="signDialogRow"/>

    <!-- 办理离职/退休：停用账号 + 吊销签名证书 + 通知医务科备案（与停用账号分开） -->
    <EmployeeLeaveDialog v-model="leaveDialogVisible" :employee="leaveDialogRow" @saved="loadData"/>
  </div>
</template>

<script lang="js" setup>
import {onMounted, reactive, ref} from 'vue'
import {ElMessage, ElMessageBox} from 'element-plus'
import {
  ArrowDown,
  Delete,
  Edit,
  EditPen,
  MoreFilled,
  Plus,
  Postcard,
  Refresh,
  Right,
  Search,
  Switch
} from '@element-plus/icons-vue'
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination'
import {useTableMaxHeight} from '@/lib/useTableMaxHeight'
import EmployeeEdit from './EmployeeEdit.vue'
import EmployeeSignEdit from './EmployeeSignEdit.vue'
import EmployeePostEdit from './EmployeePostEdit.vue'
import EmployeeSignDialog from './EmployeeSignDialog.vue'
import EmployeeLeaveDialog from './EmployeeLeaveDialog.vue'
import {getDictLabelByValue} from '@/lib/employeeDict'
import {deleteEmployee, getEmployeeListPage} from '@/api/system'
import DeptTreeSelect from '@/components/his/DeptTreeSelect.vue'
import {DICT_TYPE, loadDictDataMap} from '@/lib/dict-cache'

const loading = ref(false)
const searchForm = reactive({
  empCode: '',
  empName: '',
  deptId: null,
  empType: null,
  status: null,
  // 默认只看在职：离职/退休的员工留在档案里可查，但不应混在日常名单第一屏
  employmentStatus: 1,
  title: '',
  position: '',
  education: '',
  phone: '',
})
const hireDateRange = ref([])
const tableData = ref([])
const pagination = ref({
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
  total: 0,
})

// 两卡式列表页：表格只设最大高度，超高内部滚动（口径参照 views/system/user/UserView.vue）
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight()

// 字典数据（列表列要翻译这些码值，由页面加载一次，编辑表单用 prop 接过去，不各拉一遍）
const empTypeOptions = ref([])  // 员工类型
const titleOptions = ref([])  // 职称
const positionOptions = ref([])  // 职位
const educationOptions = ref([]) // 学历

// 新增/编辑弹框状态已整体搬进 EmployeeEdit.vue，这里只控显隐与传行
const dialogVisible = ref(false)
const dialogRow = ref(null)

// 签名笔迹（手写图样）弹框
const signEditVisible = ref(false)
const signEditRow = ref(null)

// 岗位调配弹框
const postEditVisible = ref(false)
const postEditRow = ref(null)

// 数字证书（CA 证书只读）弹框
const signDialogVisible = ref(false)
const signDialogRow = ref(null)

// 办理离职/退休弹框
const leaveDialogVisible = ref(false)
const leaveDialogRow = ref(null)

onMounted(() => {
  loadData()
  loadDictData()
})

const loadDictData = async () => {
  try {
    // 职称/职位的候选值全部来自后端 sys_dict_data，页面只提交 dictValue（编码），
    // 中文文案一个字都不写死在前端 —— 字典改了下拉立刻跟着变，不用发版。
    const map = await loadDictDataMap([
      'emp_type', DICT_TYPE.SYS_HOSPITAL_TITLE, DICT_TYPE.HOSPITAL_POSITION, 'his_education',
    ].join(','))
    empTypeOptions.value = map['emp_type'] || []
    titleOptions.value = map[DICT_TYPE.SYS_HOSPITAL_TITLE] || []
    positionOptions.value = map[DICT_TYPE.HOSPITAL_POSITION] || []
    educationOptions.value = map['his_education'] || []
  } catch (error) {
    console.error('加载字典数据失败', error)
  }
}

const buildQueryParams = () => {
  const params = {...searchForm}
  if (hireDateRange.value?.length === 2) {
    params.hireDateStart = hireDateRange.value[0]
    params.hireDateEnd = hireDateRange.value[1]
  }
  return params
}

const loadData = async () => {
  loading.value = true
  try {
    const res = await getEmployeeListPage({
      ...buildQueryParams(),
      pageNum: pagination.value.pageNum,
      pageSize: pagination.value.pageSize,
    })
    if (res.code === 200) {
      tableData.value = res.data.records || []
      pagination.value.total = res.data.total || 0
    }
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{

  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  pagination.value.pageNum = 1
  loadData()
}

const handleReset = () => {
  searchForm.empCode = ''
  searchForm.empName = ''
  searchForm.deptId = null
  searchForm.empType = null
  searchForm.status = null
  searchForm.employmentStatus = 1
  searchForm.title = ''
  searchForm.position = ''
  searchForm.education = ''
  searchForm.phone = ''
  hireDateRange.value = []
  handleSearch()
}

const handleAdd = () => {
  dialogRow.value = null
  dialogVisible.value = true
}

// 详情取数与回填都在 EmployeeEdit.vue（它按 row.id 自己拉详情）
const handleEdit = (row) => {
  dialogRow.value = row
  dialogVisible.value = true
}

// 签名笔迹：独立弹框维护手写签名图样
const handleSignImage = (row) => {
  signEditRow.value = row
  signEditVisible.value = true
}

// 岗位调配：独立弹框维护岗位（角色 × 科室）
const handlePost = (row) => {
  postEditRow.value = row
  postEditVisible.value = true
}

// 数字证书：只读弹框看该员工的 CA 签名证书
const handleCertDialog = (row) => {
  signDialogRow.value = row
  signDialogVisible.value = true
}

// 办理离职：停用账号 + 吊销证书 + 医务科备案，单独流程，不走编辑里的账号状态
const handleLeave = (row) => {
  leaveDialogRow.value = row
  leaveDialogVisible.value = true
}

// 操作列「更多」菜单分发
const handleRowCommand = (cmd, row) => {
  if (cmd === 'post') return handlePost(row)
  if (cmd === 'cert') return handleCertDialog(row)
  if (cmd === 'leave') return handleLeave(row)
}

const handleDelete = async (row) => {
  try {
    await ElMessageBox.confirm(`确定要删除员工 "${row.empName}" 吗？`, '删除确认', {
      type: 'warning',
    })
    const res = await deleteEmployee(row.id)
    if (res.code === 200) {
      ElMessage.success('删除成功')
      loadData()
    }
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{

  }
}

const handleSizeChange = (val) => {
  pagination.value.pageSize = val
  loadData()
}

const handleCurrentChange = (val) => {
  pagination.value.pageNum = val
  loadData()
}
</script>
