<template>
  <div v-loading="loading" class="space-y-4">
    <!-- 筛选 -->
    <div class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
      <div class="flex flex-wrap items-center gap-3">
        <el-input v-model="keyword" :prefix-icon="Search" class="!w-72"
                  clearable placeholder="患者姓名 / 患者号 / 记录号 / 项目" @keyup.enter="refresh"/>
        <el-date-picker v-model="dateRange" class="!w-64" end-placeholder="截止日期"
                        start-placeholder="开始日期" type="daterange" value-format="YYYY-MM-DD" @change="refresh"/>
        <el-button type="primary" @click="refresh">查询</el-button>
        <el-button @click="keyword = ''; dateRange = []; refresh()">重置</el-button>
      </div>
    </div>

    <!-- 分栏 -->
    <div class="rounded-lg border border-slate-200 bg-white shadow-sm">
      <el-tabs v-model="activeTab" class="px-4 pt-2" @tab-change="handleTabChange">
        <el-tab-pane v-for="t in TABS" :key="t.key" :name="t.key">
          <template #label>
            <span>{{ t.label }}</span>
            <span v-if="t.key !== 'all'" class="ml-1 text-xs text-slate-400">({{ tabCounts[t.key] ?? 0 }})</span>
          </template>
        </el-tab-pane>
      </el-tabs>

      <el-table :data="rows" size="small" style="width: 100%">
        <el-table-column label="记录号" prop="recordNo" width="180"/>
        <el-table-column label="患者" width="140">
          <template #default="{ row }">
            <span>{{ row.patientName }}</span>
            <span class="ml-1 text-xs text-slate-400">{{ patientGenderText(row.gender) }} {{ row.age }}岁</span>
          </template>
        </el-table-column>
        <el-table-column label="检查项目" min-width="140" prop="itemName"/>
        <el-table-column label="部位" prop="bodyPart" width="110"/>
        <el-table-column label="申请科室" prop="applyDeptName" width="120"/>
        <el-table-column label="申请医生" prop="applyDoctorName" width="100"/>
        <el-table-column label="报告状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.reportStatus)" effect="plain" size="small">
              {{ row.reportStatusText }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="报告医师" width="110">
          <template #default="{ row }">
            <span class="text-xs">{{ row.writeBy || '' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="阴阳性" width="100">
          <template #default="{ row }">
            <span class="text-xs">{{ row.positiveFlagText || '' }}</span>
          </template>
        </el-table-column>
        <el-table-column align="center" label="胶片" width="80">
          <template #default="{ row }">
            <span class="text-xs">{{ row.filmCount ?? 0 }} 张</span>
          </template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="220">
          <template #default="{ row }">
            <el-button :icon="row.reportId ? View : Operation" v-perm="'medtech:radioDiagnosis:write'" link type="primary"
                       @click="openWrite(row)">
              <el-icon class="mr-0.5">
                <EditPen/>
              </el-icon>
              {{ row.reportId ? '查看/修改' : '写报告' }}
            </el-button>
            <el-button :icon="CircleCheck" v-if="row.reportStatus === 1" v-perm="'medtech:radioDiagnosis:audit'" link
                       type="warning" @click="openAudit(row)">
              <el-icon class="mr-0.5">
                <Check/>
              </el-icon>
              审核
            </el-button>
            <el-button :icon="Promotion" v-if="row.reportStatus === 3" v-perm="'medtech:radioDiagnosis:publish'" link
                       type="success" @click="doPublish(row)">
              <el-icon class="mr-0.5">
                <Promotion/>
              </el-icon>
              发布
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="mt-3 flex justify-end border-t border-slate-100 px-4 py-3">
        <el-pagination v-model:current-page="pagination.pageNum" v-model:page-size="pagination.pageSize"
                       :page-sizes="PAGE_SIZES" :total="pagination.total"
                       layout="total, sizes, prev, pager, next, jumper"
                       @size-change="handleSizeChange" @current-change="handleCurrentChange"/>
      </div>
    </div>

    <!-- 报告书写 -->
    <RadioDiagnosisWrite v-model="showWrite" :row="writeRow" @saved="handleWriteSaved"/>

    <!-- 审核 -->
    <el-dialog v-model="showAudit" destroy-on-close title="放射报告审核" width="900px">
      <template v-if="auditDetail">
        <div class="space-y-3">
          <div class="rounded-lg bg-slate-50 p-3 text-xs leading-6">
            <span class="text-slate-400">患者：</span>{{ auditDetail.patientName }}
            <span class="mx-2 text-slate-300">|</span>
            <span class="text-slate-400">项目：</span>{{ auditDetail.itemName }}
            <span class="mx-2 text-slate-300">|</span>
            <span class="text-slate-400">报告医师：</span>{{ auditDetail.writeBy || '' }}
          </div>
          <div class="rounded-lg border border-slate-200 p-3">
            <p class="mb-1 text-sm font-medium text-slate-700">影像所见</p>
            <p class="whitespace-pre-wrap text-sm text-slate-600">{{ auditDetail.reportContent || '' }}</p>
          </div>
          <div class="rounded-lg border border-slate-200 p-3">
            <p class="mb-1 text-sm font-medium text-slate-700">影像诊断/印象</p>
            <p class="whitespace-pre-wrap text-sm text-slate-600">{{ auditDetail.conclusion || '' }}</p>
          </div>
          <div v-if="auditDetail.suggestions" class="rounded-lg border border-slate-200 p-3">
            <p class="mb-1 text-sm font-medium text-slate-700">建议</p>
            <p class="whitespace-pre-wrap text-sm text-slate-600">{{ auditDetail.suggestions }}</p>
          </div>
          <ExamImagePanel :apply-id="auditDetail.applyId" :biz-type="1" readonly/>
          <div>
            <label class="mb-1 block text-sm font-medium text-slate-700">
              审核意见<span v-if="false" class="text-red-500">*</span>
            </label>
            <el-input v-model="auditOpinion" :rows="3" placeholder="审核意见（选填）；点「退回」时这里是必填的退回原因"
                      type="textarea"/>
          </div>
        </div>
      </template>
      <template #footer>
        <el-button v-perm="'medtech:radioDiagnosis:audit'" :loading="submitting" type="danger" @click="doReject">
          <el-icon class="mr-0.5">
            <Close/>
          </el-icon>
          退回重写
        </el-button>
        <el-button v-perm="'medtech:radioDiagnosis:audit'" :loading="submitting" type="primary" @click="doAudit">
          <el-icon class="mr-0.5">
            <Check/>
          </el-icon>
          审核通过
        </el-button>
        <el-button @click="showAudit = false">取消</el-button>
      </template>
    </el-dialog>

    <!-- 软签二次确认：审核通过要落审核医师签名，由审核人本人输入 PIN -->
    <SignPinDialog ref="pinDialogRef" v-model="pinDialogVisible"/>
  </div>
</template>

<script setup>
/**
 * 放射诊断工作站 · 报告书写台（菜单 414，sql/138）
 *
 * 这个页面只干一件事：**下诊断结论**。
 *   拍片 → 检查工作站 401（技师，本次只到「拍片完成」，写不了报告）
 *   诊断 → 本页（放射诊断医师）
 *   胶片 → 胶片量方 415（技师）
 * 三岗分开的意义：谁拍的片、谁下的诊断在系统里能分出来，报告被退回重写也有痕迹。
 */
import {computed, onMounted, ref} from 'vue';
import {Check, Close, EditPen, Promotion, Search, CircleCheck, View, Operation} from '@element-plus/icons-vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {
  auditRadioReport,
  getRadioReportDetailByRecordId,
  getRadioReportListPage,
  publishRadioReport,
  rejectRadioReport
} from '@/api/medicaltech';
import {patientGenderText} from '@/lib/patientGender';
import {hasPerm} from '@/lib/perm';
import ExamImagePanel from '@/components/his/ExamImagePanel.vue';
import SignPinDialog from '@/components/his/SignPinDialog.vue';
import RadioDiagnosisWrite from './RadioDiagnosisWrite.vue';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';

const TABS = [
  {key: 'unwritten', label: '待书写', reportStatus: null, onlyUnwritten: true},
  {key: 'draft', label: '草稿', reportStatus: 0, onlyUnwritten: null},
  {key: 'pending', label: '待审核', reportStatus: 1, onlyUnwritten: null},
  {key: 'reviewed', label: '已审核', reportStatus: 3, onlyUnwritten: null},
  {key: 'published', label: '已发布', reportStatus: 4, onlyUnwritten: null},
  {key: 'all', label: '全部', reportStatus: null, onlyUnwritten: null},
];
const activeTab = ref('pending');
const keyword = ref('');
const dateRange = ref([]);
const loading = ref(false);
const rows = ref([]);
const pagination = ref({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, total: 0});
/** 各栏真实条数（每栏一次 pageSize=1 的探针请求拿 total，不用前端数出来的假数字） */
const tabCounts = ref({});
const canWrite = computed(() => hasPerm('medtech:radioDiagnosis:write'));
const canAudit = computed(() => hasPerm('medtech:radioDiagnosis:audit'));
const canPublish = computed(() => hasPerm('medtech:radioDiagnosis:publish'));
// ========== 列表 ==========
const currentTab = computed(() => TABS.find(t => t.key === activeTab.value) || TABS[5]);
const buildQuery = (extra = {}) => ({
  pageNum: pagination.value.pageNum,
  pageSize: pagination.value.pageSize,
  keyword: keyword.value || undefined,
  reportStatus: currentTab.value.reportStatus ?? undefined,
  onlyUnwritten: currentTab.value.onlyUnwritten ?? undefined,
  startDate: dateRange.value?.[0] || undefined,
  endDate: dateRange.value?.[1] || undefined,
  ...extra,
});
const loadData = async () => {
  loading.value = true;
  try {
    const res = await getRadioReportListPage(buildQuery());
    rows.value = res.data?.records || [];
    pagination.value.total = res.data?.total || 0;
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    loading.value = false;
  }
};
/** 各栏条数：只要 total，所以 pageSize 传 1（这不是分页查询，不受用户翻页控制） */
const loadTabCounts = async () => {
  const jobs = TABS.filter(t => t.key !== 'all').map(async (t) => {
    try {
      const res = await getRadioReportListPage({
        pageNum: 1, pageSize: 1,
        reportStatus: t.reportStatus ?? undefined,
        onlyUnwritten: t.onlyUnwritten ?? undefined,
        keyword: keyword.value || undefined,
        startDate: dateRange.value?.[0] || undefined,
        endDate: dateRange.value?.[1] || undefined,
      });
      tabCounts.value[t.key] = res.data?.total || 0;
    } catch {
      tabCounts.value[t.key] = 0;
    }
  });
  await Promise.all(jobs);
};
const refresh = async () => {
  pagination.value.pageNum = 1;
  await Promise.all([loadData(), loadTabCounts()]);
};
const handleTabChange = async () => {
  pagination.value.pageNum = 1;
  await loadData();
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
// ========== 报告书写 ==========
const showWrite = ref(false);
const showAudit = ref(false);
const submitting = ref(false);
const writeRow = ref(null);
const openWrite = (row) => {
  writeRow.value = row;
  showWrite.value = true;
};
const handleWriteSaved = async () => {
  await Promise.all([loadData(), loadTabCounts()]);
};
// ========== 审核 / 退回 ==========
const auditRow = ref(null);
const auditOpinion = ref('');
// 软签二次确认：PIN 由签名人本人输入，服务端校验通过才解密私钥
const pinDialogRef = ref(null);
const pinDialogVisible = ref(false);
const auditDetail = ref(null);
const openAudit = async (row) => {
  if (!row.reportId)
    return ElMessage.warning('该检查还没有报告');
  auditRow.value = row;
  auditOpinion.value = '';
  try {
    const res = await getRadioReportDetailByRecordId(row.recordId);
    auditDetail.value = res.data;
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
  showAudit.value = true;
};
const doAudit = async () => {
  // 审核通过要落审核医师签名：先取 PIN，取消则不提交
  const pin = await pinDialogRef.value.askPin();
  if (pin == null) {
    ElMessage.info('已取消签名，审核未提交');
    return;
  }
  submitting.value = true;
  try {
    await auditRadioReport({reportId: auditRow.value?.reportId, reason: auditOpinion.value, pin});
    ElMessage.success('审核通过（审核医师签名已完成）');
    showAudit.value = false;
    await Promise.all([loadData(), loadTabCounts()]);
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    // 服务端会拒绝「自己审自己」与「跳过审核」，这两条必须原样弹出来，不能吞掉

  } finally {
    submitting.value = false;
  }
};
const doReject = async () => {
  if (!auditOpinion.value?.trim())
    return ElMessage.warning('退回必须写明原因');
  submitting.value = true;
  try {
    // 退回重写不产生签名（签名=签发），因此不需要 PIN
    await rejectRadioReport({reportId: auditRow.value?.reportId, reason: auditOpinion.value});
    ElMessage.success('已退回，报告回到草稿');
    showAudit.value = false;
    await Promise.all([loadData(), loadTabCounts()]);
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  } finally {
    submitting.value = false;
  }
};
const doPublish = async (row) => {
  if (!row.reportId)
    return;
  try {
    await ElMessageBox.confirm('发布后临床医生与患者端可见该报告，确认发布？', '发布报告', {
      confirmButtonText: '发布', cancelButtonText: '取消', type: 'warning',
    });
  } catch {
    return;
  }
  try {
    await publishRadioReport(row.reportId);
    ElMessage.success('报告已发布');
    await Promise.all([loadData(), loadTabCounts()]);
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
const statusTagType = (st) => {
  if (st == null)
    return 'info';
  if (st === 4)
    return 'success';
  if (st === 3)
    return 'success';
  if (st === 1)
    return 'warning';
  if (st === 5)
    return 'danger';
  return 'info';
};
onMounted(refresh);
</script>
