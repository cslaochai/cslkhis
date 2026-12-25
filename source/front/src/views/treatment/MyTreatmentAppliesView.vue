<template>
  <div v-loading="loading">
    <!-- 查询卡：条件全部下推后端；医生由服务端从登录态取，前端不提供医生/科室筛选 -->
    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <el-form :inline="true" label-width="70px">
        <el-form-item label="开始日期">
          <el-date-picker
              v-model="searchForm.dateRange" :shortcuts="dateShortcuts" class="!w-64"
              end-placeholder="结束日期" range-separator="至"
              start-placeholder="开始日期" type="daterange" value-format="YYYY-MM-DD"/>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="searchForm.applyStatus" class="!w-32" clearable placeholder="全部">
            <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value"/>
          </el-select>
        </el-form-item>
        <el-form-item label="患者">
          <el-input v-model="searchForm.keyword" class="!w-56" clearable placeholder="姓名 / 处置单号"
                    @keyup.enter="handleSearch"/>
        </el-form-item>
        <el-form-item class="ml-auto">
          <el-button :icon="Search" type="primary" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 表格卡（只读台账） -->
    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="rows" :height="tableMaxHeight" border stripe>
        <el-table-column label="处置单号" min-width="200" prop="applyNo" show-overflow-tooltip/>
        <el-table-column label="患者" min-width="150">
          <template #default="{ row }">
            <div class="font-medium text-slate-800">{{ row.patientName || '' }}</div>
            <div class="font-mono text-slate-400">{{ row.patientNo || '' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="项目" min-width="140" prop="itemName" show-overflow-tooltip/>
        <el-table-column label="部位" min-width="150" prop="bodyPart" show-overflow-tooltip>
          <template #default="{ row }">{{ row.bodyPart || '—' }}</template>
        </el-table-column>
        <el-table-column align="center" label="进度" width="70">
          <template #default="{ row }">{{ row.progressText || '' }}</template>
        </el-table-column>
        <el-table-column label="开始日期" prop="startDate" width="115"/>
        <el-table-column label="开单时间" width="155">
          <template #default="{ row }">
            <span class="text-slate-600">{{ (row.applyTime || '').slice(0, 16) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="execTag(row.applyStatus)" size="small">{{ row.applyStatusText || '' }}</el-tag>
          </template>
        </el-table-column>
        <template #empty>
          <span class="text-slate-400">筛选范围内没有你开出的处置单</span>
        </template>
      </el-table>
      <div ref="footerRef" class="list-footer flex items-center justify-end">
        <el-pagination
            v-model:current-page="pagination.pageNum" v-model:page-size="pagination.pageSize"
            :page-sizes="PAGE_SIZES" :total="pagination.total" background
            layout="total, sizes, prev, pager, next, jumper"
            @size-change="handleSizeChange" @current-change="handleCurrentChange"/>
      </div>
    </el-card>
  </div>
</template>

<script setup>
/**
 * 我开的处置（菜单 9210000000000078001 / sql650）—— 门诊医生自查台账。
 *
 * 与医生站里「我开的处置」弹框的分工：弹框是接诊中就近回看当前患者；
 * 本页是台账，患者结诊离院后仍可按日期回溯（弹框挂在接诊中的患者上，结诊后进不去）。
 * 后端强制 doctorId=登录员工，前端不提供医生/科室筛选；只读页，打卡/改期/计费核销都在门诊治疗室。
 */
import {onMounted, ref} from 'vue';
import {Refresh, Search} from '@element-plus/icons-vue';
import {getMyTreatmentApplyListPage} from '@/api/treatment';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {execTag} from '@/lib/treatment';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';

const statusOptions = [
  {label: '待执行', value: 0},
  {label: '已完成', value: 1},
  {label: '已取消', value: 2},
];

const loading = ref(false);
const rows = ref([]);
const pagination = ref({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, total: 0});
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight();

const fmtDate = (d) => {
  const y = d.getFullYear(), m = String(d.getMonth() + 1).padStart(2, '0'), dd = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${dd}`;
};
const thisMonth = () => {
  const now = new Date();
  return [fmtDate(new Date(now.getFullYear(), now.getMonth(), 1)), fmtDate(new Date(now.getFullYear(), now.getMonth() + 1, 0))];
};
const dateShortcuts = [
  {text: '本月', value: () => thisMonth()},
  {
    text: '近三月', value: () => {
      const now = new Date();
      return [fmtDate(new Date(now.getFullYear(), now.getMonth() - 2, 1)), fmtDate(now)];
    }
  },
  {
    text: '近一年', value: () => {
      const now = new Date();
      return [fmtDate(new Date(now.getFullYear(), now.getMonth() - 11, now.getDate())), fmtDate(now)];
    }
  },
];

const searchForm = ref({dateRange: thisMonth(), applyStatus: null, keyword: ''});

const buildParams = () => {
  const p = {pageNum: pagination.value.pageNum, pageSize: pagination.value.pageSize};
  const f = searchForm.value;
  if (f.dateRange?.[0] && f.dateRange?.[1]) {
    p.startDate = f.dateRange[0];
    p.endDate = f.dateRange[1];
  }
  if (f.applyStatus !== null && f.applyStatus !== '') p.applyStatus = f.applyStatus;
  const kw = (f.keyword || '').trim();
  if (kw) p.keyword = kw;
  return p;
};

const loadData = async () => {
  loading.value = true;
  try {
    const res = await getMyTreatmentApplyListPage(buildParams());
    rows.value = res.data?.records || [];
    pagination.value.total = Number(res.data?.total || 0);
  } catch (err) {
    console.error('加载我开的处置失败:', err);
  } finally {
    loading.value = false;
  }
};

const handleSearch = () => {
  pagination.value.pageNum = 1;
  loadData();
};
const handleReset = () => {
  searchForm.value = {dateRange: thisMonth(), applyStatus: null, keyword: ''};
  pagination.value.pageNum = 1;
  loadData();
};
const handleSizeChange = (v) => {
  pagination.value.pageSize = v;
  pagination.value.pageNum = 1;
  loadData();
};
const handleCurrentChange = (v) => {
  pagination.value.pageNum = v;
  loadData();
};

onMounted(loadData);
</script>
