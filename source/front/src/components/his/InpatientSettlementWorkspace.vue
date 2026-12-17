<template>
  <div class="space-y-6">
    <!-- 页头 -->
    <div class="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
      <div class="flex items-center gap-3">
        <el-select
            v-model="admissionId"
            class="!w-80"
            data-testid="p3-admission-select"
            filterable
            placeholder="选择在院患者"
            @change="handleAdmissionChange"
        >
          <el-option v-for="a in admissions" :key="a.admissionId" :label="patientLabel(a)"
                     :value="String(a.admissionId)"/>
        </el-select>
        <el-button :icon="Refresh" @click="reloadAll">刷新</el-button>
      </div>
    </div>

    <!-- 概览卡片 -->
    <div class="grid grid-cols-1 gap-4 lg:grid-cols-3">
      <div class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
        <p class="text-xs text-slate-500">已发生费用</p>
        <p class="text-lg font-bold text-slate-900" data-testid="p3-total-value">{{ money(summary.totalAmount) }}</p>
        <p class="text-[11px] text-slate-400">{{ summary.admissionNo || '' }} {{ summary.patientName || '' }}</p>
      </div>
      <div :class="arrears ? 'border-red-200 bg-red-50' : 'border-slate-200 bg-white'"
           class="rounded-lg border p-4 shadow-sm">
        <p class="text-xs text-slate-500">欠费状态</p>
        <p :class="arrears ? 'text-red-600' : 'text-slate-900'" class="text-lg font-bold"
           data-testid="p3-arrears-value">
          {{ arrears ? money(summary.arrearsAmount) : '无欠费' }}
        </p>
        <p class="text-[11px] text-slate-400">{{ arrears ? '仅提示，不阻断诊疗' : '' }}</p>
      </div>
      <div class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
        <p class="text-xs text-slate-500">结算状态</p>
        <p class="text-lg font-bold text-slate-900" data-testid="p3-settle-status">
          {{ settled ? summary.settleStatusText : '未结算' }}
        </p>
        <p class="truncate text-[11px] text-slate-400">{{ summary.settlementNo || '未办理结算' }}</p>
      </div>
    </div>

    <div v-if="arrears" class="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700"
         data-testid="p3-arrears-tip">
      {{ summary.hintText }}
    </div>

    <el-tabs v-model="activeTab" class="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
      <!-- ============== 日清单 ============== -->
      <el-tab-pane label="日清单" name="daily">
        <div class="mb-3 flex items-center justify-between">
          <span class="text-sm font-medium text-slate-700">按天汇总（当日小计与合计均由后端给出）</span>
          <span class="text-sm text-slate-500">
            合计 <b class="text-slate-900" data-testid="p3-daily-total">{{
              money(bill.totalAmount)
            }}</b> 元 / {{ bill.itemCount || 0 }} 条明细
          </span>
        </div>
        <div v-loading="billLoading" class="space-y-3">
          <div v-if="!(bill.days || []).length" class="py-10 text-center text-sm text-slate-400">暂无费用明细</div>
          <div v-for="d in bill.days || []" :key="d.date" class="rounded border border-slate-200">
            <div class="flex items-center justify-between border-b border-slate-200 bg-slate-50 px-3 py-2 text-sm">
              <span :data-testid="`p3-day-${d.date}`" class="font-medium text-slate-700">{{ d.date }}</span>
              <span class="text-slate-600">小计 <b>{{ money(d.dayTotal) }}</b> 元</span>
            </div>
            <el-table :data="d.items" size="small" style="width: 100%">
              <el-table-column label="类别" prop="itemTypeName" width="90"/>
              <el-table-column label="项目名称" min-width="180" prop="itemName" show-overflow-tooltip/>
              <el-table-column label="规格" prop="specification" width="110"/>
              <el-table-column align="right" label="数量" width="80">
                <template #default="{ row }">{{ row.quantity }}</template>
              </el-table-column>
              <el-table-column align="right" label="单价" width="90">
                <template #default="{ row }">{{ money(row.price) }}</template>
              </el-table-column>
              <el-table-column align="right" label="金额" width="100">
                <template #default="{ row }">{{ money(row.amount) }}</template>
              </el-table-column>
              <el-table-column label="来源单号" prop="sourceNo" width="150"/>
              <el-table-column label="时间" width="150">
                <template #default="{ row }">{{ row.occurTime }}</template>
              </el-table-column>
            </el-table>
          </div>
        </div>
      </el-tab-pane>

      <!-- ============== 结算 ============== -->
      <el-tab-pane label="住院结算" name="settlement">
        <div class="mb-3 flex items-center gap-3">
          <el-select v-model="settleMode" class="!w-32" data-testid="p3-settle-mode">
            <el-option :value="1" label="自费"/>
            <el-option :value="2" label="医保"/>
          </el-select>
          <el-button :icon="DataAnalysis" :loading="previewLoading" data-testid="p3-preview-btn" @click="runPreview">
            结算试算
          </el-button>
          <el-button
              :disabled="!preview"
              :icon="Money"
              :loading="settling"
              data-testid="p3-settle-btn"
              type="primary"
              @click="runSettle"
          >办理结算
          </el-button>
          <span class="text-xs text-slate-400">一次住院一张有效结算单；欠费也留单，结算后在收费台或床旁结算直接缴费</span>
        </div>

        <div v-if="settlement" class="mb-4 rounded border border-green-200 bg-green-50 p-4">
          <div class="mb-2 text-sm font-medium text-green-800">
            已结算：{{ settlement.settlementNo }}
            <el-tag :type="settlement.settleStatus === 1 ? 'success' : 'warning'" size="small">
              {{ settlement.settleStatusText }}
            </el-tag>
          </div>
          <div class="grid grid-cols-2 gap-2 text-sm text-slate-700 sm:grid-cols-4">
            <div>总费用：<b>{{ money(settlement.totalAmount) }}</b></div>
            <div>优惠：<b>{{ money(settlement.discountAmount) }}</b></div>
            <div>统筹：<b>{{ money(settlement.poolAmount) }}</b></div>
            <div>个账：<b>{{ money(settlement.accountAmount) }}</b></div>
            <div>自付：<b>{{ money(settlement.selfAmount) }}</b></div>
            <div>应缴：<b>{{ money(settlement.payableAmount) }}</b></div>
            <div>已收：<b>{{ money(settlement.paidAmount) }}</b></div>
            <div>欠费：<b :class="Number(settlement.arrearsAmount) > 0 ? 'text-red-600' : ''">{{
                money(settlement.arrearsAmount)
              }}</b></div>
            <div>结算方式：{{ settlement.settleModeText || '' }}</div>
            <div>结算人：{{ settlement.settleByName || '' }}</div>
            <div>时间：{{ (settlement.settleTime || '').replace('T', ' ') }}</div>
          </div>
        </div>

        <div v-if="preview" class="space-y-3">
          <div class="rounded border border-slate-200 bg-slate-50 p-3 text-sm text-slate-700"
               data-testid="p3-conclusion">
            {{ preview.conclusionText }}
          </div>
          <el-descriptions :column="4" border size="small">
            <el-descriptions-item label="费用行数">{{ preview.feeCount }}</el-descriptions-item>
            <el-descriptions-item label="总费用">{{ money(preview.totalAmount) }}</el-descriptions-item>
            <el-descriptions-item label="优惠">{{ money(preview.discountAmount) }}</el-descriptions-item>
            <el-descriptions-item label="统筹">{{ money(preview.poolAmount) }}</el-descriptions-item>
            <el-descriptions-item label="个账">{{ money(preview.accountAmount) }}</el-descriptions-item>
            <el-descriptions-item label="自付">{{ money(preview.selfAmount) }}</el-descriptions-item>
            <el-descriptions-item label="应缴">{{ money(preview.payableAmount) }}</el-descriptions-item>
            <el-descriptions-item label="欠费">{{ money(preview.arrearsAmount) }}</el-descriptions-item>
            <el-descriptions-item label="结算方式">{{ preview.settleModeText }}</el-descriptions-item>
          </el-descriptions>
          <el-table :data="preview.feeRows || []" data-testid="p3-fee-rows" size="small" style="width: 100%">
            <el-table-column label="记账单号" prop="feeNo" width="170"/>
            <el-table-column label="类别" prop="itemTypeName" width="90"/>
            <el-table-column label="项目名称" min-width="180" prop="itemName" show-overflow-tooltip/>
            <el-table-column align="right" label="数量" width="80">
              <template #default="{ row }">{{ row.quantity }}</template>
            </el-table-column>
            <el-table-column align="right" label="单价" width="90">
              <template #default="{ row }">{{ money(row.price) }}</template>
            </el-table-column>
            <el-table-column align="right" label="金额（净额）" width="120">
              <template #default="{ row }">
                <span :class="Number(row.amount) < 0 ? 'text-green-600' : ''">{{ money(row.amount) }}</span>
              </template>
            </el-table-column>
          </el-table>
        </div>
        <div v-else-if="!settlement" class="py-10 text-center text-sm text-slate-400">
          点「结算试算」查看本次住院的费用汇总
        </div>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import {computed, onMounted, ref} from 'vue';
