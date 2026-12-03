<template>
  <div>
    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <div class="flex items-start justify-between gap-4">
        <el-form :model="query" inline @submit.prevent>
          <el-form-item label="套餐名称">
            <el-input v-model="query.keyword" clearable placeholder="套餐名称" style="width: 200px"
                      @keyup.enter="loadList"/>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="query.status" clearable placeholder="状态" style="width: 120px">
              <el-option :value="1" label="启用"/>
              <el-option :value="0" label="停用"/>
            </el-select>
          </el-form-item>
          <el-form-item label="审核状态">
            <el-select v-model="query.reviewStatus" clearable placeholder="审核状态" style="width: 130px">
              <el-option v-for="o in REVIEW_STATUS_OPTIONS" :key="o.value" :label="o.label" :value="o.value"/>
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button :icon="Search" type="primary" @click="loadList">查询</el-button>
            <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>
        <!-- 主操作区：新增/批量等动作统一靠右，与查询条件视觉分离 -->
        <div class="flex shrink-0 items-start gap-3">
          <el-button v-perm="'checkup:package:add'" :icon="Plus" type="primary" @click="openCreate">新增套餐</el-button>
        </div>
      </div>
    </el-card>

    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="rows" :max-height="tableMaxHeight" stripe @row-click="openDetail">
        <el-table-column label="套餐名称" min-width="170" prop="packageName" show-overflow-tooltip/>
        <el-table-column align="center" label="适用性别" width="90">
          <template #default="{ row }">{{ genderText(row.genderLimit) }}</template>
        </el-table-column>
        <el-table-column align="right" label="原价(元)" width="100">
          <template #default="{ row }">{{ money(row.listPrice) }}</template>
        </el-table-column>
        <el-table-column align="right" label="套餐价(元)" prop="price" width="110"/>
        <el-table-column align="center" label="折扣率" width="80">
          <template #default="{ row }">{{ discountText(row.discountRate) }}</template>
        </el-table-column>
        <el-table-column label="说明" min-width="180" prop="description" show-overflow-tooltip>
          <template #default="{ row }">{{ row.description || '' }}</template>
        </el-table-column>
        <el-table-column align="center" label="项目数" width="80">
          <template #default="{ row }">{{ (row.items || []).length }}</template>
        </el-table-column>
        <el-table-column align="center" label="审核状态" width="100">
          <template #default="{ row }">
            <el-tooltip v-if="row.approveOpinion" :content="`审批意见：${row.approveOpinion}`" placement="top">
              <el-tag :type="reviewTagType(row.reviewStatus)" size="small">{{ reviewText(row) }}</el-tag>
            </el-tooltip>
            <el-tag v-else :type="reviewTagType(row.reviewStatus)" size="small">{{ reviewText(row) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column align="center" label="启用状态" width="80">
          <template #default="{ row }">
            <el-tag :type="Number(row.status) === 1 ? 'success' : 'info'" size="small">
              {{ Number(row.status) === 1 ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="120" prop="remark" show-overflow-tooltip>
          <template #default="{ row }">{{ row.remark || '' }}</template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="260">
          <template #default="{ row }">
            <el-button link size="small" @click.stop="openDetail(row)">详情</el-button>
            <!-- 待审核期间价格与明细锁定，不摆编辑入口（后端同口径拦截） -->
            <el-button v-if="Number(row.reviewStatus) !== 1" v-perm="'checkup:package:add'" link size="small"
                       type="primary" @click.stop="openEdit(row)">编辑
            </el-button>
            <!-- 草稿 / 已驳回 → 提交审核：提交人（物价口） -->
            <el-button v-if="Number(row.reviewStatus) === 0 || Number(row.reviewStatus) === 3"
                       v-perm="'checkup:package:submit'" link size="small" type="primary"
                       @click.stop="submitReview(row)">提交审核
            </el-button>
            <!-- 待审核 → 提交人可撤回；审批人可放行/驳回 -->
            <el-button v-if="Number(row.reviewStatus) === 1" v-perm="'checkup:package:submit'" link size="small"
                       @click.stop="withdrawReview(row)">撤回
            </el-button>
            <el-button v-if="Number(row.reviewStatus) === 1" v-perm="'checkup:package:approve'" link size="small"
                       type="success" @click.stop="approve(row)">通过
            </el-button>
            <el-button v-if="Number(row.reviewStatus) === 1" v-perm="'checkup:package:approve'" link size="small"
                       type="danger" @click.stop="reject(row)">驳回
            </el-button>
            <el-button v-if="row.effective === true" v-perm="'checkup:package:edit'" link size="small" type="warning"
                       @click.stop="disable(row)">停用
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无体检套餐"/>
        </template>
      </el-table>

      <div ref="footerRef" class="list-footer flex items-center justify-end">
        <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                       :page-sizes="PAGE_SIZES" :total="total" layout="total, sizes, prev, pager, next, jumper"
                       @size-change="loadList" @current-change="loadList"/>
      </div>
    </el-card>

    <!-- 套餐新增/编辑（明细整单替换，表单逻辑在子组件内） -->
    <CheckupPackageEdit v-model="editVisible" :row="editRow" @saved="loadList"/>
    <!-- 套餐详情（只读，按 id 自取数；行点击与「详情」按钮同一入口） -->
    <CheckupPackageDetail v-model="detailVisible" :id="detailId" :row="detailRow" @edit="openEditFromDetail"/>
  </div>
</template>

<script setup>
/**
 * 体检套餐（菜单 2930，sql/185；原为 905 体检管理的第二个页签）
 *
 * 套餐是体检登记的**主数据**：登记时按套餐项目预生成结果空行，套餐价格决定登记金额。
 *
 * 拆分口径：套餐（配置，随体检中心开展项目调整，低频）与体检登记（单据，逐人体检经办，高频）
 * 主键维度不同、写接口不同（checkupPackageSave/checkupPackageDisable ↔ checkupRecordCreate/Start/
 * ResultSave/Conclude/Delete）。拆开后 905 登记弹窗的套餐下拉照旧走 checkupPackageListPage —— 数据流不断。
 *
 * 口径：
 * 1. 套餐保存是**明细整单替换**（Save DTO items 整删重插），编辑前必须回填全量明细。
 * 2. 项目类型 itemType：1 检验 / 2 检查 / 3 一般 —— 决定结果行的参考范围展示口径。
 * 3. 停用走 checkupPackageDisable（后端只此一个状态接口）；重新启用走编辑把状态改回启用
 *    （套餐已停用不影响历史登记单，只是不再出现在登记下拉）。
 * 4. 所有 ID 都是字符串（雪花ID），不要 Number() 转换。
 * 5. 定价走审核状态机（sql/458）：草稿(0) →提交→ 待审核(1) →通过→ 已生效(2) / 驳回(3)。
 *    只有「已生效 + 启用」的套餐进体检登记下拉；待审核期间价格与明细锁定，改价保存后回草稿需重新审批。
 *    提交/撤回用 checkup:package:submit（物价口），通过/驳回用 checkup:package:approve（审批岗）。
 */
import {onMounted, reactive, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {Plus, Refresh, Search} from '@element-plus/icons-vue';
import {checkupPackageDisable, checkupPackageListPage, approveCheckupPackage, rejectCheckupPackage,
  submitCheckupPackageReview, withdrawCheckupPackageReview} from '@/api/checkup';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import CheckupPackageEdit from './CheckupPackageEdit.vue';
import CheckupPackageDetail from './CheckupPackageDetail.vue';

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
// 金额/折扣率展示：空值一律留空（不显示占位短横线）；折扣率 100% 不打折时不显示
const money = (v) => (v == null || v === '' ? '' : Number(v).toFixed(2));
const discountText = (v) => {
  if (v == null || v === '') return '';
  const rate = Number(v);
  return rate >= 1 ? '' : `${(rate * 100).toFixed(0)}%`;
};
// ---------------- 套餐列表 ----------------
const loading = ref(false);
const rows = ref([]);
const total = ref(0);
const query = reactive({keyword: '', status: null, reviewStatus: null, pageNum: 1, pageSize: DEFAULT_PAGE_SIZE});
// 两卡式列表页：表格只设最大高度，超高内部滚动（口径参照 views/system/user/UserView.vue）
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight();
const loadList = async () => {
  loading.value = true;
  try {
    const res = await checkupPackageListPage({
      keyword: query.keyword.trim() || undefined,
      status: query.status ?? undefined,
      reviewStatus: query.reviewStatus ?? undefined,
      pageNum: query.pageNum, pageSize: query.pageSize,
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
  query.keyword = '';
  query.status = null;
  query.reviewStatus = null;
  query.pageNum = 1;
  loadList();
};
// ---------------- 新增 / 编辑（子组件 CheckupPackageEdit，row 为空走新增） ----------------
const editVisible = ref(false);
const editRow = ref(null);
// ---------------- 详情（子组件 CheckupPackageDetail，只读） ----------------
const detailVisible = ref(false);
const detailId = ref(null);
const detailRow = ref(null);
const openDetail = (row) => {
  detailId.value = row.id;
  detailRow.value = row;
  detailVisible.value = true;
};
// 详情里的「编辑」：详情弹框先关，再用同一个 id 打开编辑弹框（编辑组件自己回填明细）
const openEditFromDetail = (detail) => {
  detailRow.value = detail;
  openEdit(detail);
};
const openCreate = () => {
  editRow.value = null;
  editVisible.value = true;
};
const openEdit = (row) => {
  editRow.value = row;
  editVisible.value = true;
};
// ---------------- 停用 ----------------
const disable = async (row) => {
  try {
    await ElMessageBox.confirm(`停用后套餐不再出现在体检登记下拉（历史登记单不受影响），确认停用「${row.packageName}」？`, '停用确认', {type: 'warning'});
  } catch {
    return;
  }
  try {
    const res = await checkupPackageDisable(row.id);
    if (res.code === 200) {
      ElMessage.success('已停用');
      loadList();
    } 
  } catch (e) {
    console.error(e);
    
  }
};
// ---------------- 定价审核流转（草稿→待审核→已生效/已驳回） ----------------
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
      loadList();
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
      loadList();
    }
  } catch (e) {
    console.error(e);
  }
};
const approve = async (row) => {
  try {
    await ElMessageBox.confirm(
      `通过后「${row.packageName}」立即生效，并进入体检登记套餐下拉。确认审批通过？`,
      '审批通过', {type: 'success'});
  } catch {
    return;
  }
  try {
    const res = await approveCheckupPackage({id: row.id});
    if (res.code === 200) {
      ElMessage.success('已审批通过，套餐生效');
      loadList();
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
      loadList();
    }
  } catch (e) {
    console.error(e);
  }
};
onMounted(() => {
  loadList();
});
</script>
