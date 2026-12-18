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
                placeholder="发票号 / 收费单号 / 患者姓名"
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
        <el-table-column class-name="font-mono" label="收费单号" min-width="180" prop="chargeNo">
          <template #default="{ row }">{{ row.chargeNo || '' }}</template>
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
            <el-button :icon="View" link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button :icon="Printer" link type="primary" @click="handlePrint(row)">打印</el-button>
            <el-button
                v-if="row.invoiceStatus !== 3"
                v-perm="'finance:invoice:delete'"
                :icon="CircleClose"
                link
                type="danger"
                @click="handleVoid(row)"
            >
              作废
            </el-button>
            <!-- 收款即出票后，收费台不再手工出票；作废票重开（含历史已支付未出票账单的补票）只在这里 -->
            <el-dropdown
                v-if="(row.invoiceStatus === 3 && row.billId) && hasPerm('finance:invoice:add')"
                trigger="click">
              <el-button :icon="MoreFilled" link type="primary" style="margin-left: 8px" @click.stop>
                更多<el-icon class="el-icon--right"><ArrowDown/></el-icon>
              </el-button>
              <template #dropdown>
                <el-dropdown-menu>
                <el-dropdown-item
                    v-if="(row.invoiceStatus === 3 && row.billId) && hasPerm('finance:invoice:add')"
                    :icon="Refresh"
                    @click="handleReissue(row)"
                    divided
                >重开</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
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
  </div>
</template>

<script setup>
import {onMounted, reactive, ref} from 'vue';
import {CircleClose, Printer, Refresh, Search, View, MoreFilled, ArrowDown} from '@element-plus/icons-vue'
import {ElMessage, ElMessageBox} from 'element-plus';
import {getInvoiceList, issueInvoice, printInvoice, voidInvoice} from '@/api/invoice';
import {INVOICE_STATUS_OPTIONS, invoiceStatusTagClass, invoiceStatusText, invoiceTypeText,} from '@/lib/invoiceStatus';
import {formatMoney} from '@/lib/utils';
import {DEFAULT_PAGE_SIZE, PAGE_SIZES} from '@/lib/pagination';
import {useTableMaxHeight} from '@/lib/useTableMaxHeight';
import InvoiceDetail from './InvoiceDetail.vue';
import {hasPerm} from '@/lib/perm';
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

async function handlePrint(row) {
  try {
    await ElMessageBox.confirm(`确认打印发票 ${row.invoiceNo}？`, '打印发票', {
      type: 'info',
      confirmButtonText: '确认打印',
      cancelButtonText: '取消',
    });
  } catch {
    return;
  }
  try {
    await printInvoice(row.id);
    ElMessage.success('打印已记录');
    loadList();
  } catch (e)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */ {

  }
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
</script>
