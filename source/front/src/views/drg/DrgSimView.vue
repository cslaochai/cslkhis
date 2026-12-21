<template>
  <div>
    <!-- 版本切换：3.0 为官方机读规则；2.0 规则为院内推导，仅用于内部测算 -->
    <div class="flex items-center gap-2 mb-3">
      <span class="text-sm text-gray-500">分组方案版本</span>
      <el-select v-model="version" clearable placeholder="版本" style="width: 150px" @change="onVersionChange">
        <el-option label="chs-drg-2.0" value="chs-drg-2.0"/>
        <el-option label="3.0" value="3.0"/>
      </el-select>
      <el-tag v-if="health && (health.ruleSource !== 'OFFICIAL' || !health.verified)" type="warning" size="small">
        规则来源 {{ health.ruleSource || '未知' }}｜{{ health.verified ? '已复核' : '未复核' }}，用于院内预判，正式结算以医保端结果为准
      </el-tag>
    </div>

    <!-- 方案口径提示：说明"会差在哪"，而不是否定这页的用途 -->
    <el-alert v-if="health?.warnings?.length" class="mb-3" :closable="false" show-icon type="warning"
              :title="`方案 ${health.version} 有 ${health.warnings.length} 项口径提示（院内预判可用，最终以医保结算为准）`">
      <template #default>
        <ul class="text-xs leading-5">
          <li v-for="w in health.warnings" :key="w">· {{ w }}</li>
        </ul>
      </template>
    </el-alert>

    <!-- 汇总卡 -->
    <div class="grid grid-cols-4 gap-3 mb-3">
      <div class="bg-white rounded-lg border border-gray-100 p-4 shadow-sm" data-testid="drg-stat-total">
        <p class="text-xs text-gray-500">已模拟病案</p>
        <p class="text-2xl font-semibold mt-1 text-blue-600">{{ stat?.total ?? '' }}</p>
      </div>
      <div class="bg-white rounded-lg border border-gray-100 p-4 shadow-sm" data-testid="drg-stat-grouped">
        <p class="text-xs text-gray-500">已入组 / 未入组 / 歧义</p>
        <p class="text-2xl font-semibold mt-1 text-green-600">
          {{ stat?.grouped ?? '' }} <span class="text-sm text-gray-400">/</span>
          <span class="text-lg text-gray-500">{{ stat?.ungrouped ?? '' }}</span>
          <span class="text-sm text-gray-400">/</span>
          <span class="text-lg text-amber-600">{{ stat?.ambiguous ?? '' }}</span></p>
      </div>
      <div class="bg-white rounded-lg border border-gray-100 p-4 shadow-sm" data-testid="drg-stat-profit">
        <p class="text-xs text-gray-500">入组结余合计</p>
        <p class="text-2xl font-semibold mt-1 text-green-600">¥{{ Number(stat?.totalProfit || 0).toLocaleString() }}</p>
      </div>
      <div class="bg-white rounded-lg border border-gray-100 p-4 shadow-sm" data-testid="drg-stat-overrun">
        <p class="text-xs text-gray-500">超支合计</p>
        <p class="text-2xl font-semibold mt-1 text-red-600">¥{{ Number(stat?.totalOverrun || 0).toLocaleString() }}</p>
      </div>
    </div>

    <!-- 可模拟首页：只列主诊断已编码的病案，在院病例也可预判（出院前就是靠这批） -->
    <div class="bg-white rounded-lg border border-gray-100 p-4 shadow-sm mb-3">
      <div class="flex items-center gap-2 mb-3">
        <p class="text-sm font-medium">待测算病例（主诊断已编码，最近 50 条）</p>
        <el-button v-perm="'report:drg:sim'" :icon="VideoPlay" :loading="batchLoading" class="ml-auto"
                   data-testid="drg-batch-btn" plain size="small" type="primary" @click="runBatch">批量模拟
        </el-button>
      </div>
      <el-table :data="summaries" border data-testid="drg-summary-table" max-height="320" stripe>
        <el-table-column align="center" label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.dischargeTime ? 'info' : 'primary'" size="small">
              {{ row.dischargeTime ? '已出院' : '在院' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="患者" prop="patientName" width="100"/>
        <el-table-column label="科室" prop="deptName" show-overflow-tooltip width="110"/>
        <el-table-column label="主诊断" min-width="180">
          <template #default="{ row }">
            <span v-if="row.mainDiagCode">{{ row.mainDiagCode }} {{ row.mainDiagName || '' }}</span>
            <el-tag v-else size="small" type="warning">编码缺失，需补录</el-tag>
          </template>
        </el-table-column>
        <el-table-column align="center" label="手术" prop="isSurgery" width="70">
          <template #default="{ row }">{{ row.isSurgery === 1 ? '是' : '否' }}</template>
        </el-table-column>
        <el-table-column label="已模拟入组" prop="simDrgCode" width="110">
          <template #default="{ row }">
            <span v-if="row.simDrgCode" :class="profitColor(row.simProfit)">{{ row.simDrgCode }}</span>
            <span v-else class="text-gray-400">未模拟</span>
          </template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="90">
          <template #default="{ row }">
            <el-button :icon="DataAnalysis" v-perm="'report:drg:sim'" link type="primary" @click="openSim(row)">模拟</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 结果列表 -->
    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <el-form :model="query" inline @submit.prevent>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" clearable placeholder="患者 / DRG 组" style="width: 180px"
                    @keyup.enter="query.pageNum = 1; loadList()"/>
        </el-form-item>
        <el-form-item label="入组状态">
          <el-select v-model="query.simStatus" :fit-input-width="false" clearable placeholder="入组状态"
                     style="width: 130px">
            <el-option v-for="d in simDict" :key="d.dictValue" :label="d.dictLabel" :value="Number(d.dictValue)"/>
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button :icon="Search" type="primary" @click="query.pageNum = 1; loadList()">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card class="table-card" shadow="never">
      <div class="flex items-center gap-2 mb-2 text-xs text-gray-500">
        <span>支付标准 = 权重 × 费率</span>
        <span v-if="rate" class="text-gray-700">当前费率 <b>{{ Number(rate).toLocaleString() }}</b> 元/权重</span>
        <span v-else class="text-red-500">费率未配置，支付标准与盈亏不计算</span>
      </div>
      <el-table v-loading="loading" :data="rows" :height="tableMaxHeight" data-testid="drg-result-table" stripe>
        <el-table-column label="患者" prop="patientName" width="100"/>
        <el-table-column label="主诊断" min-width="170" show-overflow-tooltip>
          <template #default="{ row }">{{ row.mainDiagCode }} {{ row.mainDiagName || '' }}</template>
        </el-table-column>
        <el-table-column align="center" label="手术" prop="isSurgery" width="60">
          <template #default="{ row }">{{ row.isSurgery === 1 ? '是' : '否' }}</template>
        </el-table-column>
        <el-table-column align="center" label="天数" prop="inpatientDays" width="60"/>
        <el-table-column align="center" label="版本" prop="version" width="60"/>
        <el-table-column label="DRG 组" prop="drgCode" width="90">
          <template #default="{ row }">
            <el-tag :type="simTag(row.simStatus)" size="small">{{ row.drgCode }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column align="right" label="权重" prop="weight" width="70">
          <template #default="{ row }">{{ row.weight ?? '' }}</template>
        </el-table-column>
        <el-table-column align="right" label="支付标准" prop="payStandard" width="95">
          <template #default="{ row }">{{ row.payStandard ?? '' }}</template>
        </el-table-column>
        <el-table-column align="right" label="实际费用" prop="actualAmount" width="95"/>
        <el-table-column align="right" label="盈亏" width="95">
          <template #default="{ row }">
            <span v-if="row.profitAmount != null" :class="profitColor(row.profitAmount)">
              {{ Number(row.profitAmount) >= 0 ? '+' : '' }}{{ Number(row.profitAmount).toLocaleString() }}</span>
            <span v-else class="text-gray-400">—</span>
          </template>
        </el-table-column>
        <el-table-column label="命中规则" min-width="200" prop="ruleNote" show-overflow-tooltip/>
      </el-table>
      <div ref="footerRef" class="list-footer flex items-center justify-end">
        <el-pagination v-model:current-page="query.pageNum" :page-size="query.pageSize" :total="total"
                       layout="total, prev, pager, next" @current-change="loadList"/>
      </div>
    </el-card>

    <!-- 组表 -->
    <div class="bg-white rounded-lg border border-gray-100 p-4 shadow-sm">
      <p class="text-sm font-medium mb-3">DRG 细分组目录（{{ version || '未配置版本' }} 分组方案；权重与支付标准由统筹区医保局下发，未下发处显示
        —）</p>
      <el-table :data="groups" border data-testid="drg-group-table" max-height="280" stripe>
        <el-table-column label="组编码" prop="drgCode" width="90"/>
        <el-table-column align="center" label="类型" width="90">
          <template #default="{ row }">
            <el-tag v-if="row.rowKind === 1" size="small" type="warning">歧义档</el-tag>
            <el-tag v-else-if="row.rowKind === 2" size="small" type="info">未入组占位</el-tag>
            <span v-else class="text-gray-400">—</span>
          </template>
        </el-table-column>
        <el-table-column label="组名称" min-width="240" prop="drgName" show-overflow-tooltip/>
        <el-table-column align="center" label="MDC" prop="mdcCode" width="70"/>
        <el-table-column align="center" label="ADRG" prop="adrgCode" width="80"/>
        <el-table-column align="right" label="权重" prop="weight" width="80">
          <template #default="{ row }">{{ row.weight ?? '' }}</template>
        </el-table-column>
        <el-table-column align="right" label="支付标准(元)" prop="payStandard" width="110">
          <template #default="{ row }">{{ row.payStandard ?? '' }}</template>
        </el-table-column>
        <el-table-column label="来源" min-width="160" prop="source" show-overflow-tooltip/>
      </el-table>
    </div>

    <!-- 模拟弹窗：拆到 DrgSimEdit，页面只管开关与递参 -->
    <DrgSimEdit v-model="simVisible" :row="simRow" :version="version" :sim-dict="simDict" @saved="loadSummary"/>
  </div>
</template>

<script setup>
import {onMounted, reactive, ref} from 'vue';
import {ElMessage} from 'element-plus';
import {DataAnalysis, Refresh, Search, VideoPlay} from '@element-plus/icons-vue'
import {drgGroupList, drgResultListPage, drgSchemeHealth, drgSimulateBatch, drgSummaryList, drgWeightRate} from '@/api/drg';
import {getDictDataMapList, getDrgDefaultVersion} from '@/api/system';
import DrgSimEdit from './DrgSimEdit.vue';
import {DICT_TYPE} from '@/lib/dict-cache';
import {DEFAULT_PAGE_SIZE} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import {profitColor, simTag} from '@/lib/drg';

const simDict = ref([]);
const loadDicts = async () => {
  try {
    const res = await getDictDataMapList(`${DICT_TYPE.DRG_SIM_STATUS}`);
    simDict.value = res?.data?.[DICT_TYPE.DRG_SIM_STATUS] || [];
  } catch (e) {
    console.error('加载字典失败', e);
  }
};
// ---------------- 版本切换 ----------------
const version = ref('');
const onVersionChange = () => {
  loadHealth();
  loadSummary();
  loadList();
  loadGroups();
};
// ---------------- 方案健康检查 ----------------
const health = ref(null);
const loadHealth = async () => {
  try {
    const res = await drgSchemeHealth(version.value);
    health.value = res?.data || null;
  } catch (e) {
    console.error('加载方案健康检查失败', e);
  }
};
// ---------------- 费率（支付标准 = 权重 × 费率，费率取系统参数 drg.rate） ----------------
const rate = ref('');
const loadRate = async () => {
  try {
    const res = await drgWeightRate();
    rate.value = res?.data?.rate || '';
  } catch (e) {
    console.error('加载 DRG 费率失败', e);
  }
};
// ---------------- 汇总 + 可模拟首页 ----------------
const summaries = ref([]);
const stat = ref(null);
const loadSummary = async () => {
  try {
    const res = await drgSummaryList(50, version.value);
    summaries.value = res?.data?.rows || [];
    stat.value = res?.data?.stat || null;
  } catch (e) {
    console.error('加载首页列表失败', e);
  }
};
// ---------------- 模拟弹窗（补 ICD）：表单与模拟逻辑拆到 DrgSimEdit，页面只管开关与递参 ----------------
const simVisible = ref(false);
const simRow = ref(null);
const openSim = (row) => {
  simRow.value = row;
  simVisible.value = true;
};
// ---------------- 批量 ----------------
const batchLoading = ref(false);
const runBatch = async () => {
  batchLoading.value = true;
  try {
    await drgSimulateBatch({version: version.value});
    ElMessage.success('批量模拟完成（主诊断编码为空的行已跳过）');
    loadSummary();
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */ {

  } finally {
    batchLoading.value = false;
  }
};
// ---------------- 结果列表 ----------------
const loading = ref(false);
const rows = ref([]);
const total = ref(0);
const query = reactive({keyword: '', simStatus: null, pageNum: 1, pageSize: DEFAULT_PAGE_SIZE});
// 两卡式列表页：表格只设最大高度，超高内部滚动（口径参照 views/system/user/UserView.vue）
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight();
const loadList = async () => {
  loading.value = true;
  try {
    const res = await drgResultListPage({
      keyword: query.keyword.trim() || undefined,
      simStatus: query.simStatus ?? undefined,
      version: version.value,
      pageNum: query.pageNum, pageSize: query.pageSize,
    });
    rows.value = res?.data?.records || [];
    total.value = Number(res?.data?.total || 0);
  } catch (e) {
    console.error('加载结果失败', e);
  } finally {
    loading.value = false;
  }
};
const reset = () => {
  query.keyword = '';
  query.simStatus = null;
  query.pageNum = 1;
  loadList();
};
// ---------------- 组表 ----------------
const groups = ref([]);
const loadGroups = async () => {
  try {
    const res = await drgGroupList(version.value);
    groups.value = res?.data || [];
  } catch (e) {
    console.error('加载组表失败', e);
  }
};
onMounted(async () => {
  // 初始版本跟随系统参数配置（参数配置 → DRG 分组方案），下拉仍可按需临时切换查询版本
  try {
    const res = await getDrgDefaultVersion();
    if (res.code === 200 && res.data?.dbVersion) {
      version.value = res.data.dbVersion;
    }
  } catch (e) {
    console.error('加载 DRG 默认版本失败', e);
  }
  loadDicts();
  loadRate();
  loadHealth();
  loadSummary();
  loadList();
  loadGroups();
});
</script>
