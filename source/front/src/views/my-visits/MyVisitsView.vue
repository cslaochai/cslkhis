<template>
  <div class="my-visits-page">
    <el-tabs v-model="activeTab">
      <!-- 按患者：本人当日接诊清单，下班前逐个核对缺什么（默认视图） -->
      <el-tab-pane label="按患者" name="visit">
        <div v-loading="loading">
          <!-- 查询卡：就诊医生由后端按登录人收口，页面不提供医生/科室筛选 -->
          <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
            <el-form :inline="true" label-width="70px">
              <el-form-item label="就诊日期">
                <el-date-picker v-model="searchForm.visitDate" class="!w-40" data-testid="mv-date"
                                placeholder="就诊日期" type="date" value-format="YYYY-MM-DD"
                                @change="handleSearch"/>
              </el-form-item>
              <el-form-item label="病历状态">
                <el-select v-model="searchForm.recordStatus" class="!w-32" clearable data-testid="mv-record-status"
                           placeholder="全部" @change="handleSearch">
                  <el-option v-for="s in RECORD_STATUS_OPTIONS" :key="s.value" :label="s.label" :value="s.value"/>
                </el-select>
              </el-form-item>
              <el-form-item label="患者">
                <el-input v-model="searchForm.keyword" class="!w-56" clearable data-testid="mv-keyword"
                          placeholder="姓名 / 患者号 / 挂号单号" @keyup.enter="handleSearch"/>
              </el-form-item>
              <el-form-item class="ml-auto">
                <el-button :icon="Search" type="primary" @click="handleSearch">查询</el-button>
                <el-button :icon="Refresh" @click="handleReset">重置</el-button>
              </el-form-item>
            </el-form>
          </el-card>

          <el-card class="table-card" shadow="never">
            <el-table :data="rows" :height="tableMaxHeight" border data-testid="mv-table" stripe
                      @row-click="openRecord">
              <el-table-column align="center" label="序号" width="60">
                <template #default="{ row }">{{ row.sequenceNo ?? '—' }}</template>
              </el-table-column>
              <el-table-column label="患者" min-width="140">
                <template #default="{ row }">
                  <div class="font-medium text-slate-800">{{ row.patientName || '' }}</div>
                  <div class="font-mono text-xs text-slate-400">{{ row.patientNo || '' }}</div>
                </template>
              </el-table-column>
              <el-table-column align="center" label="性别/年龄" width="100">
                <template #default="{ row }">
                  <span class="text-xs text-slate-600">{{ genderText(row.gender) }} {{ row.age ?? '' }}</span>
                </template>
              </el-table-column>
              <el-table-column label="科室" min-width="110" prop="deptName" show-overflow-tooltip/>
              <el-table-column align="center" label="号别" width="80">
                <template #default="{ row }">{{ row.registTypeText || '—' }}</template>
              </el-table-column>
              <el-table-column align="center" label="状态" width="90">
                <template #default="{ row }">
                  <el-tag :type="queueTag(row.queueStatus)" effect="plain" size="small">
                    {{ row.queueStatusText || '' }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="就诊时间" width="150">
                <template #default="{ row }">
                  <span class="text-slate-600">{{ timeText(row.startTime) }}</span>
                </template>
              </el-table-column>
              <el-table-column label="诊断" min-width="150" show-overflow-tooltip>
                <template #default="{ row }">{{ row.diagnosisName || '—' }}</template>
              </el-table-column>
              <el-table-column align="center" label="病历" width="110">
                <template #default="{ row }">
                  <el-tag v-if="row.recordStatus" :type="recordStatusTagType(row.recordStatus)" effect="plain" size="small">
                    {{ row.recordStatusText || recordStatusText(row.recordStatus) }}
                  </el-tag>
                  <span v-else class="text-xs text-slate-400">未书写</span>
                </template>
              </el-table-column>
              <el-table-column align="center" label="处置" width="70">
                <template #default="{ row }">
                  <span :class="row.treatmentCount ? 'font-medium text-slate-800' : 'text-slate-400'">
                    {{ row.treatmentCount || 0 }}
                  </span>
                </template>
              </el-table-column>
              <el-table-column align="center" label="处方" width="70">
                <template #default="{ row }">
                  <span :class="row.prescriptionCount ? 'font-medium text-slate-800' : 'text-slate-400'">
                    {{ row.prescriptionCount || 0 }}
                  </span>
                </template>
              </el-table-column>
              <el-table-column fixed="right" label="操作" width="280">
                <template #default="{ row }">
                  <OpCell :actions="opActions(row)"/>
                </template>
              </el-table-column>
              <template #empty>
                <span class="text-slate-400">当天没有你接诊的患者</span>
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
      </el-tab-pane>

      <!-- 我开的处置：跨日期按处置单回溯（原独立菜单 9210000000000078001 已并入本页签） -->
      <el-tab-pane v-if="canViewTreatment" label="我开的处置" lazy name="treatment">
        <MyTreatmentAppliesView/>
      </el-tab-pane>
    </el-tabs>

    <!-- 病历只读回看：结诊后病历已定稿，这里不改任何字段 -->
    <el-dialog v-model="recordVisible" :title="recordTitle" data-testid="mv-record-dialog" top="5vh" width="820px">
      <div v-if="recordDetail" class="space-y-3 text-sm">
        <div class="flex flex-wrap items-center gap-3 rounded-md bg-slate-50 px-3 py-2 text-xs text-slate-600">
          <span class="font-mono">{{ recordDetail.recordNo }}</span>
          <span>{{ recordDetail.patientName }}</span>
          <span>{{ recordDetail.deptName }}</span>
          <span>就诊日期 {{ recordDetail.visitDate || '' }}</span>
          <el-tag :type="recordStatusTagType(recordDetail.recordStatus)" effect="plain" size="small">
            {{ recordStatusText(recordDetail.recordStatus) }}
          </el-tag>
          <el-tag v-if="Number(recordDetail.signStatus) === 1" effect="plain" size="small" type="success">已签名</el-tag>
          <el-tag v-else-if="Number(recordDetail.signStatus) === 2" effect="plain" size="small" type="danger">
            签名已失效
          </el-tag>
          <span v-if="recordDetail.submitTime" class="text-slate-400">
            提交 {{ timeText(recordDetail.submitTime) }}
          </span>
        </div>
        <div v-if="reworkTip" class="rounded-md border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-700">
          {{ reworkTip }}
        </div>
        <div v-for="f in recordFields" :key="f.key" class="border-b border-slate-100 pb-2">
          <div class="mb-1 text-xs font-medium text-slate-500">{{ f.label }}</div>
          <div class="whitespace-pre-wrap text-slate-800">{{ recordDetail[f.key] || '—' }}</div>
        </div>
        <div class="text-xs text-slate-400">
          共 {{ recordDetail.medicineCount || 0 }} 条用药 · {{ recordDetail.inspectionCount || 0 }} 条检查 ·
          {{ recordDetail.laboratoryCount || 0 }} 条检验
        </div>
      </div>
      <template #footer>
        <el-button v-if="recordDetail && canEditRecord(recordDetail)" type="primary"
                   @click="goModify(recordDetail)">
          去修改病历
        </el-button>
        <el-button @click="recordVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 我开的处置：复用医生站同一只读弹框，带患者范围 -->
    <DoctorWorkstationTreatmentList
        v-model="treatmentVisible" :patient-id="scopePatient.patientId" :patient-name="scopePatient.patientName"/>

    <!-- 申请更正：复用病历管理的申请弹框 -->
    <EmrCorrectionApplyDialog v-model="correctionVisible" :record="correctionRecord" @saved="loadData"/>
  </div>
</template>

<script setup>
/**
 * 我的就诊（门诊医生专属）—— 今天本人接诊患者的回看台账。
 *
 * 与 204「就诊总览」（门诊办看全科室运转）、207「门诊日志」（防保看传染病上报）的分工：
 * 本页是**医生视角**，只装本人当天接诊的人，一行带齐「病历 / 我开的处置 / 处方数」三个回看入口，
 * 外加质控退回整改与更正申请两个改病历的出口。
 * 数据医生由后端按登录人强制收口（MyVisitServiceImpl），页面不提供医生筛选。
 *
 * 页签：按患者（当日逐个核查）/ 我开的处置（跨日期按处置单回溯）。
 * 后者原来是独立菜单 9210000000000078001，产品复核后并入本页——同一对象两种查法不占两个菜单；
 * 菜单行保留 is_visible=0 只为承载权限码 opd:treatmentApply:myList（医生站按钮也用它）。
 */
import {computed, onMounted, ref} from 'vue';
import {useRouter} from 'vue-router';
import {Refresh, Search} from '@element-plus/icons-vue';
import {getMyVisitPage} from '@/api/myVisit';
import {getByRegistId} from '@/api/emr';
import OpCell from '@/components/his/OpCell.vue';
import DoctorWorkstationTreatmentList from '@/views/doctor-workstation/DoctorWorkstationTreatmentList.vue';
import MyTreatmentAppliesView from '@/views/treatment/MyTreatmentAppliesView.vue';
import EmrCorrectionApplyDialog from '@/views/medical-record/EmrCorrectionApplyDialog.vue';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {hasPerm} from '@/lib/perm';
import {RECORD_STATUS_OPTIONS, recordStatusTagType, recordStatusText} from '@/lib/recordStatus';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';

const router = useRouter();
// 两个页签是同一工作对象的两种查法：按患者（当日逐个核查）/ 按处置单（跨日期回溯执行进度）
const activeTab = ref('visit');
// 处置页签复用原「我开的处置」页面；没有该权限码的角色只看患者视图
const canViewTreatment = computed(() => hasPerm('opd:treatmentApply:myList'));
const loading = ref(false);
const rows = ref([]);
const pagination = ref({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, total: 0});
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight();

const today = () => {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
};
const searchForm = ref({visitDate: today(), recordStatus: null, keyword: ''});

const genderText = (v) => (Number(v) === 1 ? '男' : Number(v) === 2 ? '女' : '—');
const timeText = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '—');
const queueTag = (v) => (Number(v) === 3 ? 'warning' : Number(v) === 4 ? 'success' : 'info');

