<template>
  <div>
    <!-- 体检登记（登记 + 结果二合一，sql/493；备案「体检套餐」2930 与「体检价格定价」29901 同属体检中心） -->
    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <div class="flex items-start justify-between gap-4">
        <el-form :model="query" inline @submit.prevent>
          <el-form-item label="关键字">
            <el-input v-model="query.keyword" clearable placeholder="姓名 / 体检编号" style="width: 200px"
                      @keyup.enter="query.pageNum = 1; loadList()"/>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="query.status" :fit-input-width="false" clearable placeholder="状态"
                       style="width: 130px">
              <el-option v-for="s in STATUS_OPTIONS" :key="s.value" :label="s.label" :value="s.value"/>
            </el-select>
          </el-form-item>
          <el-form-item label="只看异常">
            <el-select v-model="query.abnormalOnly" :fit-input-width="false" style="width: 110px">
              <el-option label="全部" :value="-1"/>
              <el-option label="有异常" :value="1"/>
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button :icon="Search" type="primary" @click="query.pageNum = 1; loadList()">查询</el-button>
            <el-button :icon="Refresh" @click="reset">重置</el-button>
          </el-form-item>
        </el-form>
        <!-- 主操作区：新增/批量等动作统一靠右，与查询条件视觉分离 -->
        <div class="flex shrink-0 items-start gap-3">
          <el-button v-perm="'checkup:record:add'" data-testid="checkup-create-btn" plain type="primary"
                     @click="openCreate">体检登记
          </el-button>
        </div>
      </div>
    </el-card>

    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="rows" :height="tableMaxHeight" data-testid="checkup-table" stripe>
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
        <el-table-column align="right" label="金额(元)" prop="totalAmount" width="90"/>
        <el-table-column label="体检日期" prop="checkupDate" width="105"/>
        <el-table-column align="center" label="项目" width="132">
          <template #default="{ row }">
            <span v-if="row.groupCount != null" class="text-gray-700">{{ row.groupCount }} 组</span>
            <span v-if="row.groupCount != null" class="text-gray-400"> / </span>
            <span>{{ row.itemCount ?? 0 }} 项</span>
          </template>
        </el-table-column>
        <el-table-column align="center" label="异常/待查" width="95">
          <template #default="{ row }">
            <span v-if="!row.abnormalCount && !row.pendingCount" class="text-gray-400">—</span>
            <span v-else class="font-medium text-red-600">{{ row.abnormalCount || 0 }} / {{ row.pendingCount || 0 }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="unifiedStatus(row).type">{{ unifiedStatus(row).text }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="报告时间" width="140">
          <template #default="{ row }">{{ fmtReportTime(row.reportTime) }}</template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="300">
          <template #default="{ row }">
            <el-button :icon="View" v-if="row.recordStatus === 4" v-perm="'checkup:record:list'" data-testid="checkup-report-btn"
                       link type="primary" @click="openReport(row)">查看报告
            </el-button>
            <el-button :icon="Download" v-if="row.recordStatus === 4" v-perm="'checkup:record:list'"
                       :loading="downloadingId === row.id" data-testid="checkup-download-btn"
                       link type="primary" @click.stop="downloadReport(row)">下载报告
            </el-button>
            <el-button :icon="canEditResult ? Document : View" v-else v-perm="'checkup:record:list'" link type="primary" @click="openDetail(row)">
              {{ canEditResult ? '结果' : '查看' }}
            </el-button>
            <el-button :icon="VideoPlay" v-if="row.recordStatus === 1" v-perm="'checkup:record:edit'" link type="warning"
                       @click="startOne(row)">开始体检
            </el-button>
            <el-dropdown
                v-if="(row.recordStatus === 3 && row.reportStatus !== 1) && hasPerm('checkup:record:conclude')
                      || (row.recordStatus === 3 && row.reportStatus === 1) && hasPerm('checkup:report:audit')
                      || (row.recordStatus === 1) && hasPerm('checkup:record:delete')"
                trigger="click">
              <el-button :icon="MoreFilled" link type="primary" style="margin-left: 8px" @click.stop>
                更多<el-icon class="el-icon--right"><ArrowDown/></el-icon>
              </el-button>
              <template #dropdown>
                <el-dropdown-menu>
                <el-dropdown-item
                    :icon="row.reportStatus === 3 ? Operation : Operation"
                    v-if="(row.recordStatus === 3 && row.reportStatus !== 1) && hasPerm('checkup:record:conclude')"
                    @click="openConclude(row)"
                    divided
                >{{ row.reportStatus === 3 ? '重新总检' : '总检' }}</el-dropdown-item>
                <el-dropdown-item
                    :icon="EditPen"
                    v-if="(row.recordStatus === 3 && row.reportStatus === 1) && hasPerm('checkup:report:audit')"
                    @click="openAudit(row)"
                >终审签发</el-dropdown-item>
                <el-dropdown-item
                    :icon="Delete"
                    v-if="(row.recordStatus === 1) && hasPerm('checkup:record:delete')"
                    @click="deleteOne(row)"
                ><span style="color: var(--el-color-danger)">删除</span></el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
        </el-table-column>
      </el-table>
      <div ref="footerRef" class="list-footer flex items-center justify-end">
        <el-pagination v-model:current-page="query.pageNum" :page-size="query.pageSize" :total="total"
                       layout="total, prev, pager, next" @current-change="loadList"/>
      </div>
    </el-card>

    <!-- 登记弹窗 -->
    <CheckupAdd v-model="createVisible" @saved="loadList"/>

    <!-- 结果明细弹窗 -->
    <CheckupDetail v-model="detailVisible" :id="detailId" :row="detailRow" :status-dict="statusDict"
                   :flag-dict="flagDict" @conclude="openConclude"/>

    <!-- 总检弹窗 -->
    <CheckupConcludeEdit v-model="concludeVisible" :row="concludeRow" @saved="loadList"/>

    <!-- 终审弹窗（报告待审核才出现） -->
    <CheckupReportAudit v-model="auditVisible" :row="auditRow" @saved="loadList"/>

    <!-- 只读报告弹窗（已出报告才显示入口） -->
    <CheckupReportDetail v-model="reportVisible" :id="reportId" :row="reportRow"/>
  </div>
</template>

<script setup>
/**
 * 体检登记（菜单 905，挂「体检中心」一级目录 1400；sql/492 归位、sql/493 登记与结果二合一）
 *
 * 登记与结果合并为一张列表：行上直接带项目数、异常/待查项数，已出报告（4）的行只保留「查看报告」，
 * 未出报告的行照旧显示「结果/开始体检/总检/删除」——不再单开「体检结果」页。
 * 同目录另有「体检套餐」2930 与「体检价格定价」29901。
 * 登记状态机：1 已登记 → 2 检查中 → 3 已完成 → 4 已出报告（终态禁改禁删）。
 * 登记时按套餐项目预生成结果空行；出报告要求全部明细已录 + 总检结论必填。
 */
import {computed, onMounted, reactive, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Refresh, Search, Delete, EditPen, Operation, VideoPlay, Document, View, Download, MoreFilled, ArrowDown} from '@element-plus/icons-vue'
import {
  checkupRecordDelete,
  checkupRecordListPage,
  checkupRecordStart,
  fetchCheckupReportPdf,
} from '@/api/checkup';
import {getDictDataMapList} from '@/api/system';
import {DICT_TYPE} from '@/lib/dict-cache';
import {dictLabelText} from '@/lib/utils';
import {checkupStatusTag as statusTag} from '@/lib/checkup';
import {hasPerm} from '@/lib/perm';
import {DEFAULT_PAGE_SIZE} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import CheckupAdd from './CheckupAdd.vue';
import CheckupDetail from './CheckupDetail.vue';
import CheckupConcludeEdit from './CheckupConcludeEdit.vue';
import CheckupReportAudit from './CheckupReportAudit.vue';
import CheckupReportDetail from './CheckupReportDetail.vue';
// ---------------- 字典 ----------------
const statusDict = ref([]);
const personDict = ref([]);
const flagDict = ref([]);
const statusText = (v) => dictLabelText(statusDict.value, v);
const personText = (v) => dictLabelText(personDict.value, v);
/** 只有能录结果的岗位看到「结果」入口，其余（系统管理员/院领导等）只读「查看」 */
const canEditResult = computed(() => hasPerm('checkup:result:save'));
const loadDicts = async () => {
  try {
    const res = await getDictDataMapList(`${DICT_TYPE.CHECKUP_RECORD_STATUS},${DICT_TYPE.CHECKUP_PERSON_TYPE},${DICT_TYPE.CHECKUP_RESULT_FLAG}`);
    statusDict.value = res?.data?.[DICT_TYPE.CHECKUP_RECORD_STATUS] || [];
    personDict.value = res?.data?.[DICT_TYPE.CHECKUP_PERSON_TYPE] || [];
    flagDict.value = res?.data?.[DICT_TYPE.CHECKUP_RESULT_FLAG] || [];
  } catch (e) {
    console.error('加载字典失败', e);
  }
};
// ---------------- 登记列表 ----------------
const loading = ref(false);
const rows = ref([]);
const total = ref(0);
const query = reactive({
  keyword: '',
  status: null,
  abnormalOnly: -1,
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
});
/**
 * 单一口径的体检状态（登记状态 × 报告状态的合并视图，列表只展示/筛选一个「状态」）：
 *   已登记(1) → 检查中(2) → 待总检(3，报告草稿/未提交) → 待审核(3 且报告待审核) → 已退回(3 且报告退回) → 已出报告(4)
 * 筛选值到后端两个字段的映射：登记状态直接传 recordStatus；待审核/已退回/待总检再叠加 reportStatus。
 */
const STATUS_OPTIONS = [
  {value: 1, label: '已登记'},
  {value: 2, label: '检查中'},
  {value: 3, label: '待总检'},
  {value: 4, label: '待审核'},
  {value: 5, label: '已退回'},
  {value: 6, label: '已出报告'},
];
const toQueryParams = (status) => {
  switch (status) {
    case 1: return {recordStatus: 1};
    case 2: return {recordStatus: 2};
    case 3: return {recordStatus: 3, reportStatus: 0};
    case 4: return {recordStatus: 3, reportStatus: 1};
    case 5: return {recordStatus: 3, reportStatus: 3};
    case 6: return {recordStatus: 4};
    default: return {};
  }
};
/** 行状态 = 登记状态 + 报告状态合并后的唯一标签（待审核橙、已退回红、已出报告绿） */
const unifiedStatus = (row) => {
  const rs = row.recordStatus;
  if (rs === 3 && row.reportStatus === 1) return {text: '待审核', type: 'warning'};
  if (rs === 3 && row.reportStatus === 3) return {text: '已退回', type: 'danger'};
  if (rs === 3) return {text: statusText(3) || '待总检', type: statusTag(3)};
  return {text: statusText(rs), type: statusTag(rs)};
};
// 两卡式列表页：表格只设最大高度，超高内部滚动（口径参照 views/system/user/UserView.vue）
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight();
const loadList = async () => {
  loading.value = true;
  try {
    const res = await checkupRecordListPage({
      keyword: query.keyword.trim() || undefined,
      ...toQueryParams(query.status),
      // 哨兵 -1 = 全部，发请求前映射回契约值
      abnormalOnly: query.abnormalOnly === 1 ? true : undefined,
      pageNum: query.pageNum, pageSize: query.pageSize,
    });
    rows.value = res?.data?.records || [];
    total.value = Number(res?.data?.total || 0);
  } catch (e) {
    console.error('加载体检登记失败', e);
  } finally {
    loading.value = false;
  }
};
const reset = () => {
  query.keyword = '';
  query.status = null;
  query.abnormalOnly = -1;
  query.pageNum = 1;
  loadList();
};
// 后端 LocalDateTime 直出 ISO，列表只展示到分钟
const fmtReportTime = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '—');
// ---------------- 弹框开关（表单逻辑在子组件内） ----------------
const createVisible = ref(false);
const openCreate = () => {
  createVisible.value = true;
};
const detailVisible = ref(false);
const detailId = ref(null);
const detailRow = ref(null);
const openDetail = (row) => {
  detailId.value = row.id;
  detailRow.value = row;
  detailVisible.value = true;
};
const concludeVisible = ref(false);
const concludeRow = ref(null);
const openConclude = (row) => {
  concludeRow.value = row;
  concludeVisible.value = true;
};
const reportVisible = ref(false);
const reportId = ref(null);
const reportRow = ref(null);
const openReport = (row) => {
  reportId.value = row.id;
  reportRow.value = row;
  reportVisible.value = true;
};
const downloadingId = ref(null);
/** 直接从列表下载归档报告 PDF，文件名由后端 Content-Disposition 给出：{姓名}_{套餐名}_{日期}.pdf */
const downloadReport = async (row) => {
  if (downloadingId.value != null) return;
  downloadingId.value = row.id;
  try {
    const {blob, fileName} = await fetchCheckupReportPdf(row.id);
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = fileName;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  } catch (e) {
    console.error('下载体检报告 PDF 失败', e);
    ElMessage.error(e?.message || '报告下载失败');
  } finally {
    downloadingId.value = null;
  }
};
const auditVisible = ref(false);
const auditRow = ref(null);
const openAudit = (row) => {
  auditRow.value = row;
  auditVisible.value = true;
};
// ---------------- 行操作 ----------------
const startOne = async (row) => {
  try {
    await checkupRecordStart(row.id);
    ElMessage.success('已开始体检');
    loadList();
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
const deleteOne = async (row) => {
  try {
    await ElMessageBox.confirm('确认删除该体检登记？仅已登记状态可删。', '删除确认', {type: 'warning'});
  } catch {
    return;
  }
  try {
    await checkupRecordDelete(row.id);
    ElMessage.success('已删除');
    loadList();
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    
  }
};
onMounted(() => {
  loadDicts();
  loadList();
});
</script>
