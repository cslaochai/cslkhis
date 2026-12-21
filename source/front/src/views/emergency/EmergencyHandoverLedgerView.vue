<template>
  <!-- 急诊交班台账：责任过户凭证，读者是科主任/医务科/质控，不是当班医生。
       医生站只保留「交班」动作；这里只读、可翻时段、可看逐条明细。 -->
  <div class="h-full">
    <div class="mb-3 flex flex-wrap items-center gap-3">
      <el-input v-model="keyword" class="!w-64" clearable placeholder="交班单号 / 交班人 / 接班人"
                data-testid="qc-ho-keyword" @keyup.enter="onSearch"/>
      <el-button :icon="Search" type="primary" data-testid="qc-ho-search" @click="onSearch">查询</el-button>
      <el-button :icon="Refresh" data-testid="qc-ho-refresh" @click="load">刷新</el-button>
      <span class="text-xs text-slate-400">台账只增不改：交班一旦提交，谁交给谁、交了几人都是原始凭证</span>
    </div>
    <el-table v-loading="loading" :data="list" data-testid="qc-ho-ledger" max-height="560"
              style="width: 100%" @row-click="openDetail">
      <el-table-column label="交班单号" width="150">
        <template #default="{ row }">
          <span class="font-mono text-xs font-medium text-slate-700">{{ row.handoverNo }}</span>
        </template>
      </el-table-column>
      <el-table-column label="科室" width="120">
        <template #default="{ row }">
          <div class="text-xs text-slate-700">{{ row.deptName }}</div>
          <div v-if="row.shiftName" class="text-xs text-slate-400">{{ row.shiftName }}</div>
        </template>
      </el-table-column>
      <el-table-column label="交班 → 接班" width="150">
        <template #default="{ row }">
          <div class="text-xs text-slate-700">{{ row.fromEmpName }} → {{ row.takeEmpName }}</div>
        </template>
      </el-table-column>
      <el-table-column label="本班时段" width="200">
        <template #default="{ row }">
          <span class="text-xs text-slate-600">{{ row.periodBegin }} ~ {{ row.periodEnd }}</span>
        </template>
      </el-table-column>
      <el-table-column align="center" label="移交" width="80">
        <template #default="{ row }">
          <span class="text-sm font-bold text-slate-800">{{ row.pendingCount }}</span>
        </template>
      </el-table-column>
      <el-table-column label="构成" min-width="220">
        <template #default="{ row }">
          <span class="text-xs text-slate-500">
            待派单 {{ row.poolCount }} · 超时 {{ row.overdueCount }} · 在观 {{ row.observationCount }}
          </span>
          <span v-if="row.obsOverLimitCount > 0" class="ml-1 text-xs font-bold text-red-600">
            超上限 {{ row.obsOverLimitCount }}
          </span>
        </template>
      </el-table-column>
      <el-table-column label="备注" min-width="160" show-overflow-tooltip>
        <template #default="{ row }">
          <span class="text-xs text-slate-500">{{ row.remark || '' }}</span>
        </template>
      </el-table-column>
      <el-table-column fixed="right" label="操作" width="80">
        <template #default="{ row }">
          <el-button :icon="View" link type="primary" @click.stop="openDetail(row)">明细</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div class="mt-3 flex justify-end">
      <el-pagination
          v-model:current-page="page.pageNum"
          v-model:page-size="page.pageSize"
          :page-sizes="PAGE_SIZES"
          :total="page.total"
          layout="total, sizes, prev, pager, next"
          @size-change="load"
          @current-change="load"
      />
    </div>

    <EmergencyHandoverDetail v-model="detailVisible" :id="detailId"/>
  </div>
</template>

<script setup>
import {onMounted, ref} from 'vue';
import {Refresh, Search, View} from '@element-plus/icons-vue';
import EmergencyHandoverDetail from '@/views/emergency/EmergencyHandoverDetail.vue';
import {getEmergencyHandoverListPage} from '@/api/emergency';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';

const loading = ref(false);
const list = ref([]);
const keyword = ref('');
const page = ref({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, total: 0});
const detailVisible = ref(false);
const detailId = ref('');

const load = async () => {
  loading.value = true;
  try {
    const params = {pageNum: page.value.pageNum, pageSize: page.value.pageSize};
    if (keyword.value) params.keyword = keyword.value;
    const res = await getEmergencyHandoverListPage(params);
    list.value = res.data?.records || [];
    page.value.total = res.data?.total || 0;
  } catch (error) /* 错误已由全局拦截器统一提示 */ {
  } finally {
    loading.value = false;
  }
};

const onSearch = () => {
  page.value.pageNum = 1;
  load();
};

const openDetail = (row) => {
  detailId.value = row.id;
  detailVisible.value = true;
};

onMounted(load);
</script>
