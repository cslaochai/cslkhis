<template>
  <div>
    <!-- 统计卡 -->
    <div class="grid grid-cols-4 gap-4 mb-3">
      <div class="bg-white rounded-lg border border-gray-100 p-4 shadow-sm">
        <div class="text-sm text-gray-500">待编码</div>
        <div class="text-2xl font-semibold text-[#B45309] mt-1">{{ stats.pending }} <span
            class="text-sm font-normal text-gray-400">件</span></div>
      </div>
      <div class="bg-white rounded-lg border border-gray-100 p-4 shadow-sm">
        <div class="text-sm text-gray-500">已提交待审核</div>
        <div class="text-2xl font-semibold text-[#1269B5] mt-1">{{ stats.submitted }} <span
            class="text-sm font-normal text-gray-400">件</span></div>
      </div>
      <div class="bg-white rounded-lg border border-gray-100 p-4 shadow-sm">
        <div class="text-sm text-gray-500">已完成</div>
        <div class="text-2xl font-semibold text-[#0E9488] mt-1">{{ stats.done }} <span
            class="text-sm font-normal text-gray-400">件</span></div>
      </div>
      <div class="bg-white rounded-lg border border-gray-100 p-4 shadow-sm">
        <div class="text-sm text-gray-500">已退修（在途）</div>
        <div class="text-2xl font-semibold text-[#B91C1C] mt-1">{{ stats.rework }} <span
            class="text-sm font-normal text-gray-400">件</span></div>
      </div>
    </div>

    <!-- 筛选 -->
    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <div class="flex items-start justify-between gap-4">
        <el-form :model="query" inline @submit.prevent>
          <el-form-item label="任务号">
            <el-input
                v-model="query.taskNo"
                clearable
                data-testid="ct-no-filter"
                placeholder="任务号"
                style="width: 180px"
                @keyup.enter="query.pageNum = 1; loadList()"
            />
          </el-form-item>
          <el-form-item label="关键字">
            <el-input
                v-model="query.keyword"
                clearable
                placeholder="任务号/病历号/患者姓名"
                style="width: 200px"
                @keyup.enter="query.pageNum = 1; loadList()"
            />
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="query.status" :fit-input-width="false" clearable data-testid="ct-status-filter" placeholder="状态"
                       style="width: 130px">
              <el-option v-for="d in statusDict" :key="d.dictValue" :label="d.dictLabel" :value="Number(d.dictValue)"/>
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button :icon="Search" data-testid="ct-search-btn" type="primary" @click="query.pageNum = 1; loadList()">
              查询
            </el-button>
            <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>
        <!-- 主操作区：同步动作统一靠右，与查询条件视觉分离 -->
        <div class="flex shrink-0 items-start gap-3">
          <el-button v-perm="'emr:codeTask:add'" :icon="MagicStick" data-testid="ct-sync-btn" type="warning"
                     @click="runSync">同步任务池
          </el-button>
        </div>
      </div>
    </el-card>

    <!-- 列表 -->
    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="rows" :height="tableMaxHeight" data-testid="ct-table" stripe>
        <el-table-column label="任务号" prop="taskNo" width="170"/>
        <el-table-column label="病历号" prop="recordNo" show-overflow-tooltip width="170"/>
        <el-table-column label="患者" prop="patientName" width="100"/>
        <el-table-column label="科室" prop="deptName" show-overflow-tooltip width="120"/>
        <el-table-column label="诊断（参照）" min-width="150" prop="diagnosis" show-overflow-tooltip/>
        <el-table-column label="主诊断 ICD" show-overflow-tooltip width="180">
          <template #default="{ row }">
            <template v-if="row.mainIcdCode">{{ row.mainIcdCode }} {{ row.mainIcdName }}</template>
            <template v-else>—</template>
          </template>
        </el-table-column>
        <el-table-column label="编码员" prop="coderName" width="90">
          <template #default="{ row }">{{ row.coderName || '' }}</template>
        </el-table-column>
        <el-table-column align="center" label="状态" width="130">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)">{{ statusText(row.status) }}</el-tag>
            <span v-if="Number(row.returnCount) > 0" class="ml-1 text-xs text-red-500">退{{ row.returnCount }}次</span>
          </template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="230">
          <template #default="{ row }">
            <el-button :icon="View" link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button :icon="Promotion" v-if="hasAction(row, 'assign')" v-perm="'emr:codeTask:edit'" link type="warning"
                       @click="openAssign(row)">分配
            </el-button>
            <el-button :icon="CircleCheck" v-if="hasAction(row, 'submit')" v-perm="'emr:codeTask:edit'" link type="success"
                       @click="openSubmit(row)">提交编码
            </el-button>
            <el-dropdown v-if="(hasAction(row, 'audit')) && hasPerm('emr:codeTask:edit')" trigger="click">
              <el-button :icon="MoreFilled" link type="primary" style="margin-left: 8px" @click.stop>
                更多<el-icon class="el-icon--right"><ArrowDown/></el-icon>
              </el-button>
              <template #dropdown>
                <el-dropdown-menu>
                <el-dropdown-item
                    :icon="CircleCheck"
                    v-if="(hasAction(row, 'audit')) && hasPerm('emr:codeTask:edit')"
                    @click="openAudit(row)"
                    divided
                >审核</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty :description="loading ? '加载中…' : '任务池为空（点「同步任务池」为待编码病历建单）'"/>
        </template>
      </el-table>
      <div ref="footerRef" class="list-footer flex items-center justify-end">
        <el-pagination
            v-model:current-page="query.pageNum"
            v-model:page-size="query.pageSize"
            :total="total"
            layout="total, prev, pager, next, jumper"
            @current-change="loadList"
        />
      </div>
    </el-card>

    <!-- 分配弹窗 -->
    <el-dialog v-model="assignVisible" :title="`分配编码员 - ${assignRow?.taskNo || ''}`" data-testid="ct-assign-dialog"
               width="480px">
      <div v-if="assignRow" class="text-sm text-gray-600 mb-3">
        <div><span class="text-gray-400">病案：</span>{{ assignRow.recordNo }} / {{
            assignRow.patientName
          }}（{{ assignRow.deptName || '' }}）
        </div>
      </div>
      <el-select v-model="assignCoderId" :fit-input-width="false" data-testid="ct-assign-coder" filterable
                 placeholder="选择编码员（在职员工）" style="width: 100%">
        <el-option v-for="e in employeeOptions" :key="e.id"
                   :label="staffOptionLabel(e.empName || e.name, e.deptName)"
                   :value="String(e.id)"/>
      </el-select>
      <template #footer>
        <el-button v-perm="'emr:codeTask:edit'" :loading="assignLoading" data-testid="ct-assign-submit" type="primary"
                   @click="submitAssign">确定
        </el-button>
        <el-button @click="assignVisible = false">取消</el-button>
      </template>
    </el-dialog>

    <!-- 提交编码弹窗 -->
    <CodingTaskSubmitEdit v-model="submitVisible" :row="submitRow" @saved="onSubmitSaved"/>

    <!-- 审核弹窗 -->
    <el-dialog v-model="auditVisible" :title="`审核编码 - ${auditRow?.taskNo || ''}`" data-testid="ct-audit-dialog"
               width="520px">
      <div v-if="auditRow" class="text-sm text-gray-600 mb-3">
        <div><span class="text-gray-400">主诊断：</span>{{ auditRow.mainIcdCode }} {{ auditRow.mainIcdName }}</div>
        <div v-if="auditRow.otherIcdText"><span class="text-gray-400">其他诊断：</span>{{ auditRow.otherIcdText }}</div>
        <div><span class="text-gray-400">编码员：</span>{{ auditRow.coderName || '' }}</div>
      </div>
      <el-radio-group v-model="auditApprove" class="mb-3" data-testid="ct-audit-approve">
        <el-radio :value="true">通过</el-radio>
        <el-radio :value="false">退修</el-radio>
      </el-radio-group>
      <el-input
          v-model="auditRemark"
          :placeholder="auditApprove ? '审核意见（可空）' : '退修意见（必填）'"
          :rows="3"
          data-testid="ct-audit-remark"
          maxlength="500"
          type="textarea"
      />
      <template #footer>
        <el-button v-perm="'emr:codeTask:edit'" :loading="auditLoading" data-testid="ct-audit-submit" type="primary"
                   @click="submitAudit">确定
        </el-button>
        <el-button @click="auditVisible = false">取消</el-button>
      </template>
    </el-dialog>

    <!-- 详情弹窗 -->
    <CodingTaskDetail v-model="detailVisible" :id="detailId" :status-dict="statusDict"/>
  </div>
