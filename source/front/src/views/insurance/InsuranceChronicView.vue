<template>
  <div data-testid="yb-chronic-page">
    <!-- 台账汇总：数字全部来自后端 SQL 聚合 -->
    <div class="mb-3 grid grid-cols-2 gap-3 md:grid-cols-5">
      <el-card class="!rounded-lg cursor-pointer" shadow="never" @click="filterPending">
        <div class="text-xs text-slate-500">待审核</div>
        <div class="mt-1 text-2xl font-semibold text-amber-600">{{ summary.pendingCount ?? 0 }}</div>
      </el-card>
      <el-card class="!rounded-lg" data-testid="chronic-sum-valid" shadow="never">
        <div class="text-xs text-slate-500">有效待遇</div>
        <div class="mt-1 text-2xl font-semibold">{{ summary.validCount ?? 0 }}</div>
      </el-card>
      <el-card class="!rounded-lg cursor-pointer" data-testid="chronic-sum-expired" shadow="never"
               @click="filterExpiredOnly">
        <div class="text-xs text-slate-500">已过期</div>
        <div :class="(summary.expiredCount ?? 0) > 0 ? 'text-red-600' : ''" class="mt-1 text-2xl font-semibold">
          {{ summary.expiredCount ?? 0 }}
        </div>
      </el-card>
      <el-card class="!rounded-lg" shadow="never">
        <div class="text-xs text-slate-500">已终止</div>
        <div class="mt-1 text-2xl font-semibold text-slate-500">{{ summary.cancelledCount ?? 0 }}</div>
      </el-card>
      <el-card class="!rounded-lg" shadow="never">
        <div class="text-xs text-slate-500">已驳回</div>
        <div class="mt-1 text-2xl font-semibold text-amber-600">{{ summary.rejectedCount ?? 0 }}</div>
      </el-card>
    </div>

    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <!-- ==================== 备案台账筛选 ==================== -->
      <div class="flex items-start justify-between gap-4">
        <el-form :model="regQuery" inline @submit.prevent>
          <el-form-item label="状态">
            <el-select v-model="regQuery.regStatus" clearable data-testid="chronic-filter-status" placeholder="全部状态"
                       style="width: 140px">
              <el-option v-for="d in dictOptions(DICT_TYPE.YB_CHRONIC_STATUS)" :key="d.dictValue" :label="d.dictLabel"
                         :value="Number(d.dictValue)"/>
            </el-select>
          </el-form-item>
          <el-form-item label="类别">
            <el-select v-model="regQuery.diseaseType" clearable placeholder="全部类别" style="width: 130px">
              <el-option v-for="d in dictOptions(DICT_TYPE.CHRONIC_DISEASE_TYPE)" :key="d.dictValue"
                         :label="d.dictLabel" :value="Number(d.dictValue)"/>
            </el-select>
          </el-form-item>
          <el-form-item label="病种">
            <el-select v-model="regQuery.catalogId" clearable data-testid="chronic-filter-catalog" filterable placeholder="全部病种"
                       style="width: 210px">
              <el-option v-for="c in catFilterOptions" :key="c.id" :label="`${c.diseaseCode} ${c.diseaseName}`"
                         :value="String(c.id)"/>
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-checkbox v-model="regQuery.onlyExpired" data-testid="chronic-only-expired">只看已过期待续备
            </el-checkbox>
          </el-form-item>
          <el-form-item label="关键字">
            <el-input v-model="regQuery.keyword" clearable data-testid="chronic-keyword" placeholder="单号/患者/病种/经办人"
                      style="width: 220px"
                      @keyup.enter="regPage.pageNum = 1; loadRegs()"/>
          </el-form-item>
          <el-form-item>
            <el-button :icon="Search" data-testid="chronic-search-btn" type="primary"
                       @click="regPage.pageNum = 1; loadRegs()">查询
            </el-button>
            <el-button :icon="Refresh" @click="resetRegQuery">重置</el-button>
          </el-form-item>
        </el-form>
        <div class="flex shrink-0 items-start gap-3">
          <span v-if="expiringSoonCount > 0" class="mr-2 text-xs text-amber-600" data-testid="chronic-expiring-hint">
            本页 {{ expiringSoonCount }} 条 30 天内到期
          </span>
        </div>
      </div>
    </el-card>

    <el-card class="table-card" shadow="never">
      <!-- ==================== 备案台账 ==================== -->
      <el-table v-loading="regLoading" :data="regRows" :height="tableMaxHeight" data-testid="chronic-table"
                stripe style="width: 100%">
        <el-table-column class-name="font-mono" label="备案单号" prop="regNo" width="150"/>
        <el-table-column label="患者" show-overflow-tooltip width="150">
          <template #default="{row}">
            <div>{{ row.patientName }}</div>
            <div class="text-xs text-slate-400">{{ row.patientNo }}</div>
          </template>
        </el-table-column>
        <el-table-column label="病种" min-width="200" show-overflow-tooltip>
          <template #default="{row}">
            <el-tag :type="row.diseaseType === 2 ? 'danger' : 'info'" class="mr-1" size="small">
              {{ dictText(DICT_TYPE.CHRONIC_DISEASE_TYPE, row.diseaseType) }}
            </el-tag>
            <span>{{ row.diseaseName }}</span>
            <div class="text-xs text-slate-400 font-mono">{{ row.diseaseCode }}</div>
          </template>
        </el-table-column>
        <el-table-column label="诊断" show-overflow-tooltip width="160">
          <template #default="{row}">
            <div class="text-xs">{{ row.certifyDeptName || '' }} / {{ row.certifyDoctorName || '' }}</div>
            <div class="text-xs text-slate-400">{{ row.certifyDate }}</div>
          </template>
        </el-table-column>
        <el-table-column label="申请/经办" show-overflow-tooltip width="150">
          <template #default="{row}">
            <div data-testid="chronic-emp-name">{{ row.applicantName || row.registerEmpName || '—' }}</div>
            <div class="text-xs text-slate-400">{{ row.sourceText || row.registerDeptName || '' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="待遇有效期" width="180">
          <template #default="{row}">
            <div class="text-xs">{{ validPeriod(row) }}</div>
            <el-tag v-if="row.displayStatus === ST_EXPIRED" data-testid="chronic-expired-tag" size="small"
                    type="danger">
              已过期 {{ Math.abs(row.remainDays) }} 天
            </el-tag>
            <el-tag v-else-if="row.longTerm" class="!ml-0" size="small" type="success">长期</el-tag>
            <span v-else-if="row.remainDays != null" :class="row.remainDays <= 30 ? 'text-amber-600' : 'text-slate-400'"
                  class="text-xs">剩 {{ row.remainDays }} 天</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{row}">
            <el-tag :data-testid="`chronic-status-${row.regNo}`" :type="statusTagType(row.displayStatus)" size="small">
              {{ statusText(row) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="260">
          <template #default="{row}">
            <OpCell :actions="opActions(row)"/>
          </template>
        </el-table-column>
      </el-table>

      <div ref="footerRef" class="list-footer flex items-center justify-end">
        <el-pagination v-model:current-page="regPage.pageNum" v-model:page-size="regPage.pageSize"
                       :page-sizes="PAGE_SIZES" :total="regPage.total" data-testid="chronic-pagination"
                       layout="total, sizes, prev, pager, next, jumper" @current-change="loadRegs"
                       @size-change="regPage.pageNum = 1; loadRegs()"/>
      </div>
    </el-card>

    <!-- ==================== 备案详情（只读） ==================== -->
    <InsuranceChronicDetail v-model="regDetailVisible" :id="regDetailId" :dicts="dicts"
                            :status-tag-type="statusTagType" :status-text="statusText" :valid-period="validPeriod"/>

  </div>
</template>

<script setup>
/**
 * 慢特病待遇台账：只展示已登记资格、终止和驳回记录。
 * 待审核申请在「待遇审核」页签处理。
 */
import {computed, onMounted, reactive, ref} from 'vue';
import {useRoute} from 'vue-router';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Refresh, Search, View, CircleClose} from '@element-plus/icons-vue'
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {DICT_TYPE, loadDictDataMap} from '@/lib/dict-cache';
import {dictLabelText} from '@/lib/utils';
import {
  cancelChronicReg,
  getChronicCatalogList,
  getChronicRegList,
  getChronicRegSummary
} from '@/api/insuranceChronic';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import InsuranceChronicDetail from './InsuranceChronicDetail.vue';
import OpCell from '@/components/his/OpCell.vue';

import {hasPerm} from '@/lib/perm';

const route = useRoute();
// 库里只有三态，4-已过期 是服务端现算的展示态，只用于标签配色与筛选提示
const ST_PENDING = 0, ST_VALID = 1, ST_CANCELLED = 2, ST_REJECTED = 3, ST_EXPIRED = 4;
const CHRONIC_DICT_TYPES = [DICT_TYPE.CHRONIC_DISEASE_TYPE, DICT_TYPE.YB_CHRONIC_STATUS];
const dicts = ref({});
const dictOptions = (type) => dicts.value[type] || [];
const dictText = (type, value) => dictLabelText(dicts.value[type], value);
// ==================== 汇总（后端 SQL 聚合，禁止前端自算） ====================
const summary = ref({});
const loadSummary = async () => {
  try {
    const res = await getChronicRegSummary();
    summary.value = res.data || {};
  } catch (error) {
    console.error('加载慢特病汇总失败', error);
  }
};
// ==================== 备案台账 ====================
const regLoading = ref(false);
const regRows = ref([]);
const regQuery = reactive({
  regStatus: undefined,
  diseaseType: undefined,
  catalogId: undefined,
  onlyExpired: false,
  keyword: ''
});
const regPage = reactive({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, total: 0});
// 两卡式列表页：表格只设最大高度，超高内部滚动（口径参照 views/system/user/UserView.vue）
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight();
const loadRegs = async () => {
  regLoading.value = true;
  try {
    const res = await getChronicRegList({
      ...regQuery, onlyExpired: regQuery.onlyExpired || undefined,
      pageNum: regPage.pageNum, pageSize: regPage.pageSize
    });
    regRows.value = res.data?.records || [];
    regPage.total = res.data?.total || 0;
  } catch (error) {
    console.error('加载慢特病台账失败', error);
  } finally {
    regLoading.value = false;
  }
};
const resetRegQuery = () => {
  regQuery.regStatus = undefined;
  regQuery.diseaseType = undefined;
  regQuery.catalogId = undefined;
  regQuery.onlyExpired = false;
  regQuery.keyword = '';
  regPage.pageNum = 1;
  loadRegs();
};
const statusTagType = (s) => s === ST_VALID ? 'success' : s === ST_PENDING || s === ST_REJECTED ? 'warning' : s === ST_EXPIRED ? 'danger' : 'info';
const statusText = (row) => {
  if (!row)
    return '';
  return row.displayStatus === ST_EXPIRED ? '已过期' : dictText(DICT_TYPE.YB_CHRONIC_STATUS, row.regStatus);
};
const validPeriod = (row) => {
  if (!row.validStart) return '—';
  return `${row.validStart} ~ ${row.longTerm ? '长期' : row.validEnd || ''}`;
};
const canCancelReg = (row) => row.regStatus === ST_VALID;
// ==================== 备案详情（只读，取数在 InsuranceChronicDetail 内） ====================
const regDetailVisible = ref(false);
const regDetailId = ref('');
const openRegDetail = (row) => {
  regDetailId.value = row.id;
  regDetailVisible.value = true;
};
// ==================== 终止待遇 ====================
const terminalReg = (row) => {
  ElMessageBox.prompt(`终止「${row.patientName}」的${row.diseaseName}待遇？`, '终止待遇', {
    inputPlaceholder: '终止原因（必填）',
    inputValidator: (v) => (v && v.trim() ? true : '终止原因不能为空'),
    type: 'warning'
  }).then(async ({value}) => {
    try {
      await cancelChronicReg({id: row.id, reason: value.trim()});
      ElMessage.success('已终止');
      await Promise.all([loadRegs(), loadSummary()]);
    } catch (error) {
      console.error('终止慢特病待遇失败', error);
    }
  }).catch(() => {});
};
// ==================== 病种目录 ====================
// 台账筛选里按病种过滤要带停用病种的历史单，候选这里单独捞全量（一次性，不是分页查询）
const catFilterOptions = ref([]);
const loadCatFilterOptions = async () => {
  try {
    const res = await getChronicCatalogList({pageNum: 1, pageSize: 200});
    catFilterOptions.value = res.data?.records || [];
  } catch (error) {
    console.error('加载病种筛选项失败', error);
  }
};
/** 待续备名单：点汇总卡片直接把台账筛成「有效但已过期」 */
const filterExpiredOnly = () => {
  regQuery.regStatus = undefined;
  regQuery.onlyExpired = true;
  regPage.pageNum = 1;
  loadRegs();
};
const filterPending = () => {
  regQuery.regStatus = ST_PENDING;
  regQuery.onlyExpired = false;
  regPage.pageNum = 1;
  loadRegs();
};
const expiringSoonCount = computed(() => regRows.value.filter((r) => r.regStatus === ST_VALID && r.remainDays != null && r.remainDays >= 0 && r.remainDays <= 30).length);
onMounted(async () => {
  dicts.value = await loadDictDataMap(CHRONIC_DICT_TYPES.join(','));
  // 「门诊慢特病病种目录」页的「看备案」跳过来时带 catalogId（sql/179 拆页后由路由参数承接，
  // 替代原先的页签内切 tab）
  const q = route.query.catalogId;
  if (q != null && q !== '')
    regQuery.catalogId = String(q);
  await Promise.all([loadRegs(), loadSummary(), loadCatFilterOptions()]);
});

// 操作列动作：按行给（同一页面不同状态/角色可用的动作数不同），内联/更多由 OpCell 按 3 个收口
const opActions = (row) => [
  {label: '详情', icon: View, type: 'primary', testid: `chronic-view-${row.regNo}`, on: () => openRegDetail(row)},
  {
    label: '终止待遇', icon: CircleClose, type: 'danger',
    show: canCancelReg(row) && (hasPerm('finance:insuranceChronic:audit') || hasPerm('finance:insuranceChronic:cancel')),
    testid: `chronic-cancel-${row.regNo}`, on: () => terminalReg(row)
  },
];
</script>
