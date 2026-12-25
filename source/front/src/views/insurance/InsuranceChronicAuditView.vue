<template>
  <div data-testid="chronic-audit-page">
    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <div class="flex items-start justify-between gap-4">
        <el-form :model="query" inline @submit.prevent>
          <el-form-item label="状态">
            <el-select v-model="query.regStatus" clearable style="width: 140px" data-testid="chronic-audit-status">
              <el-option v-for="d in dictOptions(DICT_TYPE.YB_CHRONIC_STATUS)" :key="d.dictValue"
                         :label="d.dictLabel" :value="Number(d.dictValue)"/>
            </el-select>
          </el-form-item>
          <el-form-item label="关键字">
            <el-input v-model="query.keyword" clearable style="width: 220px" placeholder="单号/患者/病种"
                      @keyup.enter="search"/>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :icon="Search" @click="search">查询</el-button>
            <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>
        <el-button v-perm="'finance:insuranceChronic:register'" type="primary" :icon="Plus"
                   data-testid="chronic-window-accept-btn" @click="acceptVisible = true">
          窗口受理
        </el-button>
      </div>
    </el-card>

    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="rows" :height="tableMaxHeight" stripe data-testid="chronic-audit-table">
        <el-table-column label="申请单号" prop="regNo" width="150"/>
        <el-table-column label="患者" width="150">
          <template #default="{row}">
            <div>{{ row.patientName }}</div>
            <div class="text-xs text-slate-400">{{ row.patientNo }}</div>
          </template>
        </el-table-column>
        <el-table-column label="病种" min-width="190" show-overflow-tooltip>
          <template #default="{row}">
            <div>{{ row.diseaseName }}</div>
            <div class="font-mono text-xs text-slate-400">{{ row.diseaseCode }}</div>
          </template>
        </el-table-column>
        <el-table-column label="申请人" width="150">
          <template #default="{row}">
            <div>{{ row.applicantName || '—' }}</div>
            <div class="text-xs text-slate-400">{{ row.sourceText }}</div>
          </template>
        </el-table-column>
        <el-table-column label="诊断日期" prop="certifyDate" width="110"/>
        <el-table-column label="提交时间" prop="submitTime" width="170"/>
        <el-table-column label="状态" width="100">
          <template #default="{row}">
            <el-tag :type="statusTagType(row.displayStatus)" size="small">{{ statusText(row) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="120">
          <template #default="{row}">
            <OpCell :actions="actions(row)"/>
          </template>
        </el-table-column>
      </el-table>
      <div ref="footerRef" class="list-footer flex items-center justify-end">
        <el-pagination
            v-model:current-page="page.pageNum"
            v-model:page-size="page.pageSize"
            :page-sizes="PAGE_SIZES"
            :total="page.total"
            layout="total, sizes, prev, pager, next, jumper"
            @current-change="load"
            @size-change="search"
        />
      </div>
    </el-card>

    <InsuranceChronicAuditDialog
        v-model="detailVisible"
        :id="detailId"
        :dicts="dicts"
        :status-tag-type="statusTagType"
        :status-text="statusText"
        :valid-period="validPeriod"
        @saved="load"
    />
    <ChronicApplyFormDialog v-model="acceptVisible" source="window" @saved="load"/>
  </div>
</template>

<script setup>
import {onMounted, reactive, ref} from 'vue';
import {Plus, Refresh, Search, View} from '@element-plus/icons-vue';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {DICT_TYPE, loadDictDataMap} from '@/lib/dict-cache';
import {dictLabelText} from '@/lib/utils';
import {getChronicRegList} from '@/api/insuranceChronic';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import OpCell from '@/components/his/OpCell.vue';
import ChronicApplyFormDialog from '@/components/his/ChronicApplyFormDialog.vue';
import InsuranceChronicAuditDialog from './InsuranceChronicAuditDialog.vue';

const ST_PENDING = 0, ST_VALID = 1, ST_CANCELLED = 2, ST_REJECTED = 3, ST_EXPIRED = 4;
const dicts = ref({});
const dictOptions = (type) => dicts.value[type] || [];
const dictText = (type, value) => dictLabelText(dicts.value[type], value);

const loading = ref(false);
const rows = ref([]);
const query = reactive({regStatus: ST_PENDING, keyword: ''});
const page = reactive({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, total: 0});
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight();

const load = async () => {
  loading.value = true;
  try {
    const res = await getChronicRegList({...query, pageNum: page.pageNum, pageSize: page.pageSize});
    rows.value = res.data?.records || [];
    page.total = res.data?.total || 0;
  } catch (e) {
    console.error('加载慢特病申请失败', e);
  } finally {
    loading.value = false;
  }
};
const search = () => {
  page.pageNum = 1;
  load();
};
const resetQuery = () => {
  query.regStatus = ST_PENDING;
  query.keyword = '';
  search();
};

const statusTagType = (s) => s === ST_VALID ? 'success' : s === ST_PENDING || s === ST_REJECTED ? 'warning' : s === ST_EXPIRED ? 'danger' : 'info';
const statusText = (row) => row.displayStatus === ST_EXPIRED ? '已过期' : dictText(DICT_TYPE.YB_CHRONIC_STATUS, row.regStatus);
const validPeriod = (row) => row.validStart ? `${row.validStart} ~ ${row.longTerm ? '长期' : row.validEnd || ''}` : '—';

const detailVisible = ref(false);
const detailId = ref('');
const openDetail = (row) => {
  detailId.value = row.id;
  detailVisible.value = true;
};
const acceptVisible = ref(false);

const actions = (row) => [
  {
    label: Number(row.regStatus) === ST_PENDING ? '审核' : '详情',
    icon: View,
    type: 'primary',
    testid: `chronic-audit-${row.regNo}`,
    on: () => openDetail(row),
  },
];

onMounted(async () => {
  dicts.value = await loadDictDataMap(DICT_TYPE.YB_CHRONIC_STATUS);
  await load();
});
</script>
