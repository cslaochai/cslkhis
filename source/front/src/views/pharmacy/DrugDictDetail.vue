<template>
  <el-dialog v-model="visible" data-testid="drugdict-detail-dialog" destroy-on-close title="药品详情" width="760px">
    <el-descriptions v-if="row" :column="2" border>
      <el-descriptions-item label="药品编码">{{ row.drugCode }}</el-descriptions-item>
      <el-descriptions-item label="药品名称">{{ row.drugName }}</el-descriptions-item>
      <el-descriptions-item label="药品类型">{{ dictLabelText(drugTypeDict, row.drugType) }}</el-descriptions-item>
      <el-descriptions-item label="状态">{{ dictLabelText(enableDict, row.status) }}</el-descriptions-item>
      <el-descriptions-item label="通用名">{{ row.genericName || '' }}</el-descriptions-item>
      <el-descriptions-item label="商品名">{{ row.tradeName || '' }}</el-descriptions-item>
      <el-descriptions-item label="规格">{{ row.specification || '' }}</el-descriptions-item>
      <el-descriptions-item label="剂型">{{ row.dosageForm || '' }}</el-descriptions-item>
      <el-descriptions-item label="单位">{{ row.unit || '' }}</el-descriptions-item>
      <el-descriptions-item label="每单位克数">{{ row.gramPerUnit ?? '' }}</el-descriptions-item>
      <el-descriptions-item label="生产厂家">{{ row.manufacturer || '' }}</el-descriptions-item>
      <el-descriptions-item label="批准文号">{{ row.approvalNumber || '' }}</el-descriptions-item>
      <el-descriptions-item label="条形码">{{ row.barcode || '' }}</el-descriptions-item>
      <el-descriptions-item label="药品分类">{{ row.categoryName || '' }}</el-descriptions-item>
      <el-descriptions-item label="零售价(元)">{{ row.retailPrice ?? '' }}</el-descriptions-item>
      <el-descriptions-item label="单价(元)">{{ row.price ?? '' }}</el-descriptions-item>
      <el-descriptions-item label="成本价(元)">{{ row.costPrice ?? '' }}</el-descriptions-item>
      <el-descriptions-item label="有效期(月)">{{ row.shelfLife ?? '' }}</el-descriptions-item>
      <el-descriptions-item label="医保药品">{{ Number(row.isMedicalInsurance) === 1 ? '是' : '否' }}</el-descriptions-item>
      <el-descriptions-item label="医保编码">{{ row.medicalInsuranceCode || '' }}</el-descriptions-item>
      <el-descriptions-item label="特殊管理">{{ dictLabelText(specialFlagDict, row.specialFlag) }}</el-descriptions-item>
      <el-descriptions-item label="储存条件">{{ row.storageCondition || '' }}</el-descriptions-item>
      <el-descriptions-item label="需皮试">{{ Number(row.isSkinTest) === 1 ? '是' : '否' }}</el-descriptions-item>
      <el-descriptions-item label="冷链药品">{{ Number(row.isColdChain) === 1 ? '是' : '否' }}</el-descriptions-item>
      <el-descriptions-item :span="2" label="用法用量">{{ row.usageDosage || '' }}</el-descriptions-item>
      <el-descriptions-item :span="2" label="禁忌症">{{ row.contraindication || '' }}</el-descriptions-item>
      <el-descriptions-item :span="2" label="不良反应">{{ row.adverseReaction || '' }}</el-descriptions-item>
    </el-descriptions>
    <template #footer>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 药品字典详情（只读，按 drugId 自取 getById）。
 */
import {computed, ref, watch} from 'vue';
import {getDrugDictById} from '@/api/pharmacy';
import {dictLabelText} from '@/lib/utils';

const props = defineProps({
  modelValue: {type: Boolean, default: false},
  drugId: {type: String, default: null},
  drugTypeDict: {type: Array, default: () => []},
  specialFlagDict: {type: Array, default: () => []},
  enableDict: {type: Array, default: () => []},
});
const emit = defineEmits(['update:modelValue']);
const visible = computed({get: () => props.modelValue, set: (v) => emit('update:modelValue', v)});
const row = ref(null);

watch(visible, async (open) => {
  if (!open || !props.drugId) return;
  try {
    const res = await getDrugDictById(props.drugId);
    row.value = res.data || null;
  } catch (e) {
    console.error(e);
  }
});
</script>