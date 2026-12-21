<template>
  <div>
    <el-card ref="queryCardRef" class="query-card mb-3" shadow="never">
      <div class="flex items-start justify-between gap-4">
        <el-form :model="query" inline @submit.prevent>
          <el-form-item label="关键字">
            <el-input
                v-model="query.keyword"
                :prefix-icon="Search"
                class="!w-72"
                clearable
                placeholder="发票号 / 账单号 / 患者姓名"
                @keyup.enter="handleSearch"
            />
          </el-form-item>
          <el-form-item label="发票状态">
            <el-select v-model="query.invoiceStatus" class="!w-36" clearable placeholder="发票状态">
              <el-option v-for="o in INVOICE_STATUS_OPTIONS" :key="o.value" :label="o.label" :value="o.value"/>
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button :icon="Search" type="primary" @click="handleSearch">查询</el-button>
            <el-button :icon="Refresh" @click="handleReset">重置</el-button>
          </el-form-item>
        </el-form>
        <div class="flex shrink-0 items-start gap-3">
          <span class="text-sm text-slate-500">
            共 <span class="font-semibold text-slate-700">{{ loading ? '' : pagination.total }}</span> 张发票
          </span>
        </div>
      </div>
    </el-card>

    <el-card class="table-card" shadow="never">
      <el-table v-loading="loading" :data="rows" :height="tableMaxHeight" stripe style="width: 100%">
        <el-table-column class-name="font-mono" label="发票号" min-width="200" prop="invoiceNo"/>
        <el-table-column label="患者" min-width="110">
          <template #default="{ row }">
            <span class="text-slate-800">{{ row.patientName || '' }}</span>
          </template>
        </el-table-column>
        <el-table-column class-name="font-mono" label="结算账单号" min-width="180">
          <template #default="{ row }">{{ row.chargeNo || row.billNo || '' }}</template>
        </el-table-column>
        <el-table-column label="发票类型" width="110">
          <template #default="{ row }">{{ invoiceTypeText(row.invoiceType) }}</template>
        </el-table-column>
        <el-table-column align="right" label="金额" width="110">
          <template #default="{ row }">¥{{ formatMoney(row.totalAmount) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :class="invoiceStatusTagClass(row.invoiceStatus)" class="border" effect="plain" size="small">
              {{ invoiceStatusText(row.invoiceStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="开票时间" prop="invoiceTime" width="170">
          <template #default="{ row }">{{ row.invoiceTime || '' }}</template>
        </el-table-column>
        <el-table-column fixed="right" label="操作" width="200">
          <template #default="{ row }">
            <OpCell :actions="opActions(row)"/>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="!loading && rows.length === 0" class="py-12 text-center text-sm text-slate-400">
        没有符合条件的发票
      </div>
      <div ref="footerRef" class="list-footer flex items-center justify-end">
        <el-pagination
            v-model:current-page="pagination.pageNum"
            v-model:page-size="pagination.pageSize"
            :page-sizes="PAGE_SIZES"
            :total="pagination.total"
            layout="total, sizes, prev, pager, next, jumper"
            @size-change="handleSizeChange"
            @current-change="handleCurrentChange"
        />
      </div>
    </el-card>

    <InvoiceDetail :id="detailRow?.id" v-model="detailVisible" :row="detailRow"/>
    <InvoiceDoc v-model="invoiceVisible" :id="invoiceRow?.id" :row="invoiceRow" @printed="loadList"/>
  </div>
</template>

<script setup>
import {onMounted, reactive, ref} from 'vue';
import {CircleClose, Refresh, Search, Tickets, View} from '@element-plus/icons-vue'
import {ElMessage, ElMessageBox} from 'element-plus';
import {getInvoiceList, issueInvoice, voidInvoice} from '@/api/invoice';
import {INVOICE_STATUS_OPTIONS, invoiceStatusTagClass, invoiceStatusText, invoiceTypeText,} from '@/lib/invoiceStatus';
import {formatMoney} from '@/lib/utils';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import InvoiceDetail from './InvoiceDetail.vue';
import InvoiceDoc from './InvoiceDoc.vue';
import {hasPerm} from '@/lib/perm';
import OpCell from '@/components/his/OpCell.vue';

// 「加载中 ≠ 没有」：初值 true，未加载完不显示「暂无数据」
const loading = ref(true);
const rows = ref([]);
const query = reactive({
  keyword: '',
  invoiceStatus: null,
});
const pagination = reactive({pageNum: 1, pageSize: DEFAULT_PAGE_SIZE, total: 0});
// 两卡式列表页：表格只设最大高度，超高内部滚动（口径参照 views/system/user/UserView.vue）
const {queryCardRef, footerRef, tableMaxHeight} = useTableMaxHeight();
const detailVisible = ref(false);
const detailRow = ref(null);
// 票面预览（打印入口也在这里：已打印的票只给「查看发票」，不再挂一个重复的「打印」）
const invoiceVisible = ref(false);
const invoiceRow = ref(null);

async function loadList() {
  loading.value = true;
  try {
    const res = await getInvoiceList({
      keyword: query.keyword || undefined,
      invoiceStatus: query.invoiceStatus === null ? undefined : query.invoiceStatus,
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
    });
    const data = res.data || {};
    rows.value = data.records || [];
    pagination.total = Number(data.total || 0);
  } catch (e) {
    rows.value = [];
    pagination.total = 0;

  } finally {
    loading.value = false;
  }
}

function handleSearch() {
  pagination.pageNum = 1;
  loadList();
}

function handleReset() {
  query.keyword = '';
  query.invoiceStatus = null;
  handleSearch();
}

function handleSizeChange(size) {
  pagination.pageSize = size;
  pagination.pageNum = 1;
  loadList();
}

function handleCurrentChange(page) {
  pagination.pageNum = page;
  loadList();
}

function openDetail(row) {
  detailRow.value = row;
  detailVisible.value = true;
}

function openInvoice(row) {
  invoiceRow.value = row;
  invoiceVisible.value = true;
}

async function handleVoid(row) {
  let reason = '';
  try {
    const r = await ElMessageBox.prompt(`作废发票 ${row.invoiceNo}，请填写作废原因`, '作废发票', {
      inputPlaceholder: '作废原因（必填）',
      inputValidator: (v) => (v && v.trim() ? true : '作废原因不能为空'),
      type: 'warning',
      confirmButtonText: '确认作废',
      cancelButtonText: '取消',
    });
    reason = r.value;
  } catch {
    return;
  }
  try {
    await voidInvoice(row.id, reason);
    ElMessage.success('发票已作废');
    loadList();
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */ {

  }
}

async function handleReissue(row) {
  try {
    const res = await issueInvoice({billId: row.billId, invoiceType: row.invoiceType});
    ElMessage.success(`已重开出票 ${res.data?.invoiceNo || ''}`);
    loadList();
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */ {

  }
}

onMounted(loadList);

// 操作列动作：按行给（同一页面不同状态/角色可用的动作数不同），内联/更多由 OpCell 按 3 个收口
// 「发票」= 票面预览 + 打印入口。已打印的票只留这一处，不再单挂会误导人的「打印」按钮。
const opActions = (row) => [
  {label: '详情', icon: View, type: 'primary', on: () => openDetail(row)},
  {label: '发票', icon: Tickets, type: 'primary', on: () => openInvoice(row)},
  {label: '作废', icon: CircleClose, type: 'danger', show: (row.invoiceStatus !== 3) && (hasPerm('finance:invoice:delete')), on: () => handleVoid(row)},
  {label: '重开', icon: Refresh, show: (row.invoiceStatus === 3 && row.billId) && hasPerm('finance:invoice:add'), on: () => handleReissue(row)},
];
</script>
