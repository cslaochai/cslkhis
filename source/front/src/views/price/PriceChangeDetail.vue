<template>
  <!-- 调价单只读详情：审批人在「统一待办」里看单用，页面本身在物价岗的「价格管理」，
       院领导不开该菜单，所以这份详情不能依赖页面上的字典与状态，全部按后端出参渲染。 -->
  <el-dialog v-model="visible" destroy-on-close title="调价单详情" width="640px">
    <div v-loading="loading" class="text-sm">
      <el-descriptions v-if="detail" :column="2" border size="small">
        <el-descriptions-item label="单号">
          <span class="font-mono">{{ detail.applyNo }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="状态">{{ detail.statusDesc }}</el-descriptions-item>
        <el-descriptions-item label="单据类型">{{ detail.changeTypeDesc }}</el-descriptions-item>
        <el-descriptions-item label="审批层级">
          <span class="font-medium text-amber-700">{{ detail.approvalLevelDesc || '—' }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="项目">
          <span class="font-mono text-xs text-slate-500">{{ detail.itemCode }}</span>
          <span class="ml-1">{{ detail.itemName }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="价格属性">{{ detail.priceTypeDesc || '—' }}</el-descriptions-item>
        <el-descriptions-item label="原执行价">¥{{ formatMoney(detail.currentPrice) }}</el-descriptions-item>
        <el-descriptions-item label="允许区间">
          <span v-if="detail.changeType === 1">¥{{ formatMoney(detail.lowPrice) }} ~ ¥{{ formatMoney(detail.highPrice) }}</span>
          <span v-else class="text-slate-400">按文件执行</span>
        </el-descriptions-item>
        <el-descriptions-item label="申请价">
          <span class="font-semibold text-[#1269B5]">¥{{ formatMoney(detail.applyPrice) }}</span>
          <span v-if="detail.floatText" class="ml-1 text-xs text-slate-500">（{{ detail.floatText }}）</span>
        </el-descriptions-item>
        <el-descriptions-item label="依据文号">{{ detail.basisDoc || '—' }}</el-descriptions-item>
        <el-descriptions-item label="调价理由">{{ detail.reason || '—' }}</el-descriptions-item>
        <el-descriptions-item label="提交">
          {{ detail.submitBy || '—' }} {{ detail.submitTime || '' }}
        </el-descriptions-item>
        <el-descriptions-item label="审批">
          {{ detail.approveBy || '—' }} {{ detail.approveTime || '' }}
        </el-descriptions-item>
        <el-descriptions-item :span="2" label="审批意见">{{ detail.approveOpinion || '—' }}</el-descriptions-item>
      </el-descriptions>
      <div v-else-if="!loading" class="py-8 text-center text-slate-400">未取到调价单</div>
    </div>
    <template #footer>
      <!-- 统一待办在这里塞「通过/驳回」，不必关掉详情回列表再点 -->
      <slot name="actions"/>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import {computed, ref, watch} from 'vue';
import {ElMessage} from 'element-plus';
import {getPriceFloatDetail} from '@/api/price';
import {formatMoney} from '@/lib/utils';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  id: {type: [String, Number], default: null},
});
const emit = defineEmits(['update:modelValue']);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
});

const loading = ref(false);
const detail = ref(null);

watch(visible, async (open) => {
  if (!open) return;
  detail.value = null;
  if (!props.id) return;
  loading.value = true;
  try {
    const res = await getPriceFloatDetail(props.id);
    detail.value = res.data || null;
  } catch (e) {
    ElMessage.warning(e?.message || '获取调价单详情失败');
  } finally {
    loading.value = false;
  }
});
</script>