const buildParams = () => {
  const p = {pageNum: pagination.value.pageNum, pageSize: pagination.value.pageSize};
  const f = searchForm.value;
  if (f.visitDate) p.visitDate = f.visitDate;
  if (f.recordStatus !== null && f.recordStatus !== '') p.recordStatus = f.recordStatus;
  const kw = (f.keyword || '').trim();
  if (kw) p.keyword = kw;
  return p;
};

const loadData = async () => {
  loading.value = true;
  try {
    const res = await getMyVisitPage(buildParams());
    rows.value = res.data?.records || [];
    pagination.value.total = Number(res.data?.total || 0);
  } catch (err) {
    console.error('加载我的就诊失败:', err);
  } finally {
    loading.value = false;
  }
};

const handleSearch = () => {
  pagination.value.pageNum = 1;
  loadData();
};
const handleReset = () => {
  searchForm.value = {visitDate: today(), recordStatus: null, keyword: ''};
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

// ---------------- 病历只读回看 ----------------
const recordVisible = ref(false);
const recordDetail = ref(null);
// 整改要求/截止来自列表行（质控流转单快照），病历详情接口不带这两项
const reworkInfo = ref({requirement: '', deadline: ''});
const recordFields = [
  {key: 'chiefComplaint', label: '主诉'},
  {key: 'presentIllness', label: '现病史'},
  {key: 'pastHistory', label: '既往史'},
  {key: 'allergyHistory', label: '过敏史'},
  {key: 'generalCondition', label: '一般情况'},
  {key: 'diagnosis', label: '诊断'},
  {key: 'treatmentPlan', label: '处理意见'},
];
const recordTitle = computed(() => (recordDetail.value?.patientName
    ? `病历 · ${recordDetail.value.patientName}` : '病历'));
const reworkTip = computed(() => {
  const d = recordDetail.value;
  if (!d || Number(d.recordStatus) !== 5) return '';
  const parts = ['质控退回整改中'];
  if (reworkInfo.value.requirement) parts.push(`整改要求：${reworkInfo.value.requirement}`);
  if (reworkInfo.value.deadline) parts.push(`截止 ${String(reworkInfo.value.deadline).slice(0, 10)}`);
  return parts.join('，');
});

const openRecord = async (row) => {
  if (!row?.registId) return;
  reworkInfo.value = {requirement: row.reworkRequirement || '', deadline: row.reworkDeadline || ''};
  try {
    const res = await getByRegistId({registId: row.registId});
    if (!res.data) return;
    recordDetail.value = res.data;
    recordVisible.value = true;
  } catch (err) {
    console.error('加载病历失败:', err);
  }
};

const canEditRecord = (record) => {
  const status = Number(record?.recordStatus);
  // 待整改=5 直接可改；已批准待修改的更正单也算可改（后端授权闸认它）
  if (status === 5) return true;
  return [2, 3].includes(status) && Number(record?.correctionStatus) === 3;
};

const goModify = (record) => {
  // patientId 必带：医生站靠它选中患者，只给 registId 会停在空台
  router.push({
    path: '/doctor-workstation',
    query: {registId: record.registId, recordId: record.id, patientId: record.patientId},
  });
};

// ---------------- 我开的处置 ----------------
const treatmentVisible = ref(false);
const scopePatient = ref({patientId: null, patientName: ''});
const openTreatment = (row) => {
  scopePatient.value = {patientId: row.patientId, patientName: row.patientName};
  treatmentVisible.value = true;
};

// ---------------- 申请更正 ----------------
const correctionVisible = ref(false);
const correctionRecord = ref(null);
const openCorrection = (row) => {
  correctionRecord.value = {
    id: row.recordId,
    recordNo: row.recordNo,
    patientName: row.patientName,
  };
  correctionVisible.value = true;
};

const opActions = (row) => [
  {key: 'record', label: '病历', show: !!row.recordId, on: () => openRecord(row)},
  {
    // 还没写病历/正在接诊的号，台账点不动，这里给一条直通医生站的路
    key: 'workstation',
    label: Number(row.recordId) ? '去接诊' : '去书写',
    show: (!row.recordId || [2, 3].includes(Number(row.queueStatus)))
        && hasPerm('opd:doctorWorkstation:add'),
    on: () => goModify({registId: row.registId, id: row.recordId, patientId: row.patientId}),
  },
  {
    // 处置数只做列上的数字提示，按钮常显——医生来这就是要看「我给这个病人开了什么」
    key: 'treatment',
    label: '我开的处置',
    show: !!row.registId && hasPerm('opd:treatmentApply:myList'),
    on: () => openTreatment(row),
  },
  {
    // 质控退回 → 直接进医生站改；不再要求走更正审批（退回本身就是授权）
    key: 'rework',
    label: '整改',
    type: 'danger',
    show: Number(row.recordStatus) === 5,
    on: () => goModify({registId: row.registId, id: row.recordId, patientId: row.patientId}),
  },
  {
    // 已定稿病历要改，只能走更正申请；在途单未结时按钮不出现，避免撞「同一病历在途单唯一」
    key: 'correct',
    label: '申请更正',
    show: [2, 3].includes(Number(row.recordStatus)) && !row.correctionId && hasPerm('emr:correction:apply'),
    on: () => openCorrection(row),
  },
  {
    key: 'correct-view',
    label: '更正进度',
    show: [2, 3].includes(Number(row.recordStatus)) && !!row.correctionId,
    on: () => router.push('/medical-record-correction'),
  },
];

onMounted(loadData);
</script>
