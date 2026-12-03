<template>
  <el-dialog
      :model-value="modelValue"
      :title="`费用日清单${row?.patientName ? ' - ' + row.patientName : ''}`"
      width="900px"
      @update:model-value="(v) => emit('update:modelValue', v)"
  >
    <div class="mb-3 flex flex-wrap items-center gap-4 text-sm text-slate-600">
      <span>住院号：{{ bill.admissionNo || row?.admissionNo || '—' }}</span>
      <span>区间：{{ bill.beginDate || '—' }} ~ {{ bill.endDate || '—' }}</span>
      <span>合计：<strong class="text-slate-800">{{ money(bill.totalAmount) }}</strong> 元</span>
      <span>明细：{{ bill.itemCount ?? 0 }} 条</span>
    </div>

    <el-table v-loading="loading" :data="bill.days || []" border max-height="480" size="small">
      <el-table-column type="expand">
        <template #default="{ row: day }">
          <el-table :data="day.items || []" size="small" style="width: 100%">
            <el-table-column label="项目" min-width="160" prop="itemName"/>
            <el-table-column label="类型" width="90" prop="itemTypeName"/>
            <el-table-column label="规格" width="110" prop="specification"/>
            <el-table-column label="数量" align="right" width="80" prop="quantity"/>
            <el-table-column label="单价" align="right" width="90">
              <template #default="{ row }">{{ money(row.price) }}</template>
            </el-table-column>
            <el-table-column label="金额" align="right" width="100">
              <template #default="{ row }">{{ money(row.amount) }}</template>
            </el-table-column>
            <el-table-column label="发生时间" width="150" prop="occurTime"/>
            <el-table-column label="来源单号" min-width="130" prop="sourceNo"/>
          </el-table>
        </template>
      </el-table-column>
      <el-table-column label="日期" width="130" prop="date"/>
      <el-table-column label="当日小计（元）" align="right" width="150">
        <template #default="{ row }">{{ money(row.dayTotal) }}</template>
      </el-table-column>
      <el-table-column label="明细条数" align="center" width="100">
        <template #default="{ row }">{{ (row.items || []).length }}</template>
      </el-table-column>
    </el-table>

    <template #footer>
      <el-button @click="emit('update:modelValue', false)">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {ref, watch} from 'vue';
import {getDailyBill} from '@/api/inpatientSettlement';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  row: {type: Object, default: null},
});
const emit = defineEmits(['update:modelValue']);

const loading = ref(false);
const bill = ref({days: []});
const money = (v) => (v === null || v === undefined ? '—' : Number(v).toFixed(2));

watch(() => props.modelValue, async (v) => {
  if (!v) return;
  bill.value = {days: []};
  if (!props.row?.admissionId) return;
  loading.value = true;
  try {
    const res = await getDailyBill({admissionId: String(props.row.admissionId)});
    bill.value = res.data || {days: []};
  } catch { /* 错误已由全局拦截器统一提示 */ } finally {
    loading.value = false;
  }
});
</script>
