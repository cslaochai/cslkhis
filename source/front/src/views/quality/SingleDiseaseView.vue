<template>
  <div class="space-y-6">
    <!-- 总览条：口径与列表同源（服务端复算），只做加权汇总，不另算业务指标 -->
    <div class="rounded-lg border border-slate-200 bg-white px-4 py-3 shadow-sm">
      <div class="grid grid-cols-3 gap-3 lg:grid-cols-6">
        <div v-for="c in summaryCards" :key="c.label" class="text-center">
          <p class="text-xl font-bold leading-tight text-slate-800">{{ c.value }}</p>
          <p class="mt-0.5 text-xs text-slate-500">{{ c.label }}</p>
        </div>
      </div>
    </div>

    <el-tabs v-model="activeTab" :class="{'tabs-header-hidden': !!only}">
      <!-- 病种指标 -->
      <el-tab-pane label="病种指标" name="metrics">
        <el-card class="table-card" shadow="never">
          <el-table v-loading="metricLoading" :data="metricPage.records" data-testid="sd-metrics-table" data-fill-table :height="tableMaxHeight">
            <el-table-column label="编码" prop="diseaseCode" width="110"/>
            <el-table-column label="病种" min-width="200" prop="diseaseName" show-overflow-tooltip/>
            <el-table-column data-testid="sd-col-cases" label="纳入例数" width="100">
              <template #default="{ row }">{{ row.caseCount }}</template>
            </el-table-column>
            <el-table-column align="right" label="治愈例数" width="100">
              <template #default="{ row }">{{ row.curedCount }}</template>
            </el-table-column>
            <el-table-column label="治愈率" width="100">
              <template #default="{ row }" data-testid="sd-col-cure">{{ pct(row.cureRate) }}</template>
            </el-table-column>
            <el-table-column align="right" label="死亡例数" width="100">
              <template #default="{ row }">{{ row.deathCount }}</template>
            </el-table-column>
            <el-table-column label="死亡率" width="100">
              <template #default="{ row }">{{ pct(row.deathRate) }}</template>
            </el-table-column>
            <el-table-column label="平均住院日" width="110">
              <template #default="{ row }" data-testid="sd-col-los">{{ row.avgInpatientDays }}</template>
            </el-table-column>
            <el-table-column label="平均费用" width="130">
              <template #default="{ row }" data-testid="sd-col-fee">{{ money(row.avgTotalAmount) }}</template>
            </el-table-column>
            <el-table-column label="质控通过" width="100">
              <template #default="{ row }">{{ row.qcPassedCount }}/{{ row.caseCount }}</template>
            </el-table-column>
          </el-table>
          <el-pagination v-model:current-page="metricQuery.pageNum" v-model:page-size="metricQuery.pageSize"
                         :page-sizes="PAGE_SIZES" :total="metricPage.total" class="mt-3 justify-end"
                         data-testid="sd-metrics-pagination" layout="total, sizes, prev, pager, next"
                         @current-change="loadMetricPage" @size-change="onMetricSizeChange"/>
        </el-card>
      </el-tab-pane>

      <!-- 病种目录 -->
      <el-tab-pane label="病种目录" name="diseases">
        <el-card class="query-card mb-3" shadow="never">
          <div class="query-grid-wrap">
            <el-form class="query-grid" label-width="70px">
              <el-form-item label="关键词">
                <el-input v-model="diseaseQuery.keyword" clearable data-testid="sd-disease-keyword"
                          placeholder="病种编码 / 名称 / ICD 前缀" @keyup.enter="doDiseaseSearch"/>
              </el-form-item>
            </el-form>
            <div class="query-grid-ops flex items-start gap-2">
              <el-button v-perm="'qc:singleDisease:add'" data-testid="sd-disease-add" type="primary"
                         @click="openDiseaseDlg()">新增病种
              </el-button>
              <el-button data-testid="sd-disease-search" type="primary" @click="doDiseaseSearch">查询</el-button>
              <el-button @click="resetDiseaseSearch">重置</el-button>
            </div>
          </div>
        </el-card>
        <el-card class="table-card" shadow="never">
          <el-table v-loading="diseaseLoading" :data="diseasePage.records" data-testid="sd-disease-table" data-fill-table :height="tableMaxHeight">
            <el-table-column label="编码" prop="diseaseCode" width="110"/>
            <el-table-column label="病种名称" min-width="240" prop="diseaseName" show-overflow-tooltip/>
            <el-table-column label="纳入 ICD 前缀" prop="icd10Prefix" width="140"/>
            <el-table-column label="已纳入" prop="caseCount" width="100"/>
            <el-table-column label="备注" min-width="200" prop="remark" show-overflow-tooltip/>
            <el-table-column fixed="right" label="操作" width="200">
              <template #default="{ row }">
                <el-button :icon="Edit" v-perm="'qc:singleDisease:add'" data-testid="sd-disease-edit" link type="primary"
                           @click.stop="openDiseaseDlg(row)">编辑
                </el-button>
                <el-button :icon="Search" v-perm="'qc:singleDisease:edit'" data-testid="sd-auto-enroll" link type="success"
                           @click.stop="doAutoEnroll(row)">自动扫描
                </el-button>
                <el-button :icon="Delete" v-perm="'qc:singleDisease:add'" data-testid="sd-disease-del" link type="danger"
                           @click.stop="doDeleteDisease(row)">删除
                </el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-pagination v-model:current-page="diseaseQuery.pageNum" v-model:page-size="diseaseQuery.pageSize"
                         :page-sizes="PAGE_SIZES" :total="diseasePage.total" class="mt-3 justify-end"
                         data-testid="sd-disease-pagination" layout="total, sizes, prev, pager, next"
                         @current-change="loadDiseasePage" @size-change="onDiseaseSizeChange"/>
        </el-card>
      </el-tab-pane>

      <!-- 病例列表 -->
      <el-tab-pane label="病例列表" name="cases">
        <el-card class="query-card mb-3" shadow="never">
          <div class="query-grid-wrap">
            <el-form class="query-grid" label-width="70px">
              <el-form-item label="病种">
                <el-select v-model="caseQuery.diseaseId" clearable data-testid="sd-disease-filter" placeholder="全部病种">
                  <el-option v-for="d in diseases" :key="d.id" :label="d.diseaseName" :value="d.id"/>
                </el-select>
              </el-form-item>
              <el-form-item label="质控状态">
                <el-select v-model="caseQuery.qcStatus" clearable data-testid="sd-qc-filter" placeholder="全部">
                  <el-option v-for="(t, k) in QC_STATUS_TEXT" :key="k" :label="t" :value="Number(k)"/>
                </el-select>
              </el-form-item>
              <el-form-item label="上报状态">
                <el-select v-model="caseQuery.reportStatus" clearable data-testid="sd-report-filter" placeholder="全部">
                  <el-option :value="0" label="未上报"/>
                  <el-option :value="1" label="已上报"/>
                </el-select>
              </el-form-item>
              <el-form-item label="关键词">
                <el-input v-model="caseQuery.keyword" clearable data-testid="sd-keyword"
                          placeholder="患者姓名 / 病例编号" @keyup.enter="doSearch"/>
              </el-form-item>
            </el-form>
            <div class="query-grid-ops flex items-start gap-2">
              <el-button v-perm="'qc:singleDisease:edit'" data-testid="sd-enroll" type="primary" @click="openEnroll">
                手工纳入
              </el-button>
              <el-button data-testid="sd-search" type="primary" @click="doSearch">查询</el-button>
              <el-button @click="resetSearch">重置</el-button>
            </div>
          </div>
        </el-card>

        <el-card class="table-card" shadow="never">
          <el-table v-loading="loading" :data="casePage.records" data-testid="sd-case-table" data-fill-table :height="tableMaxHeight">
            <el-table-column label="病例编号" prop="caseNo" width="170"/>
            <el-table-column label="病种" prop="diseaseName" width="190" show-overflow-tooltip/>
            <el-table-column label="患者" prop="patientName" width="90"/>
            <el-table-column label="主诊断编码" prop="mainDiagnosisCode" width="110"/>
            <el-table-column label="主诊断" min-width="140" prop="mainDiagnosisName" show-overflow-tooltip/>
            <el-table-column label="住院日" prop="inpatientDays" width="80"/>
            <el-table-column label="费用" width="110">
              <template #default="{ row }">{{ money(row.totalAmount) }}</template>
            </el-table-column>
            <el-table-column label="疗效" width="70">
              <template #default="{ row }">{{ row.curativeEffect ? CURATIVE[row.curativeEffect] : '' }}</template>
            </el-table-column>
            <el-table-column label="质控" width="80">
              <template #default="{ row }">
                <el-tooltip :content="row.qcIssues || ''" :disabled="!row.qcIssues">
                  <el-tag :type="QC_TAG[row.qcStatus]" data-testid="sd-row-qc" size="small">
                    {{ QC_STATUS_TEXT[row.qcStatus] }}
                  </el-tag>
                </el-tooltip>
              </template>
            </el-table-column>
            <el-table-column label="上报" width="80">
              <template #default="{ row }">
                <el-tag :type="row.reportStatus === 1 ? 'success' : 'info'" size="small">
                  {{ row.reportStatus === 1 ? '已上报' : '未上报' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column fixed="right" label="操作" width="160">
              <template #default="{ row }">
                <el-button :icon="CircleCheck" v-if="row.qcStatus === 0 || row.qcStatus === 2" v-perm="'qc:singleDisease:edit'"
                           data-testid="sd-qc" link type="primary" @click.stop="openQc(row)">质控
                </el-button>
                <el-button :icon="CircleCheck" v-if="row.qcStatus === 1 && row.reportStatus === 0" v-perm="'qc:singleDisease:edit'"
                           data-testid="sd-report" link type="success" @click.stop="doReport(row)">上报
                </el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-pagination v-model:current-page="caseQuery.pageNum" v-model:page-size="caseQuery.pageSize" :page-sizes="PAGE_SIZES"
                         :total="casePage.total" class="mt-3 justify-end" data-testid="sd-pagination"
                         layout="total, sizes, prev, pager, next" @current-change="loadCases" @size-change="onSizeChange"/>
        </el-card>
      </el-tab-pane>
    </el-tabs>

    <!-- 病种维护 -->
    <SingleDiseaseEdit v-model="diseaseDlg" :row="diseaseRow" @saved="refreshDisease"/>

    <!-- 手工纳入 -->
    <SingleDiseaseEnrollAdd v-model="enrollDlg" :diseases="diseases" @saved="refreshCaseAndMetrics"/>

    <!-- 质控 -->
    <SingleDiseaseQcEdit v-model="qcDlg" :row="qcRow" :curative="CURATIVE" @saved="refreshCaseAndMetrics"/>
  </div>
</template>

<script setup>
/**
 * 单病种质控（M4，挂在「专项质控」页签下）
 *
 * 链路：病种目录（ICD 前缀纳入）→ 病例纳入（首页快照，自动扫描/手工）→ 质控判级 → 上报打标 → 病种指标。
 * 指标口径：治愈率=治愈/纳入；死亡率=死亡/纳入；平均住院日/费用按纳入例数，服务端复算；顶部总览只做加权汇总。
 */
import {computed, onMounted, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import SingleDiseaseEdit from './SingleDiseaseEdit.vue';
import SingleDiseaseEnrollAdd from './SingleDiseaseEnrollAdd.vue';
import SingleDiseaseQcEdit from './SingleDiseaseQcEdit.vue';
import {
  autoEnroll,
  deleteDisease,
  getMetrics,
  listCasePage,
  listDiseasePage,
  listDiseases,
  listMetricPage,
  reportCase,
} from '@/api/singleDisease';
import {CircleCheck, Delete, Edit, Search} from '@element-plus/icons-vue'
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';

const {tableMaxHeight} = useTableMaxHeight({anchor: 'auto'});

const CURATIVE = {1: '治愈', 2: '好转', 3: '未愈', 4: '死亡', 5: '其他'};
const QC_STATUS_TEXT = {0: '待质控', 1: '通过', 2: '异常'};
const QC_TAG = {0: 'info', 1: 'success', 2: 'danger'};
const ENROLL_WAY = {1: '自动扫描', 2: '手工纳入'};
// only：专项质控把三个页签平铺到自己那一行里，本组件只渲染其中一段，自己的页签行藏掉
const props = defineProps({only: {type: String, default: null}});
const activeTab = ref(props.only || 'metrics');
const diseases = ref([]);
// 顶部总览的数据源：全量指标（分母是全院纳入例数，必须全量算），与表格分页不是同一份
const metrics = ref([]);
const metricQuery = ref({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE});
const metricPage = ref({records: [], total: 0});
const metricLoading = ref(false);
const diseaseQuery = ref({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, keyword: ''});
const diseasePage = ref({records: [], total: 0});
const diseaseLoading = ref(false);
const casePage = ref({records: [], total: 0});
const caseQuery = ref({
  pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, diseaseId: null,
  qcStatus: null, reportStatus: null, keyword: ''
});
const loading = ref(false);

// 顶部总览：按病种指标加权汇总（分母为纳入例数，不做二次业务计算）
const summaryCards = computed(() => {
  const rows = metrics.value || [];
  const total = rows.reduce((s, r) => s + Number(r.caseCount || 0), 0);
  const weight = (pick) => total === 0 ? 0 : rows.reduce((s, r) => s + Number(pick(r) || 0) * Number(r.caseCount || 0), 0) / total;
  const qcPassed = rows.reduce((s, r) => s + Number(r.qcPassedCount || 0), 0);
  return [
    {label: '纳入病种', value: rows.length},
    {label: '纳入病例', value: total},
    {label: '质控通过率', value: total === 0 ? '—' : (qcPassed / total * 100).toFixed(1) + '%'},
    {label: '治愈率', value: total === 0 ? '—' : (weight(r => r.cureRate) * 100).toFixed(1) + '%'},
    {label: '平均住院日', value: total === 0 ? '—' : weight(r => r.avgInpatientDays).toFixed(2)},
    {label: '平均费用', value: total === 0 ? '—' : money(weight(r => r.avgTotalAmount))}
  ];
});

const loadAll = async () => {
  const [d, m] = await Promise.all([listDiseases(), getMetrics()]);
  diseases.value = d?.data || [];
  metrics.value = m?.data || [];
};
// 病种目录 / 病种指标都是服务端分页：目录是长期维护的清单，指标按病种逐行，行数都会长
const loadDiseasePage = async () => {
  diseaseLoading.value = true;
  try {
    const res = await listDiseasePage(diseaseQuery.value);
    diseasePage.value = res?.data || {records: [], total: 0};
  } finally {
    diseaseLoading.value = false;
  }
};
const loadMetricPage = async () => {
  metricLoading.value = true;
  try {
    const res = await listMetricPage(metricQuery.value);
    metricPage.value = res?.data || {records: [], total: 0};
  } finally {
    metricLoading.value = false;
  }
};
const doDiseaseSearch = () => {
  diseaseQuery.value.pageNum = 1;
  loadDiseasePage();
};
const resetDiseaseSearch = () => {
  diseaseQuery.value.keyword = '';
  diseaseQuery.value.pageNum = 1;
  loadDiseasePage();
};
const onDiseaseSizeChange = () => {
  diseaseQuery.value.pageNum = 1;
  loadDiseasePage();
};
const onMetricSizeChange = () => {
  metricQuery.value.pageNum = 1;
  loadMetricPage();
};
const loadCases = async () => {
  loading.value = true;
  try {
    const res = await listCasePage(caseQuery.value);
    casePage.value = res?.data || {records: [], total: 0};
  } finally {
    loading.value = false;
  }
};
onMounted(async () => {
  // 被专项质控接管页签时只拉自己那一段（总览条的分母是全量指标，仍要 loadAll）
  if (props.only) {
    await loadAll();
    if (props.only === 'metrics') await loadMetricPage();
    else if (props.only === 'diseases') await loadDiseasePage();
    else if (props.only === 'cases') await loadCases();
    return;
  }
  await Promise.all([loadAll(), loadDiseasePage(), loadMetricPage(), loadCases()]);
});

const doSearch = () => {
  caseQuery.value.pageNum = 1;
  loadCases();
};
const resetSearch = () => {
  caseQuery.value = {
    pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, diseaseId: null,
    qcStatus: null, reportStatus: null, keyword: ''
  };
  loadCases();
};
const onSizeChange = () => {
  caseQuery.value.pageNum = 1;
  loadCases();
};

// ---------------- 目录维护 ----------------
const diseaseDlg = ref(false);
const diseaseRow = ref(null);
const openDiseaseDlg = (d) => {
  diseaseRow.value = d || null;
  diseaseDlg.value = true;
};
const doDeleteDisease = (d) => {
  ElMessageBox.confirm(`删除病种「${d.diseaseName}」？（已纳入病例的病种会被拒绝）`, '删除', {type: 'warning'})
      .then(async () => {
        const res = await deleteDisease(d.id);
        if (res?.code === 200) {
          ElMessage.success('已删除');
          refreshDisease();
        }
      }).catch(() => {
  });
};
// ---------------- 纳入 ----------------
const enrollDlg = ref(false);
const openEnroll = () => {
  enrollDlg.value = true;
};
// 纳入/质控保存后：病例列表、病种指标与目录的「已纳入」都要刷新
const refreshCaseAndMetrics = () => {
  loadAll();
  loadCases();
  loadDiseasePage();
  loadMetricPage();
};
// 目录增删改后：下拉与分页表格一起刷
const refreshDisease = () => {
  loadAll();
  loadDiseasePage();
};
const doAutoEnroll = (d) => {
  ElMessageBox.confirm(`按 ICD 前缀「${d.icd10Prefix}」扫描全部出院首页并自动纳入「${d.diseaseName}」？`, '自动扫描', {type: 'info'})
      .then(async () => {
        const res = await autoEnroll({diseaseId: d.id});
        if (res?.code === 200) {
          const r = res.data || {};
          ElMessage.success(`扫描 ${r.scanned} 份，纳入 ${r.enrolled}，跳过 ${(r.skipped || []).length}`);
          refreshCaseAndMetrics();
        }
      }).catch(() => {
  });
};
// ---------------- 质控 / 上报 ----------------
const qcDlg = ref(false);
const qcRow = ref(null);
const openQc = (row) => {
  qcRow.value = row;
  qcDlg.value = true;
};
const doReport = (row) => {
  ElMessageBox.confirm(`上报病例「${row.caseNo}」？（质控通过才可上报）`, '上报', {type: 'info'})
      .then(async () => {
        const res = await reportCase(row.id);
        if (res?.code === 200) {
          ElMessage.success('已上报');
          loadCases();
        }
      }).catch(() => {
  });
};
const pct = (v) => (Number(v || 0) * 100).toFixed(1) + '%';
const money = (v) => '¥' + Number(v || 0).toLocaleString('zh-CN', {minimumFractionDigits: 2, maximumFractionDigits: 2});
</script>