</template>

<script setup>
/**
 * 病案编码任务池（G16 收口）
 *
 * 任务流：同步任务池（幂等生成）→ 分配编码员 → 提交编码（主诊断 ICD 必填）
 * → 病案室审核：通过 → 3 已完成；退修 → 4 已退修（计数 + 站内信提醒，可再提交）。
 * 编码员姓名由服务端按 sys_employee 反查；未分配任务提交时自动认领当前编码员。
 * 状态文案走字典（his_archive_code_status），tag 色与动作口径单点 lib/codeTask.js。
 */
import {onMounted, reactive, ref} from 'vue';
import {useRoute} from 'vue-router';
import {msgDeeplinkOf, pickRowByDeeplink} from '@/lib/msgDeeplink';
import {ElMessage} from 'element-plus';
import {MagicStick, Refresh, Search, CircleCheck, Promotion, View, MoreFilled, ArrowDown} from '@element-plus/icons-vue'
import {
  assignCodeTask,
  auditCodeTask,
  getCodeTaskList,
  getCodeTaskStats,
  syncCodeTasks,
} from '@/api/codeTask';
import {getDictDataMapList, getEmployeeList} from '@/api/system';
import {DICT_TYPE} from '@/lib/dict-cache';
import {dictLabelText} from '@/lib/utils';
import {CODE_TASK_ACTIONS, CODER_ROLE_CODE, statusTagType} from '@/lib/codeTask';
import {DEFAULT_PAGE_SIZE} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import {staffOptionLabel} from '@/lib/staffLabel';
import CodingTaskSubmitEdit from './CodingTaskSubmitEdit.vue';
import CodingTaskDetail from './CodingTaskDetail.vue';
import {hasPerm} from '@/lib/perm';

