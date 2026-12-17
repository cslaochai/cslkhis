<template>
  <div>
    <!-- 统计卡 -->
    <div class="mb-3 grid grid-cols-4 gap-4">
      <div class="bg-white rounded-lg border border-gray-100 p-4 shadow-sm">
        <div class="text-sm text-gray-500">待审核</div>
        <div class="text-2xl font-semibold text-[#B45309] mt-1">{{ stats.pending }} <span
            class="text-sm font-normal text-gray-400">单</span></div>
      </div>
      <div class="bg-white rounded-lg border border-gray-100 p-4 shadow-sm">
        <div class="text-sm text-gray-500">已借出未还</div>
        <div class="text-2xl font-semibold text-[#1269B5] mt-1">{{ stats.lentOut }} <span
            class="text-sm font-normal text-gray-400">单</span></div>
      </div>
      <div class="bg-white rounded-lg border border-gray-100 p-4 shadow-sm">
        <div class="text-sm text-gray-500">超期未还</div>
        <div class="text-2xl font-semibold text-[#B91C1C] mt-1">{{ stats.overdue }} <span
            class="text-sm font-normal text-gray-400">单</span></div>
      </div>
      <div class="bg-white rounded-lg border border-gray-100 p-4 shadow-sm">
        <div class="text-sm text-gray-500">已归还（累计）</div>
        <div class="text-2xl font-semibold text-[#0E9488] mt-1">{{ stats.returned }} <span
            class="text-sm font-normal text-gray-400">单</span></div>
      </div>
    </div>

    <!-- 查询卡 -->
    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <div class="flex items-start justify-between gap-4">
        <el-form :model="query" inline @submit.prevent>
          <el-form-item label="单号">
            <el-input
                v-model="query.borrowNo"
                clearable
                data-testid="ab-no-filter"
                placeholder="单号"
                style="width: 180px"
                @keyup.enter="query.pageNum = 1; loadList()"
            />
          </el-form-item>
          <el-form-item label="关键字">
            <el-input
                v-model="query.keyword"
                clearable
                placeholder="病历号/患者姓名/用途"
                style="width: 200px"
                @keyup.enter="query.pageNum = 1; loadList()"
            />
          </el-form-item>
          <el-form-item label="类型">
            <el-select v-model="query.borrowType" :fit-input-width="false" clearable placeholder="类型"
                       style="width: 120px">
              <el-option v-for="d in typeDict" :key="d.dictValue" :label="d.dictLabel" :value="Number(d.dictValue)"/>
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="query.status" :fit-input-width="false" clearable data-testid="ab-status-filter" placeholder="状态"
                       style="width: 130px">
              <el-option v-for="d in statusDict" :key="d.dictValue" :label="d.dictLabel" :value="Number(d.dictValue)"/>
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button :icon="Search" data-testid="ab-search-btn" type="primary" @click="query.pageNum = 1; loadList()">
              查询
            </el-button>
            <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>
        <div class="flex shrink-0 items-start gap-3">
          <el-button :icon="Bell" data-testid="ab-notify-btn" @click="runOverdueNotify">补跑超期提醒</el-button>
          <el-button v-perm="'emr:archiveBorrow:add'" :icon="Plus" data-testid="ab-apply-btn" type="primary"
                     @click="openApply">借阅/复印申请
          </el-button>
        </div>
      </div>
    </el-card>

    <!-- 表格卡 -->
    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="rows" :max-height="tableMaxHeight" data-testid="ab-table" stripe>
        <el-table-column label="单号" prop="borrowNo" width="170"/>
        <el-table-column align="center" label="类型" width="90">
          <template #default="{ row }">
            <el-tag :type="typeTagType(row.borrowType)">{{ typeText(row.borrowType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="病历号" prop="recordNo" show-overflow-tooltip width="170"/>
        <el-table-column label="患者" prop="patientName" width="100"/>
        <el-table-column label="科室" prop="deptName" show-overflow-tooltip width="120"/>
        <el-table-column label="用途" min-width="160" prop="purpose" show-overflow-tooltip/>
        <el-table-column align="center" label="应还日期" width="110">
          <template #default="{ row }">{{ row.expectReturnDate || '' }}</template>
        </el-table-column>
        <el-table-column align="center" label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)">{{ statusText(row.status) }}</el-tag>
            <el-tag v-if="isOverdue(row)" class="ml-1" size="small" type="danger">超期</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="申请人" prop="applicantName" width="90"/>
        <el-table-column label="申请时间" width="165">
          <template #default="{ row }">{{ (row.createTime || '').replace('T', ' ').slice(0, 19) }}</template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="200">
          <template #default="{ row }">
            <el-button :icon="View" link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button :icon="RefreshLeft" v-if="Number(row.status) === 2" v-perm="'emr:archiveBorrow:edit'" link type="success"
                       @click="giveBack(row)">归还
            </el-button>
            <!-- 审核走统一待办（工作流 ARCHIVE_BORROW），页面不再给审核按钮。
                 这里只留补发入口：接入引擎前发起、或流程被异常终止的单据停在待审核但待办里没有对应流程。 -->
            <el-tooltip v-if="Number(row.status) === 1" content="待办里没有这条借阅单时，点这里补发审批" placement="top">
              <el-button v-perm="'emr:archiveBorrow:edit'" :icon="RefreshRight" data-testid="ab-btn-resubmit" link
                         type="primary" @click="resubmit(row)">补发审批
              </el-button>
            </el-tooltip>
            <el-button :icon="Delete" v-if="canDelete(row)" v-perm="'emr:archiveBorrow:delete'" link type="danger"
                       @click="remove(row)">删除
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty :description="loading ? '加载中…' : '暂无借阅/复印记录'"/>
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

    <!-- 申请弹窗 -->
    <ArchiveBorrowEdit v-model="applyVisible" @saved="onApplySaved"/>

    <!-- 详情弹窗 -->
    <ArchiveBorrowDetail v-model="detailVisible" :id="detailId" :status-dict="statusDict" :type-dict="typeDict"/>
  </div>
</template>

<script setup>
import {onMounted, reactive, ref} from 'vue';
import {useRoute} from 'vue-router';
import {msgDeeplinkOf, pickRowByDeeplink} from '@/lib/msgDeeplink';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Bell, Plus, Refresh, Search, Delete, RefreshLeft, RefreshRight, View} from '@element-plus/icons-vue';
import {
  deleteBorrow,
  getBorrowList,
  getBorrowStats,
  notifyBorrowOverdue,
  resubmitBorrowApproval,
  returnBorrow,
} from '@/api/archiveBorrow';
import {getDictDataMapList} from '@/api/system';
import {DICT_TYPE} from '@/lib/dict-cache';
import {dictLabelText} from '@/lib/utils';
import {isOverdue, statusTagType, typeTagType} from '@/lib/archiveBorrow';
import {DEFAULT_PAGE_SIZE} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import ArchiveBorrowEdit from './ArchiveBorrowEdit.vue';
import ArchiveBorrowDetail from './ArchiveBorrowDetail.vue';

const loading = ref(true);
const rows = ref([]);
const total = ref(0);
const query = reactive({
  borrowNo: '',
  borrowType: null,
  status: null,
  keyword: '',
  pageNum: 1,
  pageSize: DEFAULT_PAGE_SIZE,
});
// 两卡式列表页：表格只设最大高度，超高内部滚动（口径参照 views/system/user/UserView.vue）
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight();
const stats = reactive({pending: 0, lentOut: 0, overdue: 0, returned: 0});
const typeDict = ref([]);
const statusDict = ref([]);
const typeText = (v) => dictLabelText(typeDict.value, v);
const statusText = (v) => dictLabelText(statusDict.value, v);
// 当前登录人（删除按钮显隐；真边界在服务端）
const me = reactive({employeeId: null});
try {
  const cached = localStorage.getItem('user-info') || localStorage.getItem('userInfo');
  if (cached) {
    const u = JSON.parse(cached);
    me.employeeId = String(u.employeeId ?? u.employee_id ?? '');
  }
} catch { /* 忽略缓存解析失败，按钮显隐退化为服务端校验 */
}
const canDelete = (row) => Number(row.status) === 1
    && !!me.employeeId && String(row.applicantId) === me.employeeId;
const loadDicts = async () => {
  try {
    const res = await getDictDataMapList(`${DICT_TYPE.ARCHIVE_BORROW_TYPE},${DICT_TYPE.ARCHIVE_BORROW_STATUS}`);
    typeDict.value = res?.data?.[DICT_TYPE.ARCHIVE_BORROW_TYPE] || [];
    statusDict.value = res?.data?.[DICT_TYPE.ARCHIVE_BORROW_STATUS] || [];
  } catch (e) {
    console.error('加载字典失败', e);
  }
};
const loadStats = async () => {
  try {
    const res = await getBorrowStats();
    if (res.code === 200 && res.data)
      Object.assign(stats, res.data);
  } catch (e) {
    console.error('加载统计失败', e);
  }
};
const loadList = async () => {
  loading.value = true;
  try {
    const res = await getBorrowList({
      borrowNo: query.borrowNo.trim() || undefined,
      borrowType: query.borrowType ?? undefined,
      status: query.status ?? undefined,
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
  query.borrowNo = '';
  query.borrowType = null;
  query.status = null;
  query.keyword = '';
  query.pageNum = 1;
  loadList();
};
const runOverdueNotify = async () => {
  try {
    const res = await notifyBorrowOverdue();
    if (res.code === 200)
      ElMessage.success(res.message || '已补跑超期提醒');
    
  } catch (e) {
    console.error(e);
    
  }
};
// ------------------------------------------------------------------
// 申请弹窗（表单与提交逻辑在 ArchiveBorrowEdit.vue）
// ------------------------------------------------------------------
const applyVisible = ref(false);
const openApply = () => {
  applyVisible.value = true;
};
const onApplySaved = () => {
  loadList();
  loadStats();
};
// ------------------------------------------------------------------
// 补发审批：审核走统一待办（工作流 ARCHIVE_BORROW），这里只处理待办里没有流程的待审核卡单
// ------------------------------------------------------------------
const resubmit = async (row) => {
  try {
    await ElMessageBox.confirm(`给「${row.borrowNo || '当前借阅单'}」补发审批流程？待办里已有这条的审批时，会以这次为大。`, '补发审批',
        {type: 'warning', confirmButtonText: '补发', cancelButtonText: '取消'});
  } catch {
    return;
  }
  try {
    const res = await resubmitBorrowApproval(row.id);
    if (res.code === 200) {
      ElMessage.success('已提交审批，请到统一待办处理');
      loadList();
      loadStats();
    }
  } catch (e) {
    console.error('补发借阅审批失败', e);
  }
};
const giveBack = async (row) => {
  try {
    await ElMessageBox.confirm(`确认收到归还：${row.borrowNo}（病历 ${row.recordNo}）？`, '归还确认', {type: 'info'});
  } catch {
    return;
  }
  try {
    const res = await returnBorrow(row.id);
    if (res.code === 200) {
      ElMessage.success('归还登记成功');
      loadList();
      loadStats();
    } 
  } catch (e) {
    console.error(e);
    
  }
};
const remove = async (row) => {
  try {
    await ElMessageBox.confirm(`确认删除申请单 ${row.borrowNo}？`, '删除确认', {type: 'warning'});
  } catch {
    return;
  }
  try {
    const res = await deleteBorrow(row.id);
    if (res.code === 200) {
      ElMessage.success('删除成功');
      loadList();
      loadStats();
    } 
  } catch (e) {
    console.error(e);
    
  }
};
// ------------------------------------------------------------------
// 详情弹窗（取数与渲染在 ArchiveBorrowDetail.vue）
// ------------------------------------------------------------------
const detailVisible = ref(false);
const detailId = ref('');
const openDetail = (row) => {
  detailId.value = row.id;
  detailVisible.value = true;
};
/* ---------- 待办深链：借阅超期待办跳进来，按借阅单号直接筛出那一条 ---------- */
const route = useRoute();
const applyMsgDeeplink = async () => {
  const link = msgDeeplinkOf(route);
  if (!link) return;
  query.borrowNo = link.bizNo || '';
  query.keyword = link.bizNo || link.bizId;
  query.pageNum = 1;
  await loadList();
  const hit = pickRowByDeeplink(rows.value, link, (r) => [r.borrowNo, String(r.id)]);
  if (link.bizNo)
    ElMessage[hit ? 'success' : 'warning'](hit ? `已定位到借阅单 ${link.bizNo}` : `未找到借阅单 ${link.bizNo}：可能已归还或不在当前筛选范围`);
};
onMounted(async () => {
  loadDicts();
  loadStats();
  await loadList();
  await applyMsgDeeplink();
  // 统一待办点「单据」带 ?bizId=<借阅单id> 过来，直接开详情，省掉审批人再搜一遍单号
  const bizId = route.query.bizId;
  if (bizId) {
    openDetail({id: String(bizId)});
  }
});
</script>
