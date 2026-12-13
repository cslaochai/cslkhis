<template>
  <div>
    <!-- 体检结果：只读观察已出报告的体检单（写入在「体检登记」里做） -->
    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <div class="flex items-start justify-between gap-4">
        <el-form :model="query" inline @submit.prevent>
          <el-form-item label="关键字">
            <el-input v-model="query.keyword" clearable placeholder="姓名 / 体检编号" style="width: 200px"
                      @keyup.enter="search"/>
          </el-form-item>
          <el-form-item label="体检日期">
            <el-date-picker v-model="dateRange" :unlink-panels="true" end-placeholder="结束" range-separator="至"
                            start-placeholder="开始" style="width: 250px" type="daterange"
                            value-format="yyyy-MM-dd"/>
          </el-form-item>
          <el-form-item>
            <el-checkbox v-model="query.abnormalOnly">只看异常/待查</el-checkbox>
          </el-form-item>
          <el-form-item>
            <el-button :icon="Search" type="primary" @click="search">查询</el-button>
            <el-button :icon="Refresh" @click="reset">重置</el-button>
          </el-form-item>
        </el-form>
      </div>
    </el-card>

    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="rows" :max-height="tableMaxHeight" data-testid="checkup-report-table"
                stripe @row-click="openReport">
        <el-table-column label="体检编号" prop="recordNo" width="200"/>
        <el-table-column label="体检人" prop="patientName" width="100"/>
        <el-table-column label="性别" prop="gender" width="60">
          <template #default="{ row }">{{ ({1: '男', 2: '女', 9: '未知'})[row.gender] || '' }}</template>
        </el-table-column>
        <el-table-column label="年龄" prop="age" width="60"/>
        <el-table-column label="对象" prop="personType" width="70">
          <template #default="{ row }">{{ personText(row.personType) }}</template>
        </el-table-column>
        <el-table-column label="套餐" min-width="150" prop="packageName" show-overflow-tooltip/>
        <el-table-column label="体检日期" prop="checkupDate" width="105"/>
        <el-table-column align="center" label="项目数" prop="itemCount" width="75"/>
        <el-table-column align="center" label="异常" width="70">
          <template #default="{ row }">
            <el-tag v-if="row.abnormalCount > 0" type="danger" size="small">{{ row.abnormalCount }}</el-tag>
            <span v-else class="text-gray-400">0</span>
          </template>
        </el-table-column>
        <el-table-column align="center" label="待查" width="70">
          <template #default="{ row }">
            <el-tag v-if="row.pendingCount > 0" type="warning" size="small">{{ row.pendingCount }}</el-tag>
            <span v-else class="text-gray-400">0</span>
          </template>
        </el-table-column>
        <el-table-column label="总检医师" prop="doctorName" width="95">
          <template #default="{ row }">{{ row.doctorName || '' }}</template>
        </el-table-column>
        <el-table-column label="报告时间" prop="reportTime" width="160">
          <template #default="{ row }">{{ row.reportTime || '' }}</template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="100">
          <template #default="{ row }">
            <el-button link size="small" type="primary" @click.stop="openReport(row)">查看报告</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无已出报告的体检单"/>
        </template>
      </el-table>
      <div ref="footerRef" class="list-footer flex items-center justify-end">
        <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                       :page-sizes="PAGE_SIZES" :total="total" layout="total, sizes, prev, pager, next, jumper"
                       @size-change="loadList" @current-change="loadList"/>
      </div>
    </el-card>

    <!-- 报告弹框（只读，按 id 自取数） -->
    <CheckupReportDetail v-model="reportVisible" :id="reportId" :row="reportRow"/>
  </div>
</template>

<script setup>
/**
 * 体检结果（菜单 29900，挂「体检中心」）
 *
 * 只读页面：只观察已出报告（record_status=4）的体检单与明细，写入动作全在「体检登记」页。
 * 入库链路：体检登记 → 逐项结果录入 → 总检出报告，报告一旦出具即终态（后端禁改）。
 * 行上的异常/待查数由后端按结果明细现算，不取快照、不做前端统计。
 */
import {onMounted, reactive, ref} from 'vue';
import {Refresh, Search} from '@element-plus/icons-vue';
import {checkupReportListPage} from '@/api/checkup';
import {getDictDataMapList} from '@/api/system';
import {DICT_TYPE} from '@/lib/dict-cache';
import {dictLabelText} from '@/lib/utils';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import CheckupReportDetail from './CheckupReportDetail.vue';

const personDict = ref([]);
const personText = (v) => dictLabelText(personDict.value, v);
const loadDicts = async () => {
  try {
    const res = await getDictDataMapList(DICT_TYPE.CHECKUP_PERSON_TYPE);
    personDict.value = res?.data?.[DICT_TYPE.CHECKUP_PERSON_TYPE] || [];
  } catch (e) {
    console.error('加载字典失败', e);
  }
};

const loading = ref(false);
const rows = ref([]);
const total = ref(0);
const dateRange = ref(null);
const query = reactive({
  keyword: '', abnormalOnly: false, pageNum: 1, pageSize: DEFAULT_PAGE_SIZE,
});
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight();

const loadList = async () => {
  loading.value = true;
  try {
    const res = await checkupReportListPage({
      keyword: query.keyword.trim() || undefined,
      dateBegin: dateRange.value?.[0] || undefined,
      dateEnd: dateRange.value?.[1] || undefined,
      abnormalOnly: query.abnormalOnly || undefined,
      pageNum: query.pageNum, pageSize: query.pageSize,
    });
    rows.value = res?.data?.records || [];
    total.value = Number(res?.data?.total || 0);
  } catch (e) {
    console.error('加载体检结果失败', e);
  } finally {
    loading.value = false;
  }
};
const search = () => {
  query.pageNum = 1;
  loadList();
};
const reset = () => {
  query.keyword = '';
  query.abnormalOnly = false;
  dateRange.value = null;
  query.pageNum = 1;
  loadList();
};

const reportVisible = ref(false);
const reportId = ref(null);
const reportRow = ref(null);
const openReport = (row) => {
  reportId.value = row.id;
  reportRow.value = row;
  reportVisible.value = true;
};

onMounted(() => {
  loadDicts();
  loadList();
});
</script>