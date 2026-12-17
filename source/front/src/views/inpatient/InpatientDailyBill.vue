<template>
  <el-dialog
      :model-value="modelValue"
      :title="`费用日清单${row?.patientName ? ' - ' + row.patientName : ''}`"
      append-to-body
      class="daily-bill-dialog"
      top="5vh"
      width="1080px"
      @update:model-value="(v) => emit('update:modelValue', v)"
  >
    <!-- 摘要：住院号 / 区间 / 合计 / 明细条数，单行铺开，不再挤在标题里 -->
    <div class="mb-3 grid grid-cols-4 gap-3">
      <div class="rounded-md bg-slate-50 px-3 py-2">
        <div class="text-xs text-slate-500">住院号</div>
        <div class="truncate font-medium text-slate-800">{{ bill.admissionNo || row?.admissionNo || '—' }}</div>
      </div>
      <div class="rounded-md bg-slate-50 px-3 py-2">
        <div class="text-xs text-slate-500">费用区间</div>
        <div class="truncate font-medium text-slate-800">
          {{ bill.beginDate || '—' }} ~ {{ bill.endDate || '—' }}
        </div>
      </div>
      <div class="rounded-md bg-slate-50 px-3 py-2">
        <div class="text-xs text-slate-500">合计（元）</div>
        <div class="truncate font-medium text-rose-600">{{ money(bill.totalAmount) }}</div>
      </div>
      <div class="rounded-md bg-slate-50 px-3 py-2">
        <div class="text-xs text-slate-500">明细条数</div>
        <div class="truncate font-medium text-slate-800">{{ bill.itemCount ?? 0 }} 条</div>
      </div>
    </div>

    <!-- 表格撑满弹框剩余高度：主表时间维、展开表项目维，两处都不允许横向滚动 -->
    <div class="daily-bill-body">
      <el-table ref="dayTableRef" v-loading="loading" :data="bill.days || []" border height="100%" size="small">
        <el-table-column type="expand">
          <template #default="{ row: day }">
            <div class="px-2 py-1">
              <el-table :data="day.items || []" border size="small" style="width: 100%">
                <el-table-column label="项目" min-width="180" prop="itemName" show-overflow-tooltip/>
                <el-table-column label="类型" min-width="100" prop="itemTypeName" show-overflow-tooltip/>
                <el-table-column label="规格" min-width="100" prop="specification" show-overflow-tooltip/>
                <el-table-column align="right" label="数量" min-width="80">
                  <template #default="{ row }">{{ row.quantity }}{{ row.unit || '' }}</template>
                </el-table-column>
                <el-table-column align="right" label="单价" min-width="90">
                  <template #default="{ row }">{{ money(row.price) }}</template>
                </el-table-column>
                <el-table-column align="right" label="金额" min-width="100">
                  <template #default="{ row }">{{ money(row.amount) }}</template>
                </el-table-column>
                <el-table-column label="发生时间" min-width="160" prop="occurTime"/>
                <el-table-column label="来源单号" min-width="150" prop="sourceNo" show-overflow-tooltip/>
              </el-table>
              <div v-if="!(day.items || []).length" class="py-2 text-center text-xs text-slate-400">
                当日无明细
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="日期" min-width="160" prop="date"/>
        <el-table-column align="right" label="当日小计（元）" min-width="180">
          <template #default="{ row }">
            <span class="font-medium text-slate-800">{{ money(row.dayTotal) }}</span>
          </template>
        </el-table-column>
        <el-table-column align="center" label="明细条数" min-width="140">
          <template #default="{ row }">{{ (row.items || []).length }}</template>
        </el-table-column>
      </el-table>
    </div>

    <template #footer>
      <el-button @click="emit('update:modelValue', false)">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {nextTick, ref, watch} from 'vue';
import {getDailyBill} from '@/api/inpatientSettlement';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue']);

const loading = ref(false);
const bill = ref({days: []});
const dayTableRef = ref(null);
const money = (v) => (v === null || v === undefined ? '—' : Number(v).toFixed(2));

watch(() => props.modelValue, async (v) => {
  if (!v) return;
  bill.value = {days: []};
  if (!props.row?.admissionId) return;
  loading.value = true;
  try {
    const res = await getDailyBill({admissionId: String(props.row.admissionId)});
    bill.value = res.data || {days: []};
    // 日清单通常只有 1~3 天：进来就全部展开，让项目级明细直接铺满弹框，
    // 而不是留一张只有日期行的空表再让人逐个点箭头
    await nextTick();
    (bill.value.days || []).forEach((d) => dayTableRef.value?.toggleRowExpansion(d, true));
  } catch { /* 错误已由全局拦截器统一提示 */ } finally {
    loading.value = false;
  }
});
</script>

<style scoped>
/* 弹框内容区定高，表格 height=100% 才有参照物（否则只按内容长，页脚上方留一大片空白） */
.daily-bill-body {
  height: calc(76vh - 220px);
  min-height: 320px;
}
</style>
