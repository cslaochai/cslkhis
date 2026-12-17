<template>
  <div>
    <!-- 体检价格定价：只看价格与审批流，明细维护仍在「体检套餐」（sql/493 从套餐页提出来的独立工作面） -->
    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <div class="flex items-start justify-between gap-4">
        <el-form :model="query" inline @submit.prevent>
          <el-form-item label="套餐名称">
            <el-input v-model="query.keyword" clearable placeholder="套餐名称 / 编码" style="width: 200px"
                      @keyup.enter="query.pageNum = 1; loadList()"/>
          </el-form-item>
          <el-form-item label="审核状态">
            <el-select v-model="query.reviewStatus" clearable placeholder="全部" style="width: 130px">
              <el-option v-for="o in REVIEW_STATUS_OPTIONS" :key="o.value" :label="o.label" :value="o.value"/>
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button :icon="Search" type="primary" @click="query.pageNum = 1; loadList()">查询</el-button>
            <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>
        <div class="flex shrink-0 items-start gap-3">
          <span class="pt-1 text-xs text-gray-500">待审核 {{ pendingTotal }} 项</span>
        </div>
      </div>
    </el-card>

    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="rows" :max-height="tableMaxHeight" data-testid="checkup-pricing-table"
                stripe @row-click="openDetail">
        <el-table-column label="套餐编码" prop="packageCode" width="90"/>
        <el-table-column label="套餐名称" min-width="180" prop="packageName" show-overflow-tooltip/>
        <el-table-column align="center" label="适用性别" width="85">
          <template #default="{ row }">{{ genderText(row.genderLimit) }}</template>
        </el-table-column>
        <el-table-column align="right" label="原价(元)" width="100">
          <template #default="{ row }">{{ money(row.listPrice) }}</template>
        </el-table-column>
        <el-table-column align="right" label="套餐价(元)" width="105">
          <template #default="{ row }">{{ money(row.price) }}</template>
        </el-table-column>
        <el-table-column align="center" label="折扣率" width="80">
          <template #default="{ row }">{{ discountText(row.discountRate) }}</template>
        </el-table-column>
        <el-table-column align="center" label="最低折扣率" width="95">
          <template #default="{ row }">{{ discountText(row.floorRate) }}</template>
        </el-table-column>
        <el-table-column align="right" label="价格底线(元)" width="110">
          <template #default="{ row }">{{ money(row.floorPrice) }}</template>
        </el-table-column>
        <el-table-column align="center" label="审核状态" width="100">
          <template #default="{ row }">
            <el-tooltip v-if="row.approveOpinion" :content="`审批意见：${row.approveOpinion}`" placement="top">
              <el-tag :type="reviewTagType(row.reviewStatus)" size="small">{{ reviewText(row) }}</el-tag>
            </el-tooltip>
            <el-tag v-else :type="reviewTagType(row.reviewStatus)" size="small">{{ reviewText(row) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="提交人" prop="submitBy" width="90">
          <template #default="{ row }">{{ row.submitBy || '—' }}</template>
        </el-table-column>
        <el-table-column label="提交时间" width="140">
          <template #default="{ row }">{{ fmtTime(row.submitTime) }}</template>
        </el-table-column>
        <el-table-column label="审批人" prop="approveBy" width="90">
          <template #default="{ row }">{{ row.approveBy || '—' }}</template>
        </el-table-column>
        <el-table-column label="审批时间" width="140">
          <template #default="{ row }">{{ fmtTime(row.approveTime) }}</template>
        </el-table-column>
        <el-table-column align="center" label="启用" width="70">
          <template #default="{ row }">
            <el-tag :type="Number(row.status) === 1 ? 'success' : 'info'" size="small">
              {{ Number(row.status) === 1 ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="215">
          <template #default="{ row }">
            <el-button :icon="View" link type="primary" @click.stop="openDetail(row)">详情</el-button>
            <!-- 待审核期间价格锁定，不摆编辑入口（后端同口径拦截） -->
            <el-button :icon="Money" v-if="Number(row.reviewStatus) !== 1" v-perm="'checkup:package:add'" link
                       type="primary" @click.stop="openEdit(row)">改价
            </el-button>
            <el-button :icon="CircleCheck" v-if="Number(row.reviewStatus) === 0 || Number(row.reviewStatus) === 3"
                       v-perm="'checkup:package:submit'" link type="primary"
                       @click.stop="submitReview(row)">提交审核
            </el-button>
            <el-button :icon="CircleClose" type="warning" v-if="Number(row.reviewStatus) === 1" v-perm="'checkup:package:submit'" link
                       @click.stop="withdrawReview(row)">撤回
            </el-button>
            <el-button :icon="CircleCheck" v-if="Number(row.reviewStatus) === 1" v-perm="'checkup:package:approve'" link
                       type="success" @click.stop="approve(row)">通过
            </el-button>
            <el-button :icon="CircleClose" v-if="Number(row.reviewStatus) === 1" v-perm="'checkup:package:approve'" link
                       type="danger" @click.stop="reject(row)">驳回
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="没有符合条件的体检套餐定价"/>
        </template>
      </el-table>

      <div ref="footerRef" class="list-footer flex items-center justify-end">
        <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                       :page-sizes="PAGE_SIZES" :total="total" layout="total, sizes, prev, pager, next, jumper"
                       @size-change="loadList" @current-change="loadList"/>
      </div>
    </el-card>

    <!-- 套餐明细只读（价格与项目的对照口径以套餐详情为准） -->
    <CheckupPackageDetail v-model="detailVisible" :id="detailId" :row="detailRow"/>
    <!-- 改价：复用套餐编辑（价格/折扣率/项目金额在同一张表里维护） -->
    <CheckupPackageEdit v-model="editVisible" :row="editRow" @saved="loadList"/>
  </div>
</template>

<script setup>
/**
 * 体检价格定价（菜单 29901，挂「体检中心」1400，sql/493）
 *
 * 与「体检套餐」2930 的分工：2930 维护套餐构成（项目、说明、启停），本页只处理价格与审批
 * —— 原价/套餐价/折扣率/价格底线/审核轨迹，默认全量，按「待审核」筛即物价员与审批岗的待办。
 *
 * 定价状态机（sql/458）：草稿(0) →提交→ 待审核(1) →通过→ 已生效(2) / 驳回(3)。
 * 只有「已生效 + 启用」的套餐进体检登记下拉；改价保存后回到草稿，需重新提交审批。
 * 提交/撤回用 checkup:package:submit（物价口），通过/驳回用 checkup:package:approve（审批岗）。
 * 所有 ID 都是字符串（雪花ID），不要 Number() 转换。
 */
import {onMounted, reactive, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Refresh, Search, CircleClose, CircleCheck, Money, View} from '@element-plus/icons-vue';
import {
  approveCheckupPackage,
  checkupPackageListPage,
  rejectCheckupPackage,
  submitCheckupPackageReview,
  withdrawCheckupPackageReview,
} from '@/api/checkup';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import CheckupPackageDetail from './CheckupPackageDetail.vue';
import CheckupPackageEdit from './CheckupPackageEdit.vue';

const genderText = (v) => ({0: '不限', 1: '男', 2: '女'}[Number(v)] || '不限');
// 定价审核状态：与后端 CheckupPackageReviewStatusEnum 码值一一对应
const REVIEW_STATUS_OPTIONS = [
  {value: 0, label: '草稿'},
  {value: 1, label: '待审核'},
  {value: 2, label: '已生效'},
  {value: 3, label: '已驳回'},
];
const reviewTagType = (v) => ({0: 'info', 1: 'warning', 2: 'success', 3: 'danger'}[Number(v)] || 'info');
const reviewText = (row) => row.reviewStatusText
  || (REVIEW_STATUS_OPTIONS.find((o) => o.value === Number(row.reviewStatus)) || {}).label
  || '';
// 金额按分展示两位；折扣率 100% 不打折时不显示
const money = (v) => (v == null || v === '' ? '—' : Number(v).toFixed(2));
const discountText = (v) => {
  if (v == null || v === '') return '—';
  const rate = Number(v);
  return rate >= 1 ? '—' : `${(rate * 100).toFixed(1)}%`;
};
// 后端 LocalDateTime 直出 ISO，列表只展示到分钟
const fmtTime = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '—');

// ---------------- 列表 ----------------
const loading = ref(false);
const rows = ref([]);
const total = ref(0);
const pendingTotal = ref(0);
// 默认看全量（价格与审批轨迹一屏可比），需要处理待办时把审核状态筛成「待审核」
const query = reactive({keyword: '', reviewStatus: null, pageNum: 1, pageSize: DEFAULT_PAGE_SIZE});
// 两卡式列表页：表格只设最大高度，超高内部滚动（口径参照 views/system/user/UserView.vue）
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight();
const loadList = async () => {
  loading.value = true;
  try {
    const res = await checkupPackageListPage({
      keyword: query.keyword.trim() || undefined,
      reviewStatus: query.reviewStatus ?? undefined,
      pageNum: query.pageNum, pageSize: query.pageSize,
    });
    rows.value = res?.data?.records || [];
    total.value = Number(res?.data?.total || 0);
  } catch (e) {
    console.error('加载体检套餐定价失败', e);
  } finally {
    loading.value = false;
  }
};
// 待审核计数走同接口只取 1 行拿 total（不是分页查询，pageSize 保持 1）
const loadPendingTotal = async () => {
  try {
    const res = await checkupPackageListPage({reviewStatus: 1, pageNum: 1, pageSize: 1});
    pendingTotal.value = Number(res?.data?.total || 0);
  } catch (e) {
    console.error('加载待审核数量失败', e);
  }
};
const resetQuery = () => {
  query.keyword = '';
  query.reviewStatus = null;
  query.pageNum = 1;
  loadList();
};
const reload = () => {
  loadList();
  loadPendingTotal();
};

// ---------------- 详情 / 改价 ----------------
const detailVisible = ref(false);
const detailId = ref(null);
const detailRow = ref(null);
const openDetail = (row) => {
  detailId.value = row.id;
  detailRow.value = row;
  detailVisible.value = true;
};
const editVisible = ref(false);
const editRow = ref(null);
const openEdit = (row) => {
  editRow.value = row;
  editVisible.value = true;
};

// ---------------- 审批流转 ----------------
const submitReview = async (row) => {
  try {
    await ElMessageBox.confirm(
      `提交后「${row.packageName}」的价格与明细会锁定，审批通过前不能用于体检登记。确认提交审核？`,
      '提交审核', {type: 'info'});
  } catch {
    return;
  }
  try {
    const res = await submitCheckupPackageReview(row.id);
    if (res.code === 200) {
      ElMessage.success('已提交审核');
      reload();
    }
  } catch (e) {
    console.error(e);
  }
};
const withdrawReview = async (row) => {
  try {
    await ElMessageBox.confirm(
      '撤回后套餐回到草稿，可继续修改；撤回只有提交人本人可以操作。确认撤回？',
      '撤回审核', {type: 'warning'});
  } catch {
    return;
  }
  try {
    const res = await withdrawCheckupPackageReview(row.id);
    if (res.code === 200) {
      ElMessage.success('已撤回，回到草稿');
      reload();
    }
  } catch (e) {
    console.error(e);
  }
};
const approve = async (row) => {
  try {
    await ElMessageBox.confirm(
      `通过后「${row.packageName}」按当前价格立即生效，并进入体检登记套餐下拉。确认审批通过？`,
      '审批通过', {type: 'success'});
  } catch {
    return;
  }
  try {
    const res = await approveCheckupPackage({id: row.id});
    if (res.code === 200) {
      ElMessage.success('已审批通过，套餐生效');
      reload();
    }
  } catch (e) {
    console.error(e);
  }
};
const reject = async (row) => {
  let input;
  try {
    input = await ElMessageBox.prompt(
      `驳回「${row.packageName}」的定价申请，请填写驳回意见（必填，会留痕在套餐上）`,
      '审批驳回',
      {
        inputType: 'textarea',
        inputPlaceholder: '例如：折扣率低于院内底价，请补充成本测算后重报',
        inputValidator: (v) => (v && v.trim() ? true : '驳回意见不能为空'),
      });
  } catch {
    return;
  }
  try {
    const res = await rejectCheckupPackage({id: row.id, opinion: input.value.trim()});
    if (res.code === 200) {
      ElMessage.success('已驳回，退回建价人修改');
      reload();
    }
  } catch (e) {
    console.error(e);
  }
};
onMounted(() => {
  reload();
});
</script>