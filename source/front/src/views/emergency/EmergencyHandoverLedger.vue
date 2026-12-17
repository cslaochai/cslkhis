<template>
  <!-- 交班台账：回收站式的只读凭证，谁交的/谁接的/交了几个人都在一行里。
       分诊台与医生站共用一份，避免两处各写一遍分页与明细跳转。 -->
  <el-dialog v-model="visible" destroy-on-close title="交班台账" width="1080px">
    <div class="mb-3 flex items-center gap-3">
      <el-input v-model="keyword" class="!w-64" clearable placeholder="交班单号 / 交班人 / 接班人"
                data-testid="emg-ho-ledger-keyword" @keyup.enter="onSearch"/>
      <el-button :icon="Search" type="primary" @click="onSearch">查询</el-button>
      <div class="flex-1"></div>
    </div>
    <el-table v-loading="loading" :data="list" data-testid="emg-ho-ledger" max-height="380"
              style="width: 100%" @row-click="openDetail">
      <el-table-column label="交班单号" width="150">
        <template #default="{ row }">
          <span class="font-mono text-xs font-medium text-slate-700">{{ row.handoverNo }}</span>
        </template>
      </el-table-column>
      <el-table-column label="科室" width="110">
        <template #default="{ row }">
          <div class="text-xs text-slate-700">{{ row.deptName }}</div>
          <div v-if="row.shiftName" class="text-xs text-slate-400">{{ row.shiftName }}</div>
        </template>
      </el-table-column>
      <el-table-column label="交班 → 接班" width="140">
        <template #default="{ row }">
          <div class="text-xs text-slate-700">{{ row.fromEmpName }} → {{ row.takeEmpName }}</div>
        </template>
      </el-table-column>
      <el-table-column label="本班时段" width="170">
        <template #default="{ row }">
          <span class="text-xs text-slate-600">{{ row.periodBegin }} ~ {{ row.periodEnd }}</span>
        </template>
      </el-table-column>
      <el-table-column align="center" label="移交" width="90">
        <template #default="{ row }">
          <span class="text-sm font-bold text-slate-800">{{ row.pendingCount }}</span>
        </template>
      </el-table-column>
      <el-table-column label="其中" min-width="200">
        <template #default="{ row }">
          <span class="text-xs text-slate-500">
            待派单 {{ row.poolCount }} · 超时 {{ row.overdueCount }} · 在观 {{ row.observationCount }}
          </span>
          <span v-if="row.obsOverLimitCount > 0" class="ml-1 text-xs font-bold text-red-600">
            超上限 {{ row.obsOverLimitCount }}
          </span>
        </template>
      </el-table-column>
      <el-table-column label="备注" min-width="140" show-overflow-tooltip>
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
    <div class="mt-4 flex justify-end">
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

    <!-- 交班单明细（原负责 → 接续、去向交代） -->
    <EmergencyHandoverDetail v-model="detailVisible" :id="detailId"/>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue';
import {Search, View} from '@element-plus/icons-vue';
import EmergencyHandoverDetail from './EmergencyHandoverDetail.vue';
import {getEmergencyHandoverListPage} from '@/api/emergency';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
});
const emit = defineEmits(['update:modelValue']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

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

// 打开即重置检索与页码：台账是"翻一下刚才那班"的动作，不该继承上次的过滤条件
watch(visible, (open) => {
  if (!open) return;
  keyword.value = '';
  page.value.pageNum = 1;
  load();
});
</script>
