<template>
  <div>
    <!-- 筛选 -->
    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <div class="flex items-start justify-between gap-4">
        <el-form :model="query" inline @submit.prevent>
          <el-form-item label="患者姓名">
            <el-input v-model="query.patientName" clearable placeholder="患者姓名" style="width: 140px"
                      @keyup.enter="doSearch"/>
          </el-form-item>
          <el-form-item label="检查单号">
            <el-input v-model="query.examNo" clearable placeholder="检查单号" style="width: 160px"
                      @keyup.enter="doSearch"/>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="query.status" :fit-input-width="false" clearable placeholder="全部" style="width: 110px">
              <el-option label="草稿" :value="1"/>
              <el-option label="已确认" :value="2"/>
            </el-select>
          </el-form-item>
          <el-form-item label="检查日期">
            <el-date-picker v-model="dateRange" :clearable="true" end-placeholder="结束" range-separator="至"
                            start-placeholder="开始" style="width: 240px" type="daterange"
                            value-format="YYYY-MM-DD"/>
          </el-form-item>
          <el-form-item>
            <el-button :icon="Search" type="primary" @click="doSearch">查询</el-button>
            <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>
        <div class="flex shrink-0 items-start gap-3">
          <el-button v-perm="'opd:dental:edit'" type="primary" @click="openCreate">新增检查</el-button>
        </div>
      </div>
    </el-card>

    <!-- 列表 -->
    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="rows" :height="tableMaxHeight" stripe>
        <el-table-column label="检查单号" prop="examNo" width="160"/>
        <el-table-column label="患者" prop="patientName" width="110"/>
        <el-table-column label="患者编号" prop="patientNo" width="140"/>
        <el-table-column label="科室" prop="deptName" min-width="130"/>
        <el-table-column label="牙列" prop="dentitionLabel" width="80"/>
        <el-table-column label="检查时间" prop="examTime" width="160"/>
        <el-table-column label="异常牙数" width="100">
          <template #default="{ row }">
            <el-tag v-if="Number(row.abnormalCount) > 0" type="danger">{{ row.abnormalCount }} 颗</el-tag>
            <span v-else class="text-gray-500">全口正常</span>
          </template>
        </el-table-column>
        <el-table-column label="检查医师" prop="doctorName" width="100"/>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="Number(row.status) === 2 ? 'success' : 'info'">{{ row.statusLabel }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="200">
          <template #default="{ row }">
            <OpCell :actions="opActions(row)"/>
          </template>
        </el-table-column>
      </el-table>
      <div ref="footerRef" class="list-footer flex items-center justify-end">
        <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :page-sizes="PAGE_SIZES"
                       :total="total" background
                       layout="total, prev, pager, next, sizes" @current-change="loadList"
                       @size-change="query.pageNum = 1; loadList()"/>
      </div>
    </el-card>

    <!-- 新增/修改：表单与牙位图都在子组件里 -->
    <DentalChartEdit v-model="editVisible" :id="editId" @saved="loadList"/>

    <!-- 详情（组件按 id 自取） -->
    <DentalChartDetail v-model="detailVisible" :id="detailId"/>
  </div>
</template>

<script lang="js" setup>
/**
 * 口腔牙位图（菜单 9210000000000081001）
 *
 * 口腔科专科记录单：一张单 = 一次全口检查的 32 格牙位状态。菜单与三个权限码都带
 * module_code='dental'，只有开通该模块的科室（口腔科）能看到入口。
 */
import {onMounted, reactive, ref} from 'vue'
import {ElMessage, ElMessageBox} from 'element-plus'
import {Delete, Edit, Refresh, Search, View} from '@element-plus/icons-vue'
import {deleteDentalExam, listDentalExamPage} from '@/api/dental'
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination'
import {useTableMaxHeight} from '@/lib/useTableMaxHeight'
import {hasPerm} from '@/lib/perm'
import OpCell from '@/components/his/OpCell.vue'
import DentalChartEdit from './DentalChartEdit.vue'
import DentalChartDetail from './DentalChartDetail.vue'

const loading = ref(true)
const rows = ref([])
const total = ref(0)
const dateRange = ref([])
const query = reactive({
  patientName: '', examNo: '', status: null,
  pageNum: 1, pageSize: DEFAULT_PAGE_SIZE,
})
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight()

const editVisible = ref(false)
const editId = ref(null)
const detailVisible = ref(false)
const detailId = ref(null)

const loadList = async () => {
  loading.value = true
  try {
    const res = await listDentalExamPage({
      patientName: query.patientName.trim() || undefined,
      examNo: query.examNo.trim() || undefined,
      status: query.status ?? undefined,
      startDate: dateRange.value?.[0] || undefined,
      endDate: dateRange.value?.[1] || undefined,
      pageNum: query.pageNum,
      pageSize: query.pageSize,
    })
    if (res.code === 200) {
      rows.value = res.data?.records || []
      total.value = Number(res.data?.total || 0)
    }
  } catch (e) {
    console.error('加载牙位检查单失败', e)
  } finally {
    loading.value = false
  }
}

const doSearch = () => {
  query.pageNum = 1
  loadList()
}

const resetQuery = () => {
  query.patientName = ''
  query.examNo = ''
  query.status = null
  dateRange.value = []
  doSearch()
}

const openCreate = () => {
  editId.value = null
  editVisible.value = true
}

const openEdit = (row) => {
  editId.value = row.id
  editVisible.value = true
}

const openDetail = (row) => {
  detailId.value = row.id
  detailVisible.value = true
}

const removeRow = async (row) => {
  try {
    await ElMessageBox.confirm(`删除检查单 ${row.examNo || ''}？`, '提示', {type: 'warning'})
  } catch {
    return
  }
  try {
    const res = await deleteDentalExam(row.id)
    if (res.code === 200) {
      ElMessage.success('已删除')
      loadList()
    }
  } catch (e) {
    console.error('删除牙位检查单失败', e)
  }
}

// 操作列：只读动作排最前，写动作按权限与单据状态显隐，内联/更多由 OpCell 收口
const opActions = (row) => [
  {label: '详情', icon: View, type: 'primary', on: () => openDetail(row)},
  {
    label: '修改',
    icon: Edit,
    show: Number(row.status) !== 2 && hasPerm('opd:dental:edit'),
    on: () => openEdit(row),
  },
  {
    label: '删除',
    icon: Delete,
    type: 'danger',
    show: hasPerm('opd:dental:delete'),
    on: () => removeRow(row),
  },
]

onMounted(loadList)
</script>