import {ElMessage, ElMessageBox} from 'element-plus';
import {DataAnalysis, Money, Refresh} from '@element-plus/icons-vue';
import {getInpatientListPage} from '@/api/inpatient';
import {
  getAccountSummary,
  getDailyBill,
  getSettlementDetail,
  getSettlementPreview,
  settleInpatient,
} from '@/api/inpatientSettlement';

const money = (v) => (v === null || v === undefined ? '' : Number(v).toFixed(2));
// ---------------- 基础数据 ----------------
const admissions = ref([]);
const admissionId = ref('');
const activeTab = ref('daily');
const patientLabel = (a) => `${a.bedNo || ''} ${a.patientName || ''}（${a.wardName || a.deptName || ''}）`;
const loadAdmissions = async () => {
  try {
    const res = await getInpatientListPage({admitStatus: 1, pageNum: 1, pageSize: 200});
    admissions.value = (res.data?.records || []);
    if (!admissionId.value && admissions.value.length > 0) {
      admissionId.value = String(admissions.value[0].admissionId);
    }
  } catch (error) {
    console.error('加载在院患者失败:', error);
  }
};
// ---------------- 概览 ----------------
const summary = ref({});
const loadSummary = async () => {
  if (!admissionId.value)
    return;
  try {
    const res = await getAccountSummary(admissionId.value);
    summary.value = res.data || {};
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    console.error('加载账务概览失败', error);
  }
};
const arrears = computed(() => !!summary.value?.arrears);
const settled = computed(() => !!summary.value?.settled);
// ---------------- 日清单 ----------------
const bill = ref({days: []});
const billLoading = ref(false);
const loadBill = async () => {
  if (!admissionId.value)
    return;
  billLoading.value = true;
  try {
    const res = await getDailyBill({admissionId: admissionId.value});
    bill.value = res.data || {days: []};
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    console.error('加载日清单失败', error);
  } finally {
    billLoading.value = false;
  }
};
// ---------------- 结算 ----------------
const preview = ref(null);
const settlement = ref(null);
const previewLoading = ref(false);
const settling = ref(false);
// 结算方式只能由收窗口的人选：后端拿参保号也判不出"这次要不要走医保"
const settleMode = ref(1);
const loadSettlement = async () => {
  if (!admissionId.value)
    return;
  try {
    const res = await getSettlementDetail(admissionId.value);
    settlement.value = res.data || null;
  } catch (error) {
    settlement.value = null;
  }
};
const runPreview = async () => {
  if (!admissionId.value)
    return;
  previewLoading.value = true;
  try {
    const res = await getSettlementPreview({admissionId: admissionId.value, settleMode: settleMode.value});
    preview.value = res.data || null;
  } catch (error) {
    preview.value = null;
    console.error('结算试算失败', error);
  } finally {
    previewLoading.value = false;
  }
};
const runSettle = async () => {
  if (!preview.value) {
    ElMessage.warning('请先做结算试算');
    return;
  }
  if (Number(preview.value.arrearsAmount || 0) > 0) {
    try {
      await ElMessageBox.confirm(`本次结算将产生欠费 ${money(preview.value.arrearsAmount)} 元，是否按欠费结算办理？`, '欠费结算确认', {type: 'warning'});
    } catch {
      return;
    }
  }
  settling.value = true;
  try {
    const res = await settleInpatient({admissionId: admissionId.value, settleMode: settleMode.value});
    ElMessage.success('住院结算已完成');
    settlement.value = res.data || null;
    preview.value = null;
    await Promise.all([loadSummary(), loadBill()]);
  } catch (error)  /* 错误已由全局拦截器统一提示，无需在此弹窗 */{
    console.error('住院结算失败', error);
  } finally {
    settling.value = false;
  }
};
// ---------------- 刷新 ----------------
const reloadAll = async () => {
  await Promise.all([loadSummary(), loadBill(), loadSettlement()]);
};
const handleAdmissionChange = async () => {
  preview.value = null;
  await reloadAll();
};
onMounted(async () => {
  await loadAdmissions();
  await reloadAll();
});
</script>