<template>
  <div>
    <!-- 查询卡 + 表格卡（口径参照 views/system/role/RoleView.vue） -->
    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <div class="flex items-start justify-between gap-4">
        <el-form :model="searchForm" inline>
          <el-form-item label="范围">
            <el-select v-model="searchForm.scope" style="width: 130px" @change="handleSearch">
              <el-option label="全部" value="ALL"/>
              <el-option label="待我审批" value="PENDING"/>
              <el-option label="我发起的" value="MINE"/>
              <el-option label="30 天内到期" value="EXPIRING"/>
            </el-select>
          </el-form-item>
          <el-form-item label="员工">
            <el-input
                v-model="searchForm.employeeName"
                clearable
                placeholder="员工姓名"
                style="width: 140px"
                @keyup.enter="handleSearch"
            />
          </el-form-item>
          <el-form-item label="角色">
            <el-input
                v-model="searchForm.roleName"
                clearable
                placeholder="角色名称"
                style="width: 140px"
                @keyup.enter="handleSearch"
            />
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="searchForm.status" clearable placeholder="全部" style="width: 130px">
              <el-option v-for="item in STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value"/>
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button :icon="Search" type="primary" @click="handleSearch">搜索</el-button>
            <el-button :icon="Refresh" @click="handleReset">重置</el-button>
          </el-form-item>
        </el-form>
        <div class="flex shrink-0 items-start gap-3">
          <el-button v-perm="'system:permApply:add'" :icon="Plus" type="primary" @click="handleAdd">
            发起申请
          </el-button>
        </div>
      </div>
    </el-card>

    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="tableData" :height="tableMaxHeight" stripe>
        <el-table-column label="申请单号" prop="applyNo" width="170"/>
        <el-table-column label="被授权员工" prop="employeeName" width="110"/>
        <el-table-column label="科室" prop="deptName" width="140"/>
        <el-table-column label="角色" prop="roleName" width="140"/>
        <el-table-column label="有效期" width="190">
          <template #default="{ row }">
            {{ row.validFrom }} 至 {{ row.validUntil }}
          </template>
        </el-table-column>
        <el-table-column label="剩余" width="90">
          <template #default="{ row }">
            <span v-if="row.status !== 2">—</span>
            <span v-else :class="row.daysLeft <= 3 ? 'text-red-500' : ''">
              {{ row.daysLeft < 0 ? '已过期' : row.daysLeft + ' 天' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)">{{ row.statusLabel }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="申请人" prop="createBy" width="100"/>
        <el-table-column label="申请时间" prop="createTime" width="170"/>
        <el-table-column fixed="right" label="操作" width="260">
          <template #default="{ row }">
            <el-button link type="primary" @click="handleDetail(row)">详情</el-button>
            <el-button
                v-if="row.status === 1 && hasPerm('system:permApply:approve')"
                v-perm="'system:permApply:approve'"
                link
                type="primary"
                @click="handleApprove(row)"
            >审批</el-button>
            <el-button
                v-if="row.status === 1 && hasPerm('system:permApply:revoke')"
                link
                type="warning"
                @click="handleRevoke(row)"
            >撤回</el-button>
            <el-button
                v-if="row.status === 2 && hasPerm('system:permApply:approve')"
                link
                type="danger"
                @click="handleRevoke(row)"
            >提前回收</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div ref="footerRef" class="list-footer flex items-center justify-end">
        <el-pagination
            :current-page="pagination.pageNum"
            :page-size="pagination.pageSize"
            :page-sizes="PAGE_SIZES"
            :total="pagination.total"
            background
            layout="total, sizes, prev, pager, next, jumper"
            @current-change="handlePageChange"
            @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <!-- 发起申请：只有表单，提交后走审批 -->
    <PermApplyEdit v-model="editVisible" @saved="loadData"/>

    <!-- 审批：通过 / 驳回 + 意见 -->
    <PermApplyApprove v-model="approveVisible" :row="approveRow" @saved="loadData"/>

    <!-- 详情：只读，点遮罩可关 -->
    <PermApplyDetail v-model="detailVisible" :id="detailId"/>
  </div>
</template>

<script lang="js" setup>
import {onMounted, reactive, ref} from 'vue'
import {ElMessage, ElMessageBox} from 'element-plus'
import {Plus, Refresh, Search} from '@element-plus/icons-vue'
import {getPermApplyListPage, revokePermApply} from '@/api/permApply'
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination'
import {useTableMaxHeight} from '@/lib/useTableMaxHeight'
import {hasPerm} from '@/lib/perm'
import PermApplyEdit from '@/views/system/permApply/PermApplyEdit.vue'
import PermApplyApprove from '@/views/system/permApply/PermApplyApprove.vue'
import PermApplyDetail from '@/views/system/permApply/PermApplyDetail.vue'

const STATUS_OPTIONS = [
  {value: 1, label: '待审批'},
  {value: 2, label: '已生效'},
  {value: 3, label: '已驳回'},
  {value: 4, label: '已撤销'},
  {value: 5, label: '已到期回收'},
  {value: 6, label: '已提前回收'},
]

const loading = ref(false)
const searchForm = ref({scope: 'ALL', employeeName: '', roleName: '', status: null})
const tableData = ref([])
const pagination = reactive({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, total: 0})

const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight()

const editVisible = ref(false)
const approveVisible = ref(false)
const approveRow = ref(null)
const detailVisible = ref(false)
const detailId = ref(null)

const statusTagType = (status) => {
  if (status === 1) return 'warning'
  if (status === 2) return 'success'
  if (status === 3) return 'danger'
  return 'info'
}

onMounted(() => loadData())

const loadData = async () => {
  loading.value = true
  try {
    const res = await getPermApplyListPage({
      scope: searchForm.value.scope,
      employeeName: searchForm.value.employeeName,
      roleName: searchForm.value.roleName,
      status: searchForm.value.status,
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
    })
    if (res.code === 200) {
      tableData.value = res.data?.records || []
      pagination.total = Number(res.data?.total || 0)
      const maxPage = Math.max(1, Math.ceil(pagination.total / pagination.pageSize))
      if (pagination.pageNum > maxPage) {
        pagination.pageNum = maxPage
        return loadData()
      }
    }
  } catch (error) {
    console.error('加载权限申请列表失败', error)
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  pagination.pageNum = 1
  loadData()
}

const handleReset = () => {
  searchForm.value = {scope: 'ALL', employeeName: '', roleName: '', status: null}
  pagination.pageNum = 1
  loadData()
}

const handlePageChange = (page) => {
  pagination.pageNum = page
  loadData()
}

const handleSizeChange = (size) => {
  pagination.pageSize = size
  pagination.pageNum = 1
  loadData()
}

const handleAdd = () => {
  editVisible.value = true
}

const handleApprove = (row) => {
  approveRow.value = row
  approveVisible.value = true
}

const handleDetail = (row) => {
  detailId.value = row.id
  detailVisible.value = true
}

const handleRevoke = async (row) => {
  const isRevoke = row.status === 2
  const tip = isRevoke
      ? `确定提前回收「${row.employeeName}」的「${row.roleName}」临时授权吗？回收后该岗位立即下线。`
      : `确定撤回申请单 ${row.applyNo} 吗？`
  try {
    await ElMessageBox.confirm(tip, isRevoke ? '提前回收' : '撤回申请', {type: 'warning'})
  } catch (error) {
    return
  }
  try {
    const res = await revokePermApply(row.id)
    if (res.code === 200) {
      ElMessage.success(isRevoke ? '已回收' : '已撤回')
      loadData()
    }
  } catch (error) {
    console.error('撤销或回收失败', error)
  }
}
</script>