const loading = ref(true);
const rows = ref([]);
const total = ref(0);
const query = reactive({
  taskNo: '',
  status: null,
  coderId: null,
  keyword: '',
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
});
// 两卡式列表页：表格只设最大高度，超高内部滚动（口径参照 views/system/user/UserView.vue）
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight();
const stats = reactive({pending: 0, submitted: 0, done: 0, rework: 0});
const statusDict = ref([]);
const statusText = (v) => dictLabelText(statusDict.value, v);
const hasAction = (row, key) => (CODE_TASK_ACTIONS[Number(row.status)] || []).includes(key);
const loadDicts = async () => {
  try {
    const res = await getDictDataMapList(DICT_TYPE.CODE_TASK_STATUS);
    statusDict.value = res?.data?.[DICT_TYPE.CODE_TASK_STATUS] || [];
  } catch (e) {
    console.error('加载字典失败', e);
  }
};
const loadStats = async () => {
  try {
    const res = await getCodeTaskStats();
    if (res.code === 200 && res.data)
      Object.assign(stats, res.data);
  } catch (e) {
    console.error('加载统计失败', e);
  }
};
const loadList = async () => {
  loading.value = true;
  try {
    const res = await getCodeTaskList({
      taskNo: query.taskNo.trim() || undefined,
      status: query.status ?? undefined,
      coderId: query.coderId || undefined,
      keyword: query.keyword.trim() || undefined,
      pageNum: query.pageNum,
      pageSize: query.pageSize,
    });
    if (res.code === 200) {
      rows.value = res.data?.records || [];
      total.value = Number(res.data?.total || 0);
    } 
  } catch (e) {
    console.error(e);
    
  } finally {
    loading.value = false;
  }
};
const resetQuery = () => {
  query.taskNo = '';
  query.status = null;
  query.coderId = null;
  query.keyword = '';
  query.pageNum = 1;
  loadList();
};
const runSync = async () => {
  try {
    const res = await syncCodeTasks();
    if (res.code === 200) {
      ElMessage.success(res.message || '同步完成');
      loadList();
      loadStats();
    } 
  } catch (e) {
    console.error(e);
    
  }
};
// ------------------------------------------------------------------
// 编码员下拉（病案编码员岗位，在职）
// ------------------------------------------------------------------
const employeeOptions = ref([]);
const loadEmployees = async () => {
  try {
    const res = await getEmployeeList({roleCode: CODER_ROLE_CODE, status: 1});
    if (res.code === 200)
      employeeOptions.value = res.data || [];
  } catch (e) {
    console.error('加载员工失败', e);
  }
};
// ------------------------------------------------------------------
// 分配弹窗
// ------------------------------------------------------------------
const assignVisible = ref(false);
const assignRow = ref(null);
const assignCoderId = ref(null);
const assignLoading = ref(false);
const openAssign = (row) => {
  assignRow.value = row;
  assignCoderId.value = row.coderId ? String(row.coderId) : null;
  assignVisible.value = true;
};
const submitAssign = async () => {
  if (!assignCoderId.value) {
    ElMessage.warning('请选择编码员');
    return;
  }
  assignLoading.value = true;
  try {
    const res = await assignCodeTask(assignRow.value.id, assignCoderId.value);
    if (res.code === 200) {
      ElMessage.success('分配成功');
      assignVisible.value = false;
      loadList();
    } 
  } catch (e) {
    console.error(e);
    
  } finally {
    assignLoading.value = false;
  }
};
// ------------------------------------------------------------------
// 提交编码弹窗（表单与提交逻辑在 CodingTaskSubmitEdit.vue）
// ------------------------------------------------------------------
const submitVisible = ref(false);
const submitRow = ref(null);
const openSubmit = (row) => {
  submitRow.value = row;
  submitVisible.value = true;
};
const onSubmitSaved = () => {
  loadList();
  loadStats();
};
// ------------------------------------------------------------------
// 审核弹窗（通过 / 退修共用）
// ------------------------------------------------------------------
const auditVisible = ref(false);
const auditRow = ref(null);
const auditApprove = ref(true);
const auditRemark = ref('');
const auditLoading = ref(false);
const openAudit = (row) => {
  auditRow.value = row;
  auditApprove.value = true;
  auditRemark.value = '';
  auditVisible.value = true;
};
const submitAudit = async () => {
  if (!auditApprove.value && !auditRemark.value.trim()) {
    ElMessage.warning('退修必须填写审核意见');
    return;
  }
  auditLoading.value = true;
  try {
    const res = await auditCodeTask(auditRow.value.id, auditApprove.value, auditRemark.value.trim() || undefined);
    if (res.code === 200) {
      ElMessage.success('审核完成');
      auditVisible.value = false;
      loadList();
      loadStats();
    } 
  } catch (e) {
    console.error(e);
    
  } finally {
    auditLoading.value = false;
  }
};
// ------------------------------------------------------------------
// 详情弹窗（取数与渲染在 CodingTaskDetail.vue）
// ------------------------------------------------------------------
const detailVisible = ref(false);
const detailId = ref('');
const openDetail = (row) => {
  detailId.value = row.id;
  detailVisible.value = true;
};
/* ---------- 待办深链：编码任务退修待办跳进来，按任务单号直接筛出那一条 ---------- */
const route = useRoute();
const applyMsgDeeplink = async () => {
  const link = msgDeeplinkOf(route);
  if (!link) return;
  query.taskNo = link.bizNo || '';
  query.keyword = link.bizNo || link.bizId;
  query.pageNum = 1;
  await loadList();
  const hit = pickRowByDeeplink(rows.value, link, (r) => [r.taskNo, String(r.id)]);
  if (link.bizNo)
    ElMessage[hit ? 'success' : 'warning'](hit ? `已定位到编码任务 ${link.bizNo}` : `未找到编码任务 ${link.bizNo}：可能已提交或不在当前筛选范围`);
};
onMounted(async () => {
  loadDicts();
  loadStats();
  loadEmployees();
  await loadList();
  await applyMsgDeeplink();
});
</script>